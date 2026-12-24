package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD8QaGovernance;
import org.flowengine.system.mapper.SysD8QaGovernanceMapper;
import org.flowengine.system.service.D8QaActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 问答治理：AI 回答显式标注、重复度检测、悬赏按问题单次结算。 */
@Service
@RequiredArgsConstructor
public class D8QaActionService implements D8QaActionPort {

    private static final int MAX_BOUNTY = 10000;
    private static final Pattern XSS = Pattern.compile(
            "(?is)<\\s*script\\b.*?</\\s*script\\s*>|<\\s*script\\b[^>]*/?>|javascript\\s*:|\\son[a-z]+\\s*=");

    private final SysD8QaGovernanceMapper mapper;
    private final D8ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> draft(Long questionId, String content, String requestKey) {
        String tenantId = support.requirePermission("answer:answer:publish");
        if (questionId == null) {
            throw new ServiceException("[D8_QA_QUESTION_REQUIRED] 问题 ID 不能为空");
        }
        String clean = clean(content);
        if (clean.isEmpty()) {
            throw new ServiceException("[D8_QA_CONTENT_REQUIRED] 回答内容不能为空");
        }
        SysD8QaGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        List<SysD8QaGovernance> existing = draftsOf(tenantId, questionId);
        BigDecimal score = duplicateScore(clean, existing);
        SysD8QaGovernance row = newRow(tenantId, questionId, "DRAFT", "DRAFT", requestKey);
        row.setAnswerId(null);
        row.setContent(clean);
        row.setAiGenerated(true);
        row.setAiLabel("AI 草稿待人工确认");
        row.setDuplicateScore(score);
        mapper.insert(row);
        support.appendEvent("D8QaDraftCreated", "D8QaGovernance", String.valueOf(row.getId()), tenantId,
                Map.of("questionId", questionId, "aiGenerated", true, "duplicateScore", score));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> adopt(Long questionId, Long answerId, int bountyPoints, String requestKey) {
        String tenantId = support.requirePermission("answer:admin:edit");
        if (questionId == null || answerId == null) {
            throw new ServiceException("[D8_QA_ADOPT_TARGET_REQUIRED] 问题与回答 ID 不能为空");
        }
        if (bountyPoints < 0 || bountyPoints > MAX_BOUNTY) {
            throw new ServiceException("[D8_QA_BOUNTY_INVALID] 悬赏积分范围非法");
        }
        SysD8QaGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        if (settled(tenantId, questionId) != null) {
            throw new ServiceException("[D8_QA_BOUNTY_ALREADY_SETTLED] 该问题悬赏已结算");
        }
        SysD8QaGovernance row = newRow(tenantId, questionId, "ADOPT", "SETTLED", requestKey);
        row.setAnswerId(answerId);
        row.setBountyPoints(bountyPoints);
        row.setAiGenerated(false);
        mapper.insert(row);
        Map<String, Object> detail = Map.of("questionId", questionId, "answerId", answerId, "bountyPoints", bountyPoints);
        support.appendEvent("D8QaAnswerAdopted", "D8QaGovernance", String.valueOf(row.getId()), tenantId, detail);
        if (bountyPoints > 0) {
            support.appendEvent("D8QaBountySettled", "D8QaGovernance", String.valueOf(row.getId()), tenantId, detail);
        }
        return result(row, false);
    }

    @Override
    public Map<String, Object> duplicateCheck(Long questionId, String content) {
        String tenantId = support.requirePermission("answer:question:list");
        if (questionId == null) {
            throw new ServiceException("[D8_QA_QUESTION_REQUIRED] 问题 ID 不能为空");
        }
        String clean = clean(content);
        List<SysD8QaGovernance> existing = draftsOf(tenantId, questionId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("questionId", questionId);
        out.put("existingCount", existing.size());
        out.put("duplicateScore", duplicateScore(clean, existing));
        return out;
    }

    @Override
    public List<SysD8QaGovernance> query(Long questionId, String status) {
        String tenantId = support.requirePermission("answer:question:list");
        return mapper.selectList(new LambdaQueryWrapper<SysD8QaGovernance>()
                .eq(SysD8QaGovernance::getTenantId, tenantId)
                .eq(questionId != null, SysD8QaGovernance::getQuestionId, questionId)
                .eq(status != null && !status.isBlank(), SysD8QaGovernance::getStatus, status)
                .orderByDesc(SysD8QaGovernance::getCreatedAt));
    }

    private SysD8QaGovernance byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<SysD8QaGovernance>()
                .eq(SysD8QaGovernance::getTenantId, tenantId)
                .eq(SysD8QaGovernance::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    private SysD8QaGovernance settled(String tenantId, Long questionId) {
        return mapper.selectOne(new LambdaQueryWrapper<SysD8QaGovernance>()
                .eq(SysD8QaGovernance::getTenantId, tenantId)
                .eq(SysD8QaGovernance::getQuestionId, questionId)
                .eq(SysD8QaGovernance::getStatus, "SETTLED")
                .last("LIMIT 1"));
    }

    private List<SysD8QaGovernance> draftsOf(String tenantId, Long questionId) {
        return mapper.selectList(new LambdaQueryWrapper<SysD8QaGovernance>()
                .eq(SysD8QaGovernance::getTenantId, tenantId)
                .eq(SysD8QaGovernance::getQuestionId, questionId)
                .eq(SysD8QaGovernance::getStatus, "DRAFT"));
    }

    private BigDecimal duplicateScore(String candidate, List<SysD8QaGovernance> existing) {
        if (candidate.isEmpty() || existing.isEmpty()) {
            return BigDecimal.ZERO;
        }
        double best = 0;
        for (SysD8QaGovernance row : existing) {
            String other = row.getContent() == null ? "" : row.getContent();
            if (candidate.equals(other)) {
                best = 1;
                break;
            }
            if (!other.isEmpty()) {
                int overlap = 0;
                for (int i = 0; i + 1 < candidate.length(); i++) {
                    String bigram = candidate.substring(i, i + 2);
                    if (other.contains(bigram)) {
                        overlap++;
                    }
                }
                double total = Math.max(1, candidate.length() - 1);
                best = Math.max(best, overlap / total);
            }
        }
        return BigDecimal.valueOf(best).setScale(3, RoundingMode.HALF_UP);
    }

    private SysD8QaGovernance newRow(String tenantId, Long questionId, String action, String status, String requestKey) {
        SysD8QaGovernance row = new SysD8QaGovernance();
        row.setTenantId(tenantId);
        row.setQuestionId(questionId);
        row.setAction(action);
        row.setStatus(status);
        row.setBountyPoints(0);
        row.setAiGenerated(false);
        row.setDuplicateScore(BigDecimal.ZERO);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    private String clean(String value) {
        if (value == null) {
            return "";
        }
        if (XSS.matcher(value).find()) {
            throw new ServiceException("[D8_QA_XSS_BLOCKED] 回答内容包含脚本注入");
        }
        String trimmed = value.trim();
        return trimmed.length() > 8000 ? trimmed.substring(0, 8000) : trimmed;
    }

    private Map<String, Object> result(SysD8QaGovernance row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("questionId", row.getQuestionId());
        out.put("answerId", row.getAnswerId());
        out.put("status", row.getStatus());
        out.put("bountyPoints", row.getBountyPoints());
        out.put("aiGenerated", row.getAiGenerated());
        out.put("aiLabel", row.getAiLabel());
        out.put("idempotent", idempotent);
        return out;
    }
}
