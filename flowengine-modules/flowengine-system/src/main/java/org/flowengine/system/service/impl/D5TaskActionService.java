package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.CollabTask;
import org.flowengine.system.domain.CollabTaskAcceptance;
import org.flowengine.system.mapper.CollabTaskAcceptanceMapper;
import org.flowengine.system.mapper.CollabTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 协同任务域 D5 Action 语义：
 * 任务拆分只生成待人工确认的子任务草稿，验收写入真实验收单并迁移任务状态。
 */
@Service
@RequiredArgsConstructor
public class D5TaskActionService {

    private static final String ACTION_ACCEPT = "d50201.task.accept";
    private static final Map<String, Integer> STATUS_TEXT = Map.of(
            "草稿", 1, "待开始", 2, "进行中", 3, "待提交", 4, "待验收", 5,
            "已完成", 6, "已暂停", 7, "已取消", 8, "已结束", 9);
    private static final List<String> DEFAULT_SUBTASKS = List.of("方案与接口确认", "开发实现", "联调与自检");
    private static final Set<Integer> BREAKDOWN_ALLOWED = Set.of(2, 3);

    private final D5ActionSupport support;
    private final CollabTaskMapper taskMapper;
    private final CollabTaskAcceptanceMapper acceptanceMapper;

    public Map<String, Object> queryTasks(String keyword, String status, Long projectId,
                                          Integer pageNum, Integer pageSize) {
        String tenantId = support.requirePermission("task:report:list");
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        Integer statusCode = parseStatus(status);
        List<CollabTask> rows = taskMapper.selectList(new LambdaQueryWrapper<CollabTask>()
                .eq(CollabTask::getTenantId, tenantId)
                .eq(CollabTask::getDelFlag, 0)
                .eq(projectId != null, CollabTask::getProjectId, projectId)
                .eq(statusCode != null, CollabTask::getStatus, statusCode)
                .and(keyword != null && !keyword.isBlank(), w -> w.like(CollabTask::getTitle, keyword)
                        .or().like(CollabTask::getTaskNo, keyword))
                .orderByDesc(CollabTask::getCreateTime));
        int from = Math.min((page - 1) * size, rows.size());
        int to = Math.min(from + size, rows.size());
        List<CollabTask> slice = rows.subList(from, to);
        Map<String, Object> out = D5ActionSupport.result(withAcceptance(tenantId, slice));
        out.put("count", rows.size());
        out.put("pageNum", page);
        out.put("pageSize", size);
        out.put("statusCounts", statusCounts(rows));
        return out;
    }

