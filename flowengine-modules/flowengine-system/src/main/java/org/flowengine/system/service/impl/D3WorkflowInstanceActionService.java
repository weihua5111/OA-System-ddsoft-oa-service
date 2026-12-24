package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.mapper.SysD3WorkflowInstanceMapper;
import org.flowengine.system.service.D3WorkflowInstanceActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** D3-01-02 Workflow 实例状态机：条件更新守住状态迁移，禁止越权审批/转办/撤回，全程 Outbox 留痕。 */
@Service
@RequiredArgsConstructor
public class D3WorkflowInstanceActionService implements D3WorkflowInstanceActionPort {

    private static final String PERM_QUERY = "workflow:task:query";
    private static final String PERM_WRITE = "workflow:step:edit";
    private static final String PERM_REJECT = "workflow:task:reject";
    private static final String PERM_FORWARD = "workflow:task:forward";
    private static final String RUNNING = "RUNNING";

    private final SysD3WorkflowInstanceMapper mapper;
    private final D3ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> start(Map<String, Object> spec, String requestKey) {
        String tenantId = support.requirePermission(PERM_WRITE);
        SysD3WorkflowInstance dup = byRequestKey(tenantId, requestKey);
        if (dup != null) {
            return result(dup, true);
        }
        String instanceKey = str(spec, "instanceKey");
        String modelKey = str(spec, "modelKey");
        Long assignee = longVal(spec, "assignee");
        requireText(instanceKey, "D3_INSTANCE_KEY_REQUIRED", "实例业务标识不能为空");
        requireText(modelKey, "D3_MODEL_KEY_REQUIRED", "流程模型标识不能为空");
        if (assignee == null) {
            throw new ServiceException("[D3_ASSIGNEE_REQUIRED] 首审批人不能为空");
        }
        SysD3WorkflowInstance row = newRow(tenantId, instanceKey, modelKey, str(spec, "title"), assignee,
                str(spec, "nodesJson"), str(spec, "flowSvgXml"), str(spec, "printJson"), requestKey);
        mapper.insert(row);
        support.appendEvent("D3WorkflowInstanceStarted", "D3WorkflowInstance", String.valueOf(row.getId()), tenantId,
                Map.of("instanceKey", instanceKey, "modelKey", modelKey, "assignee", assignee));
        return result(row, false);
    }

    @Override
    public List<SysD3WorkflowInstance> query(String status, String modelKey) {
        String tenantId = support.requirePermission(PERM_QUERY);
        return mapper.selectList(new LambdaQueryWrapper<SysD3WorkflowInstance>()
                .eq(SysD3WorkflowInstance::getTenantId, tenantId)
                .eq(status != null && !status.isBlank(), SysD3WorkflowInstance::getStatus, status)
                .eq(modelKey != null && !modelKey.isBlank(), SysD3WorkflowInstance::getModelKey, modelKey)
                .orderByDesc(SysD3WorkflowInstance::getUpdatedAt));
    }

