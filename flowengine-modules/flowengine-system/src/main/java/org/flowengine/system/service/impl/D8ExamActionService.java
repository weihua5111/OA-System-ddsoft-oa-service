package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD8ExamGovernance;
import org.flowengine.system.mapper.SysD8ExamGovernanceMapper;
import org.flowengine.system.service.D8ExamActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 考试治理：AI 评分只作建议，最终成绩必须人工复核；作弊标记冻结成绩发布。 */
@Service
@RequiredArgsConstructor
public class D8ExamActionService implements D8ExamActionPort {

    private static final BigDecimal MIN_SCORE = BigDecimal.ZERO;
    private static final BigDecimal MAX_SCORE = BigDecimal.valueOf(100);

    private final SysD8ExamGovernanceMapper mapper;
    private final D8ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> aiGrade(Long examId, Long answerSheetId, BigDecimal aiScore, String requestKey) {
        String tenantId = support.requirePermission("exam:take:answer");
        requireTargets(examId, answerSheetId);
        requireScore(aiScore, "D8_EXAM_SCORE_INVALID");
        SysD8ExamGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        requireNotFrozenOrPublished(tenantId, answerSheetId);
        SysD8ExamGovernance row = newRow(tenantId, examId, answerSheetId, "AI_GRADE", "AI_GRADED", requestKey);
        row.setAiScore(aiScore);
        mapper.insert(row);
        support.appendEvent("D8ExamAiGraded", "D8ExamGovernance", String.valueOf(row.getId()), tenantId,
                Map.of("examId", examId, "answerSheetId", answerSheetId, "aiScore", aiScore, "status", "AI_GRADED"));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reviewScore(Long examId, Long answerSheetId, BigDecimal humanScore,
                                           boolean publish, String requestKey) {
        String tenantId = support.requirePermission("exam:manage:edit");
        requireTargets(examId, answerSheetId);
        requireScore(humanScore, "D8_EXAM_SCORE_INVALID");
        SysD8ExamGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        requireNotFrozenOrPublished(tenantId, answerSheetId);
        SysD8ExamGovernance aiRow = latest(tenantId, answerSheetId, "AI_GRADED");
        if (aiRow == null) {
            throw new ServiceException("[D8_EXAM_HUMAN_REVIEW_REQUIRED] 缺少 AI 阅卷记录，需先完成初评");
        }
        BigDecimal delta = humanScore.subtract(aiRow.getAiScore() == null ? BigDecimal.ZERO : aiRow.getAiScore());
        SysD8ExamGovernance row = newRow(tenantId, examId, answerSheetId, "REVIEW",
                publish ? "PUBLISHED" : "REVIEWED", requestKey);
        row.setAiScore(aiRow.getAiScore());
        row.setHumanScore(humanScore);
        row.setScoreDelta(delta);
        mapper.insert(row);
        if (publish) {
            Map<String, Object> body = Map.of("examId", examId, "answerSheetId", answerSheetId,
                    "humanScore", humanScore, "aiScore", row.getAiScore(), "scoreDelta", delta);
            support.appendEvent("D8ExamScorePublished", "D8ExamGovernance", String.valueOf(row.getId()), tenantId, body);
        }
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> flagCheat(Long examId, Long answerSheetId, String reason, String requestKey) {
        String tenantId = support.requirePermission("exam:manage:edit");
        requireTargets(examId, answerSheetId);
        String safeReason = reason == null ? "" : reason.trim();
        if (safeReason.isEmpty()) {
            throw new ServiceException("[D8_EXAM_REASON_REQUIRED] 作弊标记原因不能为空");
        }
        SysD8ExamGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        SysD8ExamGovernance row = newRow(tenantId, examId, answerSheetId, "FLAG_CHEAT", "FLAGGED", requestKey);
        row.setAntiCheatFlag(true);
        row.setReason(safeReason.length() > 500 ? safeReason.substring(0, 500) : safeReason);
        mapper.insert(row);
        support.appendEvent("D8ExamAntiCheatFlagged", "D8ExamGovernance", String.valueOf(row.getId()), tenantId,
                Map.of("examId", examId, "answerSheetId", answerSheetId, "reason", row.getReason()));
        return result(row, false);
    }

    @Override
    public List<SysD8ExamGovernance> query(Long examId, String status) {
        String tenantId = support.requirePermission("exam:manage:query");
        return mapper.selectList(new LambdaQueryWrapper<SysD8ExamGovernance>()
                .eq(SysD8ExamGovernance::getTenantId, tenantId)
                .eq(examId != null, SysD8ExamGovernance::getExamId, examId)
                .eq(status != null && !status.isBlank(), SysD8ExamGovernance::getStatus, status)
                .orderByDesc(SysD8ExamGovernance::getCreatedAt));
    }

    private void requireTargets(Long examId, Long answerSheetId) {
        if (examId == null || answerSheetId == null) {
            throw new ServiceException("[D8_EXAM_TARGET_REQUIRED] 考试与答卷 ID 不能为空");
        }
    }

    private void requireScore(BigDecimal score, String code) {
        if (score == null || score.compareTo(MIN_SCORE) < 0 || score.compareTo(MAX_SCORE) > 0) {
            throw new ServiceException("[" + code + "] 成绩须在 0..100 之间");
        }
    }

    private void requireNotFrozenOrPublished(String tenantId, Long answerSheetId) {
        if (latest(tenantId, answerSheetId, "FLAGGED") != null) {
            throw new ServiceException("[D8_EXAM_SHEET_FLAGGED] 答卷已标记作弊，禁止阅卷或发布成绩");
        }
        if (latest(tenantId, answerSheetId, "PUBLISHED") != null) {
            throw new ServiceException("[D8_EXAM_SCORE_ALREADY_PUBLISHED] 答卷成绩已发布");
        }
    }

    private SysD8ExamGovernance latest(String tenantId, Long answerSheetId, String status) {
        return mapper.selectOne(new LambdaQueryWrapper<SysD8ExamGovernance>()
                .eq(SysD8ExamGovernance::getTenantId, tenantId)
                .eq(SysD8ExamGovernance::getAnswerSheetId, answerSheetId)
                .eq(SysD8ExamGovernance::getStatus, status)
                .orderByDesc(SysD8ExamGovernance::getCreatedAt)
                .last("LIMIT 1"));
    }

    private SysD8ExamGovernance byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<SysD8ExamGovernance>()
                .eq(SysD8ExamGovernance::getTenantId, tenantId)
                .eq(SysD8ExamGovernance::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    private SysD8ExamGovernance newRow(String tenantId, Long examId, Long answerSheetId,
                                       String action, String status, String requestKey) {
        SysD8ExamGovernance row = new SysD8ExamGovernance();
        row.setTenantId(tenantId);
        row.setExamId(examId);
        row.setAnswerSheetId(answerSheetId);
        row.setAction(action);
        row.setStatus(status);
        row.setAntiCheatFlag(false);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    private Map<String, Object> result(SysD8ExamGovernance row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("examId", row.getExamId());
        out.put("answerSheetId", row.getAnswerSheetId());
        out.put("status", row.getStatus());
        out.put("aiScore", row.getAiScore());
        out.put("humanScore", row.getHumanScore());
        out.put("scoreDelta", row.getScoreDelta());
        out.put("antiCheatFlag", row.getAntiCheatFlag());
        out.put("idempotent", idempotent);
        return out;
    }
}
