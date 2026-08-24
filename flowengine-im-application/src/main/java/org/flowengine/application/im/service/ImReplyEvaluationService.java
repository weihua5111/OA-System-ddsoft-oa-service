package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageRatingRequestDTO;
import org.flowengine.infrastructure.im.cache.ImMultiLevelCacheService;
import org.flowengine.infrastructure.im.config.ImCaffeineCacheConfig;
import org.flowengine.infrastructure.im.mapper.ImReplyContentMapper;
import org.flowengine.infrastructure.im.mapper.ImReplyRatingMapper;
import org.flowengine.infrastructure.im.po.ImReplyContentPO;
import org.flowengine.infrastructure.im.po.ImReplyRatingPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * IM消息评价服务
 *
 * @author 陈伟华
 * @note 20260401-陈伟华-新增：消息评价功能
 */
@Service
public class ImReplyEvaluationService {
    private static final Logger log = LoggerFactory.getLogger(ImReplyEvaluationService.class);

    public static final int RATING_TYPE_LIKE = 1;
    public static final int RATING_TYPE_DISLIKE = 2;
    public static final int RATING_TYPE_EXCELLENT = 3;
    public static final int RATING_TYPE_GOOD = 4;
    public static final int RATING_TYPE_POOR = 5;

    private final ImReplyRatingMapper ratingMapper;
    private final ImReplyContentMapper contentMapper;
    private final ImMultiLevelCacheService cacheService;

    public ImReplyEvaluationService(
            ImReplyRatingMapper ratingMapper,
            ImReplyContentMapper contentMapper,
            ImMultiLevelCacheService cacheService) {
        this.ratingMapper = ratingMapper;
        this.contentMapper = contentMapper;
        this.cacheService = cacheService;
    }

    @Transactional
    public Map<String, Object> rateReply(String userId, MessageRatingRequestDTO request) {
        Long userIdLong = Long.parseLong(userId);
        int existingCount = ratingMapper.checkUserRated(
                userIdLong, request.targetType(), request.targetId());

        Map<String, Object> result = new HashMap<>();

        if (existingCount > 0) {
            updateRating(userIdLong, request, result);
        } else {
            createRating(userIdLong, request, result);
        }

        updateContentStatsAsync(request.targetId());

        clearContentCache(request.targetId());

        return result;
    }

    private void createRating(Long userId, MessageRatingRequestDTO request,
                            Map<String, Object> result) {
        ImReplyRatingPO rating = new ImReplyRatingPO();
        rating.setRatingId(UUID.randomUUID().toString());
        rating.setUserId(userId);
        rating.setTargetType(request.targetType());
        rating.setTargetId(request.targetId());
        rating.setRatingType(request.ratingType());
        rating.setRatingContent(request.ratingContent());
        rating.setRatingTags(request.ratingTags());
        rating.setRatingScore(request.ratingScore() != null ?
                BigDecimal.valueOf(request.ratingScore()) : null);
        rating.setCreateBy(String.valueOf(userId));

        ratingMapper.insert(rating);

        result.put("success", true);
        result.put("action", "created");
        result.put("ratingId", rating.getRatingId());

        log.info("[IM-Evaluation] 创建评价: userId={}, targetType={}, targetId={}, type={}",
                userId, request.targetType(), request.targetId(), request.ratingType());
    }

    private void updateRating(Long userId, MessageRatingRequestDTO request,
                            Map<String, Object> result) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ImReplyRatingPO>();
        wrapper.eq("user_id", userId)
               .eq("target_type", request.targetType())
               .eq("target_id", request.targetId())
               .eq("del_flag", 0);

        ImReplyRatingPO existingRating = ratingMapper.selectOne(wrapper);

