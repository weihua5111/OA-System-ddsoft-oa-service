package org.flowengine.community.config;


import org.flowengine.common.redis.utils.RedisUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.service.CommunityCachePort;
import org.flowengine.community.common.constant.CommunityConstants;
import org.flowengine.community.common.util.CommunityCacheUtil;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 社区模块通用缓存服务 - 多级缓存版本
 * <p>
 * 对齐《高性能与高并发规范》第四章4.1-4.3节要求：
 * - 每个模块独立Redis缓存命名空间
 * - L1 Caffeine本地缓存 + L2 Redis分布式缓存
 * - 布隆过滤器防止缓存穿透
 * - 缓存更新遵循Cache-Aside模式
 */
@Service
@RequiredArgsConstructor
public class CommunityCacheService implements CommunityCachePort {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityCacheService.class);

    private final RedisTemplate<String, Object> communityRedisTemplate;
    private final StringRedisTemplate communityStringRedisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== Caffeine L1 缓存注入 ====================
    @Qualifier("questionnaireListCache")
    private final Cache<String, Object> questionnaireListCache;
    @Qualifier("questionnaireDetailCache")
    private final Cache<Long, Object> questionnaireDetailCache;
    @Qualifier("ebookListCache")
    private final Cache<String, Object> ebookListCache;
    @Qualifier("ebookDetailCache")
    private final Cache<Long, Object> ebookDetailCache;
    @Qualifier("chapterContentCache")
    private final Cache<Long, Object> chapterContentCache;
    @Qualifier("shelfCache")
    private final Cache<String, Object> shelfCache;
    @Qualifier("weiboListCache")
    private final Cache<String, Object> weiboListCache;
    @Qualifier("weiboDetailCache")
    private final Cache<Long, Object> weiboDetailCache;

    // ==================== 布隆过滤器注入 ====================
    private final CommunityBloomFilterConfig bloomFilterConfig;

    // ==================== 文章缓存 ====================

    public Map<String, Object> getArticleDetail(Long id) {
        String key = CommunityCacheUtil.articleDetailKey(id);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
        }
        return null;
    }

    public void setArticleDetail(Long id, Map<String, Object> data) {
        String key = CommunityCacheUtil.articleDetailKey(id);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_ARTICLE_DETAIL));
    }

    public void evictArticleDetail(Long id) {
        String key = CommunityCacheUtil.articleDetailKey(id);
        communityRedisTemplate.delete(key);
    }

    public List<Map<String, Object>> getArticleList(String keyword, Long columnId, int pageNo, int pageSize) {
        String key = CommunityCacheUtil.articleListKey(keyword, columnId, pageNo, pageSize);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<List<Map<String, Object>>>() {});
        }
        return null;
    }

    public void setArticleList(String keyword, Long columnId, int pageNo, int pageSize, List<Map<String, Object>> data) {
        String key = CommunityCacheUtil.articleListKey(keyword, columnId, pageNo, pageSize);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_ARTICLE_LIST));
    }

    public void evictArticleListCache() {
        String pattern = CommunityRedisConfig.CACHE_ARTICLE + "list:*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            communityRedisTemplate.delete(keys);
        }
    }

    // ==================== 问答缓存 ====================

    public Map<String, Object> getQuestionDetail(Long id) {
        String key = CommunityCacheUtil.questionDetailKey(id);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
        }
        return null;
    }

    public void setQuestionDetail(Long id, Map<String, Object> data) {
        String key = CommunityCacheUtil.questionDetailKey(id);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_QUESTION_DETAIL));
    }

    public void evictQuestionDetail(Long id) {
        String key = CommunityCacheUtil.questionDetailKey(id);
        communityRedisTemplate.delete(key);
    }

    public void evictQuestionListCache() {
        String pattern = CommunityRedisConfig.CACHE_QUESTION + "list:*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            communityRedisTemplate.delete(keys);
        }
    }

    // ==================== 投票缓存 ====================

    public Map<String, Object> getVoteDetail(Long id) {
        String key = CommunityCacheUtil.voteDetailKey(id);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
        }
        return null;
    }

    public void setVoteDetail(Long id, Map<String, Object> data) {
        String key = CommunityCacheUtil.voteDetailKey(id);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_VOTE));
    }

    public void evictVoteDetail(Long id) {
        String key = CommunityCacheUtil.voteDetailKey(id);
        communityRedisTemplate.delete(key);
    }

    // ==================== 活动缓存 ====================

    public Map<String, Object> getActivityDetail(Long id) {
        String key = CommunityCacheUtil.activityDetailKey(id);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
        }
        return null;
    }

    public void setActivityDetail(Long id, Map<String, Object> data) {
        String key = CommunityCacheUtil.activityDetailKey(id);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_ACTIVITY));
    }

    public void evictActivityDetail(Long id) {
        String key = CommunityCacheUtil.activityDetailKey(id);
        communityRedisTemplate.delete(key);
    }

    public void evictActivityDetail(String id) {
        String key = CommunityCacheUtil.activityDetailKey(Long.parseLong(id));
        communityRedisTemplate.delete(key);
    }

    public void evictActivityListCache() {
        String pattern = CommunityRedisConfig.CACHE_ACTIVITY + "list:*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            communityRedisTemplate.delete(keys);
        }
    }

    // ==================== 通知缓存 ====================

    public List<Map<String, Object>> getNoticeList(Long userId, int pageNo, int pageSize) {
        String key = CommunityCacheUtil.noticeListKey(userId, pageNo, pageSize);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<List<Map<String, Object>>>() {});
        }
        return null;
    }

    public void setNoticeList(Long userId, int pageNo, int pageSize, List<Map<String, Object>> data) {
        String key = CommunityCacheUtil.noticeListKey(userId, pageNo, pageSize);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_NOTICE));
    }

    public void evictNoticeList(Long userId) {
        String pattern = CommunityRedisConfig.CACHE_NOTICE + "list:" + userId + ":*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            communityRedisTemplate.delete(keys);
        }
        communityRedisTemplate.delete(CommunityCacheUtil.noticeUnreadCountKey(userId));
    }

    // ==================== 用户信息缓存 ====================

    public Map<String, Object> getUserInfo(String userId) {
        String key = CommunityCacheUtil.userInfoKey(userId);
        Object cached = communityRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
        }
        return null;
    }

    public void setUserInfo(String userId, Map<String, Object> data) {
        String key = CommunityCacheUtil.userInfoKey(userId);
        communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_USER_INFO));
    }

    public void evictUserInfo(String userId) {
        communityRedisTemplate.delete(CommunityCacheUtil.userInfoKey(userId));
        communityRedisTemplate.delete(CommunityCacheUtil.userFollowCountKey(userId));
        communityRedisTemplate.delete(CommunityCacheUtil.userFansCountKey(userId));
    }

    // ==================== 通用缓存操作 ====================

    public void evictByPrefix(String prefix) {
        Set<String> keys = RedisUtils.keys(prefix);
        if (keys != null && !keys.isEmpty()) {
            communityRedisTemplate.delete(keys);
        }
    }

    // ==================== 问卷缓存 - 高性能多级缓存 ====================

    /**
     * L1 Caffeine缓存 - 问卷列表
     */
    public Map<String, Object> getQuestionnaireListFromL1(String cacheKey) {
        try {
            Object cached = questionnaireListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Cache] L1命中 questionnaire list, key={}", cacheKey);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L1获取失败 questionnaire list, key={}", cacheKey, e);
        }
        return null;
    }

    public void setQuestionnaireListToL1(String cacheKey, Map<String, Object> data) {
        try {
            questionnaireListCache.put(cacheKey, data);
            log.debug("[Cache] L1设置 questionnaire list, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] L1设置失败 questionnaire list, key={}", cacheKey, e);
        }
    }

    /**
     * L2 Redis缓存 - 问卷列表
     */
    public Map<String, Object> getQuestionnaireListFromL2(String cacheKey) {
        try {
            String key = CommunityRedisConfig.CACHE_QUESTIONNAIRE + "list:" + cacheKey;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Cache] L2命中 questionnaire list, key={}", cacheKey);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L2获取失败 questionnaire list, key={}", cacheKey, e);
        }
        return null;
    }

    public void setQuestionnaireListToL2(String cacheKey, Map<String, Object> data) {
        try {
            String key = CommunityRedisConfig.CACHE_QUESTIONNAIRE + "list:" + cacheKey;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_QUESTIONNAIRE_LIST));
            log.debug("[Cache] L2设置 questionnaire list, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] L2设置失败 questionnaire list, key={}", cacheKey, e);
        }
    }

    /**
     * L1 Caffeine缓存 - 问卷详情
     */
    public Map<String, Object> getQuestionnaireDetailFromL1(Long id) {
        try {
            Object cached = questionnaireDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Cache] L1命中 questionnaire detail, id={}", id);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L1获取失败 questionnaire detail, id={}", id, e);
        }
        return null;
    }

    public void setQuestionnaireDetailToL1(Long id, Map<String, Object> data) {
        try {
            questionnaireDetailCache.put(id, data);
            log.debug("[Cache] L1设置 questionnaire detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Cache] L1设置失败 questionnaire detail, id={}", id, e);
        }
    }

    /**
     * L2 Redis缓存 - 问卷详情
     */
    public Map<String, Object> getQuestionnaireDetailFromL2(Long id) {
        try {
            String key = CommunityCacheUtil.questionnaireDetailKey(id);
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Cache] L2命中 questionnaire detail, id={}", id);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L2获取失败 questionnaire detail, id={}", id, e);
        }
        return null;
    }

    public void setQuestionnaireDetailToL2(Long id, Map<String, Object> data) {
        try {
            String key = CommunityCacheUtil.questionnaireDetailKey(id);
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_QUESTIONNAIRE_DETAIL));
            log.debug("[Cache] L2设置 questionnaire detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Cache] L2设置失败 questionnaire detail, id={}", id, e);
        }
    }

    public void evictQuestionnaireDetail(Long id) {
        try {
            questionnaireDetailCache.invalidate(id);
            String key = CommunityCacheUtil.questionnaireDetailKey(id);
            communityRedisTemplate.delete(key);
            log.debug("[Cache] 淘汰 questionnaire detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Cache] 淘汰失败 questionnaire detail, id={}", id, e);
        }
    }

    public void evictQuestionnaireListCache() {
        try {
            questionnaireListCache.invalidateAll();
            String pattern = CommunityRedisConfig.CACHE_QUESTIONNAIRE + "list:*";
            Set<String> keys = RedisUtils.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                communityRedisTemplate.delete(keys);
            }
            log.debug("[Cache] 淘汰 questionnaire list cache");
        } catch (Exception e) {
            log.warn("[Cache] 淘汰失败 questionnaire list cache", e);
        }
    }

    /**
     * 问卷统计缓存
     */
    public Map<String, Object> getQuestionnaireStatisticsFromCache(String cacheKey) {
        try {
            String key = CommunityRedisConfig.CACHE_QUESTIONNAIRE + "statistics:" + cacheKey;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] 获取问卷统计失败, key={}", cacheKey, e);
        }
        return null;
    }

    public void setQuestionnaireStatisticsToCache(String cacheKey, Map<String, Object> data, int minutes) {
        try {
            String key = CommunityRedisConfig.CACHE_QUESTIONNAIRE + "statistics:" + cacheKey;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofMinutes(minutes));
            log.debug("[Cache] 设置问卷统计, key={}, ttl={}min", cacheKey, minutes);
        } catch (Exception e) {
            log.warn("[Cache] 设置问卷统计失败, key={}", cacheKey, e);
        }
    }

    /**
     * 布隆过滤器 - 问卷是否存在
     */
    public boolean existsInBloomFilter(String type, Long id) {
        try {
            return switch (type) {
                case "questionnaire" -> bloomFilterConfig.questionnaireExists(id);
                case "ebook" -> bloomFilterConfig.ebookExists(id);
                case "article" -> bloomFilterConfig.articleExists(id);
                case "question" -> bloomFilterConfig.questionExists(id);
                default -> true;
            };
        } catch (Exception e) {
            log.warn("[Cache] 布隆过滤器检查失败, type={}, id={}", type, id, e);
            return true; // 失败时放行
        }
    }

    // ==================== 电子书缓存 - 高性能多级缓存 ====================

    /**
     * L1 Caffeine缓存 - 电子书列表
     */
    public Map<String, Object> getEbookListFromL1(String cacheKey) {
        try {
            Object cached = ebookListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Cache] L1命中 ebook list, key={}", cacheKey);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L1获取失败 ebook list, key={}", cacheKey, e);
        }
        return null;
    }

    public void setEbookListToL1(String cacheKey, Map<String, Object> data) {
        try {
            ebookListCache.put(cacheKey, data);
            log.debug("[Cache] L1设置 ebook list, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] L1设置失败 ebook list, key={}", cacheKey, e);
        }
    }

    /**
     * L2 Redis缓存 - 电子书列表
     */
    public Map<String, Object> getEbookListFromL2(String cacheKey) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "list:" + cacheKey;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Cache] L2命中 ebook list, key={}", cacheKey);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L2获取失败 ebook list, key={}", cacheKey, e);
        }
        return null;
    }

    public void setEbookListToL2(String cacheKey, Map<String, Object> data) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "list:" + cacheKey;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_EBOOK_LIST));
            log.debug("[Cache] L2设置 ebook list, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] L2设置失败 ebook list, key={}", cacheKey, e);
        }
    }

    /**
     * L1 Caffeine缓存 - 电子书详情
     */
    public Map<String, Object> getEbookDetailFromL1(Long id) {
        try {
            Object cached = ebookDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Cache] L1命中 ebook detail, id={}", id);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L1获取失败 ebook detail, id={}", id, e);
        }
        return null;
    }

    public void setEbookDetailToL1(Long id, Map<String, Object> data) {
        try {
            ebookDetailCache.put(id, data);
            log.debug("[Cache] L1设置 ebook detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Cache] L1设置失败 ebook detail, id={}", id, e);
        }
    }

    /**
     * L2 Redis缓存 - 电子书详情
     */
    public Map<String, Object> getEbookDetailFromL2(Long id) {
        try {
            String key = CommunityCacheUtil.ebookDetailKey(id);
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Cache] L2命中 ebook detail, id={}", id);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L2获取失败 ebook detail, id={}", id, e);
        }
        return null;
    }

    public void setEbookDetailToL2(Long id, Map<String, Object> data) {
        try {
            String key = CommunityCacheUtil.ebookDetailKey(id);
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_EBOOK_DETAIL));
            log.debug("[Cache] L2设置 ebook detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Cache] L2设置失败 ebook detail, id={}", id, e);
        }
    }

    /**
     * L1 Caffeine缓存 - 章节内容（30秒，保证阅读流畅）
     */
    public Map<String, Object> getChapterContentFromL1(Long chapterId) {
        try {
            Object cached = chapterContentCache.getIfPresent(chapterId);
            if (cached != null) {
                log.debug("[Cache] L1命中 chapter content, id={}", chapterId);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L1获取失败 chapter content, id={}", chapterId, e);
        }
        return null;
    }

    public void setChapterContentToL1(Long chapterId, Map<String, Object> data) {
        try {
            chapterContentCache.put(chapterId, data);
            log.debug("[Cache] L1设置 chapter content, id={}", chapterId);
        } catch (Exception e) {
            log.warn("[Cache] L1设置失败 chapter content, id={}", chapterId, e);
        }
    }

    /**
     * L2 Redis缓存 - 章节内容
     */
    public Map<String, Object> getChapterContentFromL2(Long chapterId) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "chapter:" + chapterId;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Cache] L2命中 chapter content, id={}", chapterId);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L2获取失败 chapter content, id={}", chapterId, e);
        }
        return null;
    }

    public void setChapterContentToL2(Long chapterId, Map<String, Object> data) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "chapter:" + chapterId;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofSeconds(CommunityConstants.CACHE_TTL_EBOOK_CHAPTER));
            log.debug("[Cache] L2设置 chapter content, id={}", chapterId);
        } catch (Exception e) {
            log.warn("[Cache] L2设置失败 chapter content, id={}", chapterId, e);
        }
    }

    /**
     * 章节列表缓存
     */
    public Map<String, Object> getEbookChapterListFromCache(String cacheKey) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "chapters:" + cacheKey;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] 获取章节列表失败, key={}", cacheKey, e);
        }
        return null;
    }

    public void setEbookChapterListToCache(String cacheKey, Map<String, Object> data, int minutes) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "chapters:" + cacheKey;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofMinutes(minutes));
            log.debug("[Cache] 设置章节列表, key={}, ttl={}min", cacheKey, minutes);
        } catch (Exception e) {
            log.warn("[Cache] 设置章节列表失败, key={}", cacheKey, e);
        }
    }

    /**
     * L1 Caffeine缓存 - 书架（1分钟，用户数据变化频繁）
     */
    public Map<String, Object> getShelfFromL1(String cacheKey) {
        try {
            Object cached = shelfCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Cache] L1命中 shelf, key={}", cacheKey);
                return objectMapper.convertValue(cached, new TypeReference<Map<String, Object>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] L1获取失败 shelf, key={}", cacheKey, e);
        }
        return null;
    }

    public void setShelfToL1(String cacheKey, Map<String, Object> data) {
        try {
            shelfCache.put(cacheKey, data);
            log.debug("[Cache] L1设置 shelf, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] L1设置失败 shelf, key={}", cacheKey, e);
        }
    }

    public void evictShelfFromL1(String cacheKey) {
        try {
            shelfCache.invalidate(cacheKey);
            log.debug("[Cache] 淘汰 shelf L1, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] 淘汰失败 shelf L1, key={}", cacheKey, e);
        }
    }

    /**
     * 收藏缓存
     */
    public List<Map<String, Object>> getFavoritesFromCache(String cacheKey) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "favorites:" + cacheKey;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.convertValue(cached, new TypeReference<List<Map<String, Object>>>() {});
            }
        } catch (Exception e) {
            log.warn("[Cache] 获取收藏失败, key={}", cacheKey, e);
        }
        return null;
    }

    public void setFavoritesToCache(String cacheKey, List<Map<String, Object>> data, int minutes) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "favorites:" + cacheKey;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofMinutes(minutes));
            log.debug("[Cache] 设置收藏, key={}, ttl={}min", cacheKey, minutes);
        } catch (Exception e) {
            log.warn("[Cache] 设置收藏失败, key={}", cacheKey, e);
        }
    }

    public void evictFavoritesFromCache(String cacheKey) {
        try {
            String key = CommunityRedisConfig.CACHE_EBOOK + "favorites:" + cacheKey;
            communityRedisTemplate.delete(key);
            log.debug("[Cache] 淘汰收藏缓存, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Cache] 淘汰失败 favorites cache, key={}", cacheKey, e);
        }
    }

    /**
     * 电子书详情缓存淘汰
     */
    public void evictEbookDetail(Long id) {
        try {
            ebookDetailCache.invalidate(id);
            String key = CommunityCacheUtil.ebookDetailKey(id);
            communityRedisTemplate.delete(key);
            log.debug("[Cache] 淘汰 ebook detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Cache] 淘汰 ebook detail 失败, id={}", id, e);
        }
    }

    public void evictEbookListCache() {
        try {
            ebookListCache.invalidateAll();
            String pattern = CommunityRedisConfig.CACHE_EBOOK + "list:*";
            Set<String> keys = RedisUtils.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                communityRedisTemplate.delete(keys);
            }
            log.debug("[Cache] 淘汰 ebook list cache");
        } catch (Exception e) {
            log.warn("[Cache] 淘汰 ebook list cache 失败", e);
        }
    }

    // ==================== 微博缓存（L1 Caffeine + L2 Redis）====================

    private static final String CACHE_WEIBO = "community:weibo:";
    private static final int L2_TTL_WEIBO_LIST = 5;
    private static final int L2_TTL_WEIBO_DETAIL = 10;

    /** 微博列表 - L1 查询 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getWeiboListFromL1(String cacheKey) {
        try {
            Object cached = weiboListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Weibo] L1缓存命中, key={}", cacheKey);
                return (Map<String, Object>) cached;
            }
        } catch (Exception e) {
            log.warn("[Weibo] L1获取失败, key={}", cacheKey, e);
        }
        return null;
    }

    /** 微博列表 - L1 设置 */
    public void setWeiboListToL1(String cacheKey, Map<String, Object> data) {
        try {
            weiboListCache.put(cacheKey, data);
            log.debug("[Weibo] L1设置, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Weibo] L1设置失败, key={}", cacheKey, e);
        }
    }

    /** 微博列表 - L2 查询 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getWeiboListFromL2(String cacheKey) {
        try {
            String key = CACHE_WEIBO + "list:" + cacheKey;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Weibo] L2缓存命中, key={}", cacheKey);
                return (Map<String, Object>) cached;
            }
        } catch (Exception e) {
            log.warn("[Weibo] L2获取失败, key={}", cacheKey, e);
        }
        return null;
    }

    /** 微博列表 - L2 设置 */
    public void setWeiboListToL2(String cacheKey, Map<String, Object> data) {
        try {
            String key = CACHE_WEIBO + "list:" + cacheKey;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofMinutes(L2_TTL_WEIBO_LIST));
            log.debug("[Weibo] L2设置, key={}, ttl={}min", cacheKey, L2_TTL_WEIBO_LIST);
        } catch (Exception e) {
            log.warn("[Weibo] L2设置失败, key={}", cacheKey, e);
        }
    }

    /** 微博列表缓存淘汰 */
    public void evictWeiboListCache() {
        try {
            weiboListCache.invalidateAll();
            var keys = RedisUtils.keys(CACHE_WEIBO + "list:*");
            if (keys != null && !keys.isEmpty()) {
                communityRedisTemplate.delete(keys);
            }
            log.debug("[Weibo] 列表缓存淘汰成功");
        } catch (Exception e) {
            log.warn("[Weibo] 列表缓存淘汰失败", e);
        }
    }

    /** 微博详情 - L1 查询 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getWeiboDetailFromL1(Long id) {
        try {
            Object cached = weiboDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Weibo] L1缓存命中, id={}", id);
                return (Map<String, Object>) cached;
            }
        } catch (Exception e) {
            log.warn("[Weibo] L1获取失败, id={}", id, e);
        }
        return null;
    }

    /** 微博详情 - L1 设置 */
    public void setWeiboDetailToL1(Long id, Map<String, Object> data) {
        try {
            weiboDetailCache.put(id, data);
            log.debug("[Weibo] L1设置, id={}", id);
        } catch (Exception e) {
            log.warn("[Weibo] L1设置失败, id={}", id, e);
        }
    }

    /** 微博详情 - L2 查询 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getWeiboDetailFromL2(Long id) {
        try {
            String key = CACHE_WEIBO + "detail:" + id;
            Object cached = communityRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Weibo] L2缓存命中, id={}", id);
                return (Map<String, Object>) cached;
            }
        } catch (Exception e) {
            log.warn("[Weibo] L2获取失败, id={}", id, e);
        }
        return null;
    }

    /** 微博详情 - L2 设置 */
    public void setWeiboDetailToL2(Long id, Map<String, Object> data) {
        try {
            String key = CACHE_WEIBO + "detail:" + id;
            communityRedisTemplate.opsForValue().set(key, data, Duration.ofMinutes(L2_TTL_WEIBO_DETAIL));
            log.debug("[Weibo] L2设置, id={}, ttl={}min", id, L2_TTL_WEIBO_DETAIL);
        } catch (Exception e) {
            log.warn("[Weibo] L2设置失败, id={}", id, e);
        }
    }

    /** 微博详情缓存淘汰 */
    public void evictWeiboDetail(Long id) {
        try {
            weiboDetailCache.invalidate(id);
            String key = CACHE_WEIBO + "detail:" + id;
            communityRedisTemplate.delete(key);
            log.debug("[Weibo] 详情缓存淘汰, id={}", id);
        } catch (Exception e) {
            log.warn("[Weibo] 详情缓存淘汰失败, id={}", id, e);
        }
    }

    /** 微博点赞状态 - L2 查询 */
    public Boolean getFromL2Like(String likeKey) {
        try {
            String key = CACHE_WEIBO + likeKey;
            Object cached = communityStringRedisTemplate.opsForValue().get(key);
            return cached != null ? Boolean.TRUE : null;
        } catch (Exception e) {
            log.warn("[Weibo] 点赞状态查询失败, key={}", likeKey, e);
        }
        return null;
    }

    /** 微博点赞状态 - L2 设置 */
    public void setLikeToCache(String likeKey, Boolean liked) {
        try {
            String key = CACHE_WEIBO + likeKey;
            communityStringRedisTemplate.opsForValue().set(key, liked ? "1" : "0", Duration.ofHours(24));
            log.debug("[Weibo] 点赞状态缓存, key={}, liked={}", likeKey, liked);
        } catch (Exception e) {
            log.warn("[Weibo] 点赞状态缓存失败, key={}", likeKey, e);
        }
    }

    /** 微博点赞状态删除 */
    public void removeLikeFromCache(String likeKey) {
        try {
            String key = CACHE_WEIBO + likeKey;
            communityStringRedisTemplate.delete(key);
            log.debug("[Weibo] 点赞状态缓存删除, key={}", likeKey);
        } catch (Exception e) {
            log.warn("[Weibo] 点赞状态缓存删除失败, key={}", likeKey, e);
        }
    }
}