    @Override
    public List<SysD3WorkflowInstance> todo() {
        String tenantId = support.requirePermission(PERM_QUERY);
        return mapper.selectList(new LambdaQueryWrapper<SysD3WorkflowInstance>()
                .eq(SysD3WorkflowInstance::getTenantId, tenantId)
                .eq(SysD3WorkflowInstance::getStatus, RUNNING)
                .eq(SysD3WorkflowInstance::getCurrentAssignee, support.actorId())
                .orderByDesc(SysD3WorkflowInstance::getUpdatedAt));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> approve(Long id, String comment) {
        String tenantId = support.requirePermission(PERM_WRITE);
        return decide(id, comment, "APPROVED", "D3WorkflowInstanceApproved", tenantId, support.actorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reject(Long id, String comment) {
        String tenantId = support.requirePermission(PERM_REJECT);
        return decide(id, comment, "REJECTED", "D3WorkflowInstanceRejected", tenantId, support.actorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transfer(Long id, Long toUserId) {
        String tenantId = support.requirePermission(PERM_FORWARD);
        if (toUserId == null) {
            throw new ServiceException("[D3_TRANSFER_TARGET_REQUIRED] 转办目标不能为空");
        }
        Long actor = support.actorId();
        if (actor.equals(toUserId)) {
            throw new ServiceException("[D3_TRANSFER_SELF_FORBIDDEN] 不能转办给自己");
        }
        SysD3WorkflowInstance row = requireRow(tenantId, id);
        int updated = mapper.update(null, runningByAssignee(id, tenantId, actor)
                .set(SysD3WorkflowInstance::getCurrentAssignee, toUserId)
                .set(SysD3WorkflowInstance::getUpdatedAt, LocalDateTime.now()));
        requireUpdated(updated);
        support.appendEvent("D3WorkflowInstanceTransferred", "D3WorkflowInstance", String.valueOf(id), tenantId,
                Map.of("instanceKey", row.getInstanceKey(), "fromAssignee", actor, "toAssignee", toUserId));
        return result(fetch(id), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> withdraw(Long id) {
        String tenantId = support.requirePermission(PERM_WRITE);
        Long actor = support.actorId();
        SysD3WorkflowInstance row = requireRow(tenantId, id);
        int updated = mapper.update(null, new LambdaUpdateWrapper<SysD3WorkflowInstance>()
                .eq(SysD3WorkflowInstance::getId, id)
                .eq(SysD3WorkflowInstance::getTenantId, tenantId)
                .eq(SysD3WorkflowInstance::getStatus, RUNNING)
                .eq(SysD3WorkflowInstance::getStarterId, actor)
                .set(SysD3WorkflowInstance::getStatus, "WITHDRAWN")
                .set(SysD3WorkflowInstance::getCurrentAssignee, (Long) null)
                .set(SysD3WorkflowInstance::getUpdatedAt, LocalDateTime.now()));
        requireUpdated(updated);
        support.appendEvent("D3WorkflowInstanceWithdrawn", "D3WorkflowInstance", String.valueOf(id), tenantId,
                Map.of("instanceKey", row.getInstanceKey(), "starterId", actor));
        return result(fetch(id), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> urge(Long id) {
        String tenantId = support.requirePermission(PERM_WRITE);
        SysD3WorkflowInstance row = requireRow(tenantId, id);
        if (!RUNNING.equals(row.getStatus())) {
            throw new ServiceException("[D3_WORKFLOW_STATE_CONFLICT] 仅运行中的实例可催办");
        }
        support.appendEvent("D3WorkflowInstanceUrged", "D3WorkflowInstance", String.valueOf(id), tenantId,
                Map.of("instanceKey", row.getInstanceKey(), "currentAssignee", row.getCurrentAssignee()));
        return result(row, false);
    }

    @Override
    public Map<String, Object> flowChart(Long id) {
        String tenantId = support.requirePermission(PERM_QUERY);
        SysD3WorkflowInstance row = requireRow(tenantId, id);
        Map<String, Object> out = result(row, false);
        out.put("flowSvgXml", row.getFlowSvgXml() == null ? "" : row.getFlowSvgXml());
        out.put("nodesJson", row.getNodesJson() == null ? "[]" : row.getNodesJson());
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> print(Long id) {
        String tenantId = support.requirePermission(PERM_QUERY);
        SysD3WorkflowInstance row = requireRow(tenantId, id);
        support.appendEvent("D3WorkflowInstancePrinted", "D3WorkflowInstance", String.valueOf(id), tenantId,
                Map.of("instanceKey", row.getInstanceKey(), "status", row.getStatus(), "actorId", support.actorId()));
        Map<String, Object> out = result(row, false);
        out.put("title", row.getTitle());
        out.put("printJson", row.getPrintJson() == null ? "" : row.getPrintJson());
        out.put("flowSvgXml", row.getFlowSvgXml() == null ? "" : row.getFlowSvgXml());
        out.put("lastComment", row.getLastComment() == null ? "" : row.getLastComment());
        return out;
    }

    private Map<String, Object> decide(Long id, String comment, String nextStatus, String event,
                                       String tenantId, Long actor) {
        SysD3WorkflowInstance row = requireRow(tenantId, id);
        int updated = mapper.update(null, runningByAssignee(id, tenantId, actor)
                .set(SysD3WorkflowInstance::getStatus, nextStatus)
                .set(SysD3WorkflowInstance::getCurrentAssignee, (Long) null)
                .set(SysD3WorkflowInstance::getLastComment, clean(comment, 500))
                .set(SysD3WorkflowInstance::getUpdatedAt, LocalDateTime.now()));
        requireUpdated(updated);
        support.appendEvent(event, "D3WorkflowInstance", String.valueOf(id), tenantId,
                Map.of("instanceKey", row.getInstanceKey(), "status", nextStatus,
                        "actorId", actor, "comment", clean(comment, 500)));
        return result(fetch(id), false);
    }

    private LambdaUpdateWrapper<SysD3WorkflowInstance> runningByAssignee(Long id, String tenantId, Long actor) {
        return new LambdaUpdateWrapper<SysD3WorkflowInstance>()
                .eq(SysD3WorkflowInstance::getId, id)
                .eq(SysD3WorkflowInstance::getTenantId, tenantId)
                .eq(SysD3WorkflowInstance::getStatus, RUNNING)
                .eq(SysD3WorkflowInstance::getCurrentAssignee, actor);
    }

    private void requireUpdated(int updated) {
        if (updated == 0) {
            throw new ServiceException("[D3_WORKFLOW_STATE_CONFLICT] 实例非运行中或当前用户非指定审批人");
        }
    }

    private SysD3WorkflowInstance requireRow(String tenantId, Long id) {
        if (id == null) {
            throw new ServiceException("[D3_INSTANCE_ID_REQUIRED] 实例 ID 不能为空");
        }
        SysD3WorkflowInstance row = mapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D3_INSTANCE_NOT_FOUND] 流程实例不存在或跨租户");
        }
        return row;
    }

    private SysD3WorkflowInstance fetch(Long id) {
        SysD3WorkflowInstance row = mapper.selectById(id);
        return row == null ? new SysD3WorkflowInstance() : row;
    }

    private SysD3WorkflowInstance byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<SysD3WorkflowInstance>()
                .eq(SysD3WorkflowInstance::getTenantId, tenantId)
                .eq(SysD3WorkflowInstance::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    private SysD3WorkflowInstance newRow(String tenantId, String instanceKey, String modelKey, String title,
                                         Long assignee, String nodesJson, String flowSvgXml,
                                         String printJson, String requestKey) {
        SysD3WorkflowInstance row = new SysD3WorkflowInstance();
        row.setTenantId(tenantId);
        row.setInstanceKey(instanceKey);
        row.setModelKey(modelKey);
        row.setTitle(clean(title, 256));
        row.setStatus(RUNNING);
        row.setStarterId(support.actorId());
        row.setCurrentAssignee(assignee);
        row.setNodesJson(nodesJson == null || nodesJson.isBlank() ? "[]" : nodesJson);
        row.setFlowSvgXml(flowSvgXml);
        row.setPrintJson(printJson);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    private void requireText(String value, String code, String message) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[" + code + "] " + message);
        }
    }

    private String str(Map<String, Object> spec, String key) {
        Object value = spec == null ? null : spec.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private Long longVal(Map<String, Object> spec, String key) {
        Object value = spec == null ? null : spec.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        return Long.valueOf(String.valueOf(value));
    }

    private String clean(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private Map<String, Object> result(SysD3WorkflowInstance row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("id", row.getId());
        out.put("instanceKey", row.getInstanceKey());
        out.put("status", row.getStatus());
        out.put("currentAssignee", row.getCurrentAssignee());
        out.put("idempotent", idempotent);
        return out;
    }
}
