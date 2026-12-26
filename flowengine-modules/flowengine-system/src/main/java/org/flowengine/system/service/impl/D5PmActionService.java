package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.PmActivity;
import org.flowengine.system.domain.PmProject;
import org.flowengine.system.domain.PmRisk;
import org.flowengine.system.mapper.PmActivityMapper;
import org.flowengine.system.mapper.PmProjectMapper;
import org.flowengine.system.mapper.PmRiskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * PM 项目与风险域 D5 Action 语义：
 * 项目状态迁移与风险应对写真实业务表并留审计与 Outbox，计划草稿只产出结构化预览。
 */
@Service
@RequiredArgsConstructor
public class D5PmActionService {

    private static final String ACTION_PROJECT_TRANSIT = "d50101.project.status.transit";
    private static final String ACTION_RISK_MITIGATE = "d50102.risk.mitigate";
    private static final Set<String> PROJECT_STATUSES = Set.of(
            "draft", "pending_review", "reviewing", "approved", "rejected", "active",
            "paused", "completed", "cancelled", "archived");
    private static final Set<String> RISK_STATUSES = Set.of("open", "occurred", "closed");
    private static final Set<String> RISK_STRATEGIES = Set.of("avoid", "mitigate", "transfer", "accept");
    private static final Map<String, Set<String>> PROJECT_TRANSITIONS = Map.of(
            "draft", Set.of("pending_review", "cancelled"),
            "pending_review", Set.of("reviewing", "rejected", "draft"),
            "reviewing", Set.of("approved", "rejected", "pending_review"),
            "approved", Set.of("active", "cancelled"),
            "rejected", Set.of("draft", "cancelled"),
            "active", Set.of("paused", "completed", "cancelled", "archived"),
            "paused", Set.of("active", "cancelled"),
            "completed", Set.of("archived"),
            "cancelled", Set.of(),
            "archived", Set.of());

    private final D5ActionSupport support;
    private final PmProjectMapper projectMapper;
    private final PmRiskMapper riskMapper;
    private final PmActivityMapper activityMapper;

    public Map<String, Object> queryProjects(String keyword, String status, Integer pageNum, Integer pageSize) {
        String tenantId = support.requirePermission("pm:project:query");
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        List<PmProject> rows = projectMapper.selectList(new LambdaQueryWrapper<PmProject>()
                .eq(PmProject::getTenantId, tenantId)
                .eq(PmProject::getDelFlag, "0")
                .eq(status != null && !status.isBlank(), PmProject::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w.like(PmProject::getName, keyword)
                        .or().like(PmProject::getProjectCode, keyword))
                .orderByDesc(PmProject::getCreateTime));
        int from = Math.min((page - 1) * size, rows.size());
        int to = Math.min(from + size, rows.size());
        Map<String, Object> out = D5ActionSupport.result(rows.subList(from, to));
        out.put("count", rows.size());
        out.put("pageNum", page);
        out.put("pageSize", size);
        out.put("stats", projectStats(rows));
        return out;
    }