        if (existingRating != null) {
            existingRating.setRatingType(request.ratingType());
            existingRating.setRatingContent(request.ratingContent());
            existingRating.setRatingTags(request.ratingTags());
            existingRating.setRatingScore(request.ratingScore() != null ?
                    BigDecimal.valueOf(request.ratingScore()) : null);
            existingRating.setUpdateBy(String.valueOf(userId));

            ratingMapper.updateById(existingRating);

            result.put("success", true);
            result.put("action", "updated");
            result.put("ratingId", existingRating.getRatingId());

            log.info("[IM-Evaluation] 更新评价: userId={}, targetType={}, targetId={}, type={}",
                    userId, request.targetType(), request.targetId(), request.ratingType());
        } else {
            result.put("success", false);
            result.put("message", "评价不存在");
        }
    }

    public Map<String, Object> getRatingStats(String targetType, String targetId) {
        int likeCount = ratingMapper.countLikes(targetType, targetId);
        int dislikeCount = ratingMapper.countDislikes(targetType, targetId);
        BigDecimal totalScore = ratingMapper.sumScore(targetType, targetId);
        int ratingCount = ratingMapper.countRatings(targetType, targetId);

        BigDecimal avgScore = BigDecimal.ZERO;
        if (ratingCount > 0 && totalScore != null) {
            avgScore = totalScore.divide(BigDecimal.valueOf(ratingCount), 2, RoundingMode.HALF_UP);
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("likeCount", likeCount);
        stats.put("dislikeCount", dislikeCount);
        stats.put("totalScore", totalScore != null ? totalScore : BigDecimal.ZERO);
        stats.put("ratingCount", ratingCount);
        stats.put("avgScore", avgScore);

        return stats;
    }

    public ImReplyRatingPO getUserRating(String userId, String targetType, String targetId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ImReplyRatingPO>();
        wrapper.eq("user_id", userId)
               .eq("target_type", targetType)
               .eq("target_id", targetId)
               .eq("del_flag", 0)
               .orderByDesc("create_time")
               .last("LIMIT 1");

        return ratingMapper.selectOne(wrapper);
    }

    public Map<String, Long> getRatingTagsStats(String targetType, String targetId) {
        ImReplyRatingPO rating = getUserRating(null, targetType, targetId);
        if (rating == null || rating.getRatingTags() == null) {
            return Map.of();
        }

        String[] tags = rating.getRatingTags().split(",");
        Map<String, Long> tagStats = new HashMap<>();
        for (String tag : tags) {
            tag = tag.trim();
            if (!tag.isEmpty()) {
                tagStats.merge(tag, 1L, Long::sum);
            }
        }

        return tagStats;
    }

    public List<ImReplyContentPO> getTopRatedReplies(String assistantId, int limit) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ImReplyContentPO>();
        wrapper.eq("assistant_id", assistantId)
               .eq("is_enabled", 1)
               .eq("del_flag", 0)
               .orderByDesc("avg_score", "like_count")
               .last("LIMIT " + limit);

        return contentMapper.selectList(wrapper);
    }

    public List<ImReplyContentPO> getFrequentlyUsedReplies(String assistantId, int limit) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ImReplyContentPO>();
        wrapper.eq("assistant_id", assistantId)
               .eq("is_enabled", 1)
               .eq("del_flag", 0)
               .orderByDesc("use_count")
               .last("LIMIT " + limit);

        return contentMapper.selectList(wrapper);
    }

    private void updateContentStatsAsync(String targetId) {
        CompletableFuture.runAsync(() -> {
            try {
                updateContentStats(targetId);
            } catch (Exception e) {
                log.warn("[IM-Evaluation] 更新内容统计失败: targetId={}, error={}",
                        targetId, e.getMessage());
            }
        });
    }

    private void updateContentStats(String targetId) {
        int likeCount = ratingMapper.countLikes("reply", targetId);
        int dislikeCount = ratingMapper.countDislikes("reply", targetId);
        BigDecimal totalScore = ratingMapper.sumScore("reply", targetId);
        int ratingCount = ratingMapper.countRatings("reply", targetId);

        ratingMapper.updateRatingStats(targetId, likeCount, dislikeCount,
                totalScore != null ? totalScore : BigDecimal.ZERO, ratingCount);

        if (ratingCount >= 10 && likeCount > dislikeCount * 2) {
            contentMapper.markAsHotspot(targetId);
        }

        log.debug("[IM-Evaluation] 更新统计: targetId={}, like={}, dislike={}, avgScore={}",
                targetId, likeCount, dislikeCount,
                ratingCount > 0 && totalScore != null ?
                        totalScore.divide(BigDecimal.valueOf(ratingCount), 2, RoundingMode.HALF_UP) : 0);
    }

    private void clearContentCache(String targetId) {
        cacheService.evict(ImCaffeineCacheConfig.CACHE_HOTSPOT, targetId);
    }
}
