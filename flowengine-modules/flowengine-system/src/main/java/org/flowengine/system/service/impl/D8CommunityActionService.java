package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD8CommunityGovernance;
import org.flowengine.system.mapper.SysD8CommunityGovernanceMapper;
import org.flowengine.system.service.D8CommunityActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 社区治理：敏感内容强制驳回、申诉可追溯、积分增减按请求键幂等并写 Outbox。 */
@Service
@RequiredArgsConstructor
public class D8CommunityActionService implements D8CommunityActionPort {

    private static final Set<String> SUBJECT_TYPES = Set.of("POST", "VOTE", "ACTIVITY", "REPORT", "APPEAL");
    private static final Set<String> DECISIONS = Set.of("PUBLISH", "REJECT", "CLOSE");
    private static final int MAX_POINTS = 1000;
    private static final List<String> SENSITIVE = List.of("赌博", "诈骗", "违禁");

    private final SysD8CommunityGovernanceMapper mapper;
    private final D8ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> moderate(String subjectType, Long subjectId, String decision, String reason, String requestKey) {
        String tenantId = support.requirePermission("community:group:add");
        if (subjectType == null || !SUBJECT_TYPES.contains(subjectType)) {
            throw new ServiceException("[D8_COMMUNITY_SUBJECT_INVALID] 社区对象类型非法");
        }
        if (decision == null || !DECISIONS.contains(decision)) {
            throw new ServiceException("[D8_COMMUNITY_DECISION_INVALID] 审核动作非法");
        }
        String safeReason = trim(reason, 500);
        SysD8CommunityGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        int riskScore = riskScore(safeReason);
        String status = riskScore > 0 ? "REJECTED" : switch (decision) {
            case "PUBLISH" -> "APPROVED";
            case "REJECT" -> "REJECTED";
            default -> "CLOSED";
        };
        SysD8CommunityGovernance row = newRow(tenantId, subjectType, subjectId, "MODERATE", status, requestKey);
        row.setRiskScore(riskScore);
        row.setReason(riskScore > 0 ? "命中敏感内容策略: " + safeReason : safeReason);
        mapper.insert(row);
        support.appendEvent("D8CommunityModerated", "D8CommunityModeration", String.valueOf(row.getId()), tenantId,
                Map.of("subjectType", subjectType, "subjectId", subjectId, "status", status, "riskScore", riskScore));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> appeal(Long subjectId, String reason, String requestKey) {
        String tenantId = support.requirePermission("community:group:query");
        SysD8CommunityGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        if (subjectId == null) {
            throw new ServiceException("[D8_COMMUNITY_SUBJECT_REQUIRED] 申诉对象不能为空");
        }
        SysD8CommunityGovernance rejected = mapper.selectOne(new LambdaQueryWrapper<SysD8CommunityGovernance>()
                .eq(SysD8CommunityGovernance::getTenantId, tenantId)
                .eq(SysD8CommunityGovernance::getSubjectId, subjectId)
                .eq(SysD8CommunityGovernance::getStatus, "REJECTED")
                .orderByDesc(SysD8CommunityGovernance::getCreatedAt)
                .last("LIMIT 1"));
        if (rejected == null) {
            throw new ServiceException("[D8_COMMUNITY_APPEAL_TARGET_MISSING] 仅被驳回内容可申诉");
        }
        SysD8CommunityGovernance row = newRow(tenantId, rejected.getSubjectType(), subjectId, "APPEAL", "APPEALED", requestKey);
        row.setReason(trim(reason, 500));
        mapper.insert(row);
        support.appendEvent("D8CommunityAppealRaised", "D8CommunityModeration", String.valueOf(row.getId()), tenantId,
                Map.of("subjectId", subjectId, "originalId", rejected.getId(), "status", "APPEALED"));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> adjustPoints(Long actorId, int pointsDelta, String reason, String requestKey) {
        String tenantId = support.requirePermission("community:vote:add");
        if (pointsDelta == 0 || Math.abs(pointsDelta) > MAX_POINTS) {
            throw new ServiceException("[D8_COMMUNITY_POINTS_INVALID] 积分变动范围非法");
        }
        if (actorId == null) {
            throw new ServiceException("[D8_COMMUNITY_ACTOR_REQUIRED] 积分账户不能为空");
        }
        SysD8CommunityGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        SysD8CommunityGovernance row = newRow(tenantId, "ACTIVITY", actorId, "POINTS_ADJUST", "CLOSED", requestKey);
        row.setActorId(actorId);
        row.setPointsDelta(pointsDelta);
        row.setReason(trim(reason, 500));
        mapper.insert(row);
        support.appendEvent("D8CommunityPointsAdjusted", "D8CommunityModeration", String.valueOf(row.getId()), tenantId,
                Map.of("actorId", actorId, "pointsDelta", pointsDelta, "reason", row.getReason()));
        return result(row, false);
    }

    @Override
    public List<SysD8CommunityGovernance> query(String subjectType, String status) {
        String tenantId = support.requirePermission("community:group:query");
        return mapper.selectList(new LambdaQueryWrapper<SysD8CommunityGovernance>()
                .eq(SysD8CommunityGovernance::getTenantId, tenantId)
                .eq(subjectType != null && !subjectType.isBlank(), SysD8CommunityGovernance::getSubjectType, subjectType)
                .eq(status != null && !status.isBlank(), SysD8CommunityGovernance::getStatus, status)
                .orderByDesc(SysD8CommunityGovernance::getCreatedAt));
    }

    private SysD8CommunityGovernance byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<SysD8CommunityGovernance>()
                .eq(SysD8CommunityGovernance::getTenantId, tenantId)
                .eq(SysD8CommunityGovernance::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    private SysD8CommunityGovernance newRow(String tenantId, String subjectType, Long subjectId,
                                            String action, String status, String requestKey) {
        SysD8CommunityGovernance row = new SysD8CommunityGovernance();
        row.setTenantId(tenantId);
        row.setSubjectType(subjectType);
        row.setSubjectId(subjectId);
        row.setActorId(support.actorId());
        row.setAction(action);
        row.setStatus(status);
        row.setRiskScore(0);
        row.setPointsDelta(0);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    private int riskScore(String text) {
        for (String word : SENSITIVE) {
            if (text.contains(word)) {
                return 90;
            }
        }
        return 0;
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private Map<String, Object> result(SysD8CommunityGovernance row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("subjectType", row.getSubjectType());
        out.put("status", row.getStatus());
        out.put("riskScore", row.getRiskScore());
        out.put("pointsDelta", row.getPointsDelta());
        out.put("idempotent", idempotent);
        return out;
    }
}