    private Map<String, Object> projectStats(List<PmProject> rows) {
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        BigDecimal budget = BigDecimal.ZERO;
        long progress = 0;
        for (PmProject row : rows) {
            byStatus.merge(row.getStatus(), 1, Integer::sum);
            if (row.getBudgetTotal() != null) {
                budget = budget.add(row.getBudgetTotal());
            }
            progress += row.getProgress() == null ? 0 : row.getProgress();
        }
        Map<String, Object> stats = D5ActionSupport.map();
        stats.put("total", rows.size());
        stats.put("byStatus", byStatus);
        stats.put("budgetTotal", budget);
        stats.put("avgProgress", rows.isEmpty() ? BigDecimal.ZERO
                : BigDecimal.valueOf(progress).divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP));
        return stats;
    }

    public Map<String, Object> draftProjectPlan(String projectName, String description,
                                                Long ownerId, String requestKey) {
        String tenantId = support.requirePermission("pm:project:add");
        String key = support.requireRequestKey(requestKey);
        String name = support.requireText(projectName, "projectName", "D5_PROJECT_NAME_REQUIRED");
        List<PmProject> existing = projectMapper.selectList(new LambdaQueryWrapper<PmProject>()
                .eq(PmProject::getTenantId, tenantId).eq(PmProject::getDelFlag, "0"));
        Map<String, Object> baseline = projectStats(existing);
        Map<String, Object> out = support.alreadyExecuted("d50101.project.plan.draft", tenantId, key)
                ? planPreview(tenantId, key, name, description, ownerId, baseline, true)
                : planPreview(tenantId, key, name, description, ownerId, baseline, false);
        return out;
    }

    private Map<String, Object> planPreview(String tenantId, String key, String name, String description,
                                            Long ownerId, Map<String, Object> baseline, boolean idempotent) {
        String[] phases = {"立项评审", "方案设计", "实施交付", "验收结项"};
        List<Map<String, Object>> stages = new ArrayList<>();
        for (int i = 0; i < phases.length; i++) {
            Map<String, Object> stage = D5ActionSupport.map();
            stage.put("seq", i + 1);
            stage.put("name", phases[i]);
            stage.put("ownerId", ownerId);
            stage.put("suggestedProgress", (i + 1) * 25);
            stages.add(stage);
        }
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", "D5-PLAN-" + draftKey(tenantId, key));
        out.put("status", "DRAFT");
        out.put("requestKey", key);
        out.put("projectName", name);
        out.put("description", description);
        out.put("ownerId", ownerId);
        out.put("stages", stages);
        out.put("baseline", baseline);
        out.put("idempotent", idempotent);
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transitProjectStatus(Long projectId, String toStatus, String note, String requestKey) {
        String tenantId = support.requirePermission("pm:project:edit");
        Long id = support.requireId(projectId, "projectId", "D5_PROJECT_ID_REQUIRED");
        String next = support.requireText(toStatus, "toStatus", "D5_PROJECT_STATUS_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        if (!PROJECT_STATUSES.contains(next)) {
            throw new ServiceException("[D5_PROJECT_STATUS_INVALID] 目标状态非法: " + next);
        }
        PmProject row = requireProject(tenantId, id);
        if (support.alreadyExecuted(ACTION_PROJECT_TRANSIT, tenantId, key)) {
            return transitionResult(row, row.getStatus(), note, key, true);
        }
        Set<String> allowed = PROJECT_TRANSITIONS.getOrDefault(row.getStatus(), Set.of());
        if (!allowed.contains(next)) {
            throw new ServiceException("[D5_PROJECT_TRANSITION_INVALID] 状态不允许迁移: "
                    + row.getStatus() + " -> " + next);
        }
        String from = row.getStatus();
        row.setStatus(next);
        row.setReviewNote(note);
        row.setUpdateBy(String.valueOf(support.actorId()));
        row.setUpdateTime(LocalDateTime.now());
        projectMapper.updateById(row);
        recordActivity(tenantId, id, "pm_project", id, ACTION_PROJECT_TRANSIT,
                "{\"status\":\"" + from + "\"->\"" + next + "\",\"note\":\"" + safe(note) + "\"}");
        support.appendEvent("D5ProjectStatusTransited", "D5PmProject", String.valueOf(id), tenantId, key,
                Map.of("fromStatus", from, "toStatus", next, "note", safe(note)));
        return transitionResult(row, from, note, key, false);
    }

    private Map<String, Object> transitionResult(PmProject row, String from, String note,
                                                 String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", row.getId());
        out.put("fromStatus", from);
        out.put("status", row.getStatus());
        out.put("note", note);
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    private PmProject requireProject(String tenantId, Long id) {
        PmProject row = projectMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_PROJECT_NOT_FOUND] 项目不存在或跨租户: " + id);
        }
        return row;
    }

    private void recordActivity(String tenantId, Long projectId, String targetType, Long targetId,
                                String action, String fieldDiffs) {
        PmActivity activity = new PmActivity();
        activity.setTenantId(tenantId);
        activity.setProjectId(projectId);
        activity.setTargetType(targetType);
        activity.setTargetId(targetId);
        activity.setAction(action);
        activity.setFieldDiffs(fieldDiffs);
        activity.setOperatorId(support.actorId());
        activity.setCreateBy(String.valueOf(support.actorId()));
        activity.setCreateTime(LocalDateTime.now());
        activityMapper.insert(activity);
    }

    private static String draftKey(String tenantId, String requestKey) {
        return UUID.nameUUIDFromBytes((tenantId + ":" + requestKey).getBytes(StandardCharsets.UTF_8))
                .toString().substring(0, 12).toUpperCase();
    }

    private static String safe(String text) {
        return text == null ? "" : text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