    private List<Map<String, Object>> withAcceptance(String tenantId, List<CollabTask> slice) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (CollabTask task : slice) {
            List<CollabTaskAcceptance> records = acceptanceMapper.selectList(
                    new LambdaQueryWrapper<CollabTaskAcceptance>()
                            .eq(CollabTaskAcceptance::getTenantId, tenantId)
                            .eq(CollabTaskAcceptance::getTaskId, task.getId()));
            Map<String, Object> row = D5ActionSupport.map();
            row.put("task", task);
            row.put("acceptances", records);
            out.add(row);
        }
        return out;
    }

    private Map<Integer, Integer> statusCounts(List<CollabTask> rows) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (CollabTask row : rows) {
            counts.merge(row.getStatus(), 1, Integer::sum);
        }
        return counts;
    }

    public Map<String, Object> draftTaskBreakdown(Long parentTaskId, String title, String description,
                                                  String requestKey) {
        String tenantId = support.requirePermission("task:task:add");
        Long id = support.requireId(parentTaskId, "parentTaskId", "D5_TASK_PARENT_REQUIRED");
        String goal = support.requireText(title, "title", "D5_TASK_TITLE_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        CollabTask parent = requireTask(tenantId, id);
        if (!BREAKDOWN_ALLOWED.contains(parent.getStatus())) {
            throw new ServiceException("[D5_TASK_BREAKDOWN_STATE_INVALID] 仅待开始或进行中任务可拆分");
        }
        boolean replay = support.alreadyExecuted("d50201.task.ai.breakdown", tenantId, key);
        List<Map<String, Object>> drafts = breakdownDrafts(parent, goal, description);
        Map<String, Object> out = D5ActionSupport.result(drafts);
        out.put("id", "D5-BREAKDOWN-" + draftKey(tenantId, key));
        out.put("status", "DRAFT");
        out.put("requestKey", key);
        out.put("parentTaskId", id);
        out.put("parentTitle", parent.getTitle());
        out.put("idempotent", replay);
        return out;
    }

    private List<Map<String, Object>> breakdownDrafts(CollabTask parent, String goal, String description) {
        List<String> criteria = extractCriteria(parent.getAcceptanceCriteria());
        List<Map<String, Object>> drafts = new ArrayList<>();
        for (int i = 0; i < criteria.size(); i++) {
            Map<String, Object> draft = D5ActionSupport.map();
            draft.put("title", goal + " · " + criteria.get(i));
            draft.put("description", description);
            draft.put("parentId", parent.getId());
            draft.put("rootId", parent.getRootId() == null ? parent.getId() : parent.getRootId());
            draft.put("level", (parent.getLevel() == null ? 1 : parent.getLevel()) + 1);
            draft.put("projectId", parent.getProjectId());
            draft.put("ownerId", parent.getOwnerId());
            draft.put("status", 1);
            draft.put("tenantId", parent.getTenantId());
            drafts.add(draft);
        }
        return drafts;
    }

    private List<String> extractCriteria(String acceptanceCriteria) {
        if (acceptanceCriteria == null || acceptanceCriteria.isBlank()) {
            return DEFAULT_SUBTASKS;
        }
        List<String> items = new ArrayList<>();
        for (String part : acceptanceCriteria.split("[\\r\\n;；]+")) {
            if (!part.isBlank()) {
                items.add(part.trim());
            }
        }
        return items.isEmpty() ? DEFAULT_SUBTASKS : items;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> acceptTask(Long taskId, String decision, String comment, String requestKey) {
        String tenantId = support.requirePermission("task:acceptance:add");
        Long id = support.requireId(taskId, "taskId", "D5_TASK_ID_REQUIRED");
        String result = support.requireText(decision, "decision", "D5_TASK_DECISION_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        boolean pass = switch (result.toUpperCase()) {
            case "PASS", "APPROVE", "通过" -> true;
            case "REJECT", "驳回" -> false;
            default -> throw new ServiceException("[D5_TASK_DECISION_INVALID] 验收结论非法: " + result);
        };
        if (!pass && (comment == null || comment.isBlank())) {
            throw new ServiceException("[D5_TASK_REJECT_REASON_REQUIRED] 驳回必须填写原因");
        }
        CollabTask task = requireTask(tenantId, id);
        if (support.alreadyExecuted(ACTION_ACCEPT, tenantId, key)) {
            return acceptResult(null, task, pass ? "PASS" : "REJECT", comment, key, true);
        }
        if (task.getStatus() == null || task.getStatus() != 5) {
            throw new ServiceException("[D5_TASK_ACCEPT_STATE_INVALID] 仅待验收任务可执行验收");
        }
        CollabTaskAcceptance acceptance = new CollabTaskAcceptance();
        acceptance.setTenantId(tenantId);
        acceptance.setTaskId(id);
        acceptance.setMode("single");
        acceptance.setAcceptanceItems("[]");
        acceptance.setResult(pass ? 1 : 2);
        acceptance.setComment(comment);
        acceptance.setApproverId(support.actorId());
        acceptance.setPassCount(pass ? 1 : 0);
        acceptance.setRequiredCount(1);
        acceptance.setApproveTime(LocalDateTime.now());
        acceptance.setCreateBy(support.actorId());
        acceptance.setCreateTime(LocalDateTime.now());
        acceptance.setUpdateTime(LocalDateTime.now());
        acceptanceMapper.insert(acceptance);
        task.setStatus(pass ? 6 : 3);
        task.setUpdateBy(support.actorId());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
        support.appendEvent("D5TaskAccepted",
                "D5CollabTaskAcceptance", String.valueOf(acceptance.getId()), tenantId, key,
                Map.of("taskId", id, "decision", pass ? "PASS" : "REJECT",
                        "comment", comment == null ? "" : comment));
        return acceptResult(acceptance, task, pass ? "PASS" : "REJECT", comment, key, false);
    }

    private Map<String, Object> acceptResult(CollabTaskAcceptance acceptance, CollabTask task,
                                             String decision, String comment, String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", acceptance == null ? null : acceptance.getId());
        out.put("taskId", task.getId());
        out.put("decision", decision);
        out.put("status", task.getStatus());
        out.put("comment", comment);
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    private CollabTask requireTask(String tenantId, Long id) {
        CollabTask row = taskMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || row.getDelFlag() != null && row.getDelFlag() != 0) {
            throw new ServiceException("[D5_TASK_NOT_FOUND] 任务不存在或跨租户: " + id);
        }
        return row;
    }

    private static Integer parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        if (STATUS_TEXT.containsKey(status)) {
            return STATUS_TEXT.get(status);
        }
        try {
            return Integer.valueOf(status.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("[D5_TASK_STATUS_INVALID] 任务状态非法: " + status);
        }
    }

    private static String draftKey(String tenantId, String requestKey) {
        return UUID.nameUUIDFromBytes((tenantId + ":" + requestKey).getBytes(StandardCharsets.UTF_8))
                .toString().substring(0, 12).toUpperCase();
    }
}
