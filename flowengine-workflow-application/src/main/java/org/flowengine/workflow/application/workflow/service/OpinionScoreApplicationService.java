package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionScoreMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionScorePO;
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

    private final OpinionScoreMapper opinionScoreMapper;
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
        OpinionScorePO existing = opinionScoreMapper.selectByOpinionIdAndUserId(opinionId, userId);
        if (existing != null) {
            // 更新评分
            existing.setScore(score);
            existing.setScoreType(scoreType);
            opinionScoreMapper.updateById(existing);
            return existing.getId();
        }

        // 新增评分
        OpinionScorePO scorePO = new OpinionScorePO();
        scorePO.setOpinionId(opinionId);
        scorePO.setUserId(userId);
        scorePO.setUserName(userName);
        scorePO.setScore(score);
        scorePO.setScoreType(scoreType != null ? scoreType : "STAR");
        scorePO.setCreateTime(LocalDateTime.now());
        opinionScoreMapper.insert(scorePO);

        log.info("添加意见评分成功: id={}", scorePO.getId());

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

        return scorePO.getId();
    }

    /**
     * 获取意见评分列表
     *
     * @param opinionId 意见ID
     * @return 评分列表
     */
    public List<OpinionScorePO> getOpinionScores(String opinionId) {
        log.info("获取意见评分列表: opinionId={}", opinionId);
        return opinionScoreMapper.selectByOpinionId(opinionId);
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

        Double avgScore = opinionScoreMapper.getAverageScore(opinionId);
        int count = opinionScoreMapper.countByOpinionId(opinionId);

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
        OpinionScorePO score = opinionScoreMapper.selectById(id);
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
            opinionScoreMapper.updateById(score);
        }
    }

    /**
     * 获取用户对意见的评分
     *
     * @param opinionId 意见ID
     * @param userId 用户ID
     * @return 评分信息
     */
    public OpinionScorePO getUserOpinionScore(String opinionId, Long userId) {
        log.info("获取用户对意见的评分: opinionId={}, userId={}", opinionId, userId);
        return opinionScoreMapper.selectByOpinionIdAndUserId(opinionId, userId);
    }
}
