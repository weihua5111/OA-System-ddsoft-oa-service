package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.OpinionScore;
import org.flowengine.workflow.domain.repository.OpinionScoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 意见评分服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OpinionScoreApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OpinionScoreApplicationService.class);

    private final OpinionScoreRepository opinionScoreRepository;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 添加意见评分
     *
     * @param opinionId 意见ID
     * @param userId 评分用户ID
     * @param userName 评分用户名称
     * @param score 评分星级(1-5)
     * @param scoreType 评分类型
     * @return 评分ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addOpinionScore(String opinionId, Long userId, String userName, Integer score, String scoreType) {
        log.info("添加意见评分: opinionId={}, userId={}, score={}", opinionId, userId, score);

        // 检查是否已评分
        OpinionScore existing = opinionScoreRepository.findByOpinionIdAndUserId(opinionId, userId);
        if (existing != null) {
            // 更新评分
            existing.setScore(score);
            existing.setScoreType(scoreType);
            opinionScoreRepository.update(existing);
            return existing.getId();
        }

        // 新增评分
        OpinionScore scorePO = new OpinionScore();
        scorePO.setOpinionId(opinionId);
        scorePO.setUserId(userId);
        scorePO.setUserName(userName);
        scorePO.setScore(score);
        scorePO.setScoreType(scoreType != null ? scoreType : "STAR");
        scorePO.setCreateTime(LocalDateTime.now());
        OpinionScore saved = opinionScoreRepository.save(scorePO);

        log.info("添加意见评分成功: id={}", saved.getId());

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    null, null, null,
                    "ADD_OPINION_SCORE",
                    userId != null ? String.valueOf(userId) : "unknown",
                    userName,
                    "添加意见评分（" + score + "星）",
                    null, null, null,
                    String.format("{\"opinionId\":\"%s\",\"score\":%d,\"scoreType\":\"%s\"}",
                            opinionId, score, scoreType != null ? scoreType : ""));
        } catch (Exception logErr) {
            log.warn("[意见评分] 操作日志写入失败（不影响评分）: opinionId={}, err={}", opinionId, logErr.getMessage());
        }

        return saved.getId();
    }

    /**
     * 获取意见评分列表
     *
     * @param opinionId 意见ID
     * @return 评分列表
     */
    public List<OpinionScore> getOpinionScores(String opinionId) {
        log.info("获取意见评分列表: opinionId={}", opinionId);
        return opinionScoreRepository.findByOpinionId(opinionId);
    }

    /**
     * 获取意见评分统计
     *
     * @param opinionId 意见ID
     * @return 评分统计信息
     */
    public Map<String, Object> getOpinionScoreStats(String opinionId) {
        log.info("获取意见评分统计: opinionId={}", opinionId);

        Map<String, Object> stats = new HashMap<>();

        Double avgScore = opinionScoreRepository.getAverageScore(opinionId);
        int count = opinionScoreRepository.countByOpinionId(opinionId);

        stats.put("averageScore", avgScore != null ? avgScore : 0.0);
        stats.put("scoreCount", count);

        return stats;
    }

    /**
     * 删除意见评分
     *
     * @param id 评分ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteOpinionScore(Long id) {
        log.info("删除意见评分: id={}", id);
        OpinionScore score = opinionScoreRepository.findById(id);
        if (score != null) {
            // 20260729-新增：写操作日志到 fe_wf_operate_log。
            try {
                processOperateLogService.addInstOperateLog(
                        null, null, null,
                        "DELETE_OPINION_SCORE",
                        score.getUserId() != null ? String.valueOf(score.getUserId()) : "unknown",
                        score.getUserName(),
                        "删除意见评分（" + score.getScore() + "星）",
                        null, null, null,
                        String.format("{\"opinionId\":\"%s\",\"scoreId\":%d}", score.getOpinionId(), id));
            } catch (Exception logErr) {
                log.warn("[意见评分] 操作日志写入失败（不影响删除）: id={}, err={}", id, logErr.getMessage());
            }
            score.setDelFlag(1);
            opinionScoreRepository.update(score);
        }
    }

    /**
     * 获取用户对意见的评分
     *
     * @param opinionId 意见ID
     * @param userId 用户ID
     * @return 评分信息
     */
    public OpinionScore getUserOpinionScore(String opinionId, Long userId) {
        log.info("获取用户对意见的评分: opinionId={}, userId={}", opinionId, userId);
        return opinionScoreRepository.findByOpinionIdAndUserId(opinionId, userId);
    }
}
