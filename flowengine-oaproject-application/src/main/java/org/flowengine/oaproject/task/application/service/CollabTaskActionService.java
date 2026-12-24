package org.flowengine.oaproject.task.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskUpdateDTO;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 协作任务 Action Mesh 入口：传统页面与 AI/Agent 两条路径统一调用，
 * 共享任务应用服务、通知/待办/日志与标准事件 Outbox。
 */
@Service
public class CollabTaskActionService {

    private static final ObjectMapper OUTBOX_MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());

    private final OaTaskService taskService;
    private final ObjectProvider<AiEventOutbox> outboxProvider;

    public CollabTaskActionService(OaTaskService taskService, ObjectProvider<AiEventOutbox> outboxProvider) {
        this.taskService = taskService;
        this.outboxProvider = outboxProvider;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Long userId, String userName, String title, String description,
                                      Integer priority, Long ownerId, LocalDateTime dueDate, Long projectId) {
        return create(currentTenant(), userId, userName, title, description, priority, ownerId, dueDate, projectId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(String tenantId, Long userId, String userName, String title,
                                      String description, Integer priority, Long ownerId,
                                      LocalDateTime dueDate, Long projectId) {
        OaTaskCreateDTO dto = new OaTaskCreateDTO(
                title, description, "normal", null, priority, null, projectId, null, null,
                null, null, dueDate, null, null, null, null, null, null, null,
                null, ownerId, null, null, null, null, null, null, null);
        return create(tenantId, userId, userName, dto);
    }

    /** 传统页面完整 DTO 入口：保留全部字段，不做字段裁剪。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Long userId, String userName, OaTaskCreateDTO dto) {
        return create(currentTenant(), userId, userName, dto);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(String tenantId, Long userId, String userName, OaTaskCreateDTO dto) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "CollabTaskAction.create");
        Long taskId = taskService.createTask(dto, userId, userName);
        Long ownerId = dto.ownerId() == null ? userId : dto.ownerId();
        appendOutbox("CollabTaskCreated", taskId, tenant, Map.of("ownerId", ownerId));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("taskId", taskId);
        out.put("status", "PENDING");
        return out;
    }

    /** 传统页面完整 DTO 入口：保留全部字段，不做字段裁剪；负责人发生变化时统一走分派事件。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(Long userId, String userName, OaTaskUpdateDTO dto) {
        return update(currentTenant(), userId, userName, dto);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(String tenantId, Long userId, String userName, OaTaskUpdateDTO dto) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "CollabTaskAction.update");
        Long beforeOwnerId = taskService.getTaskOwnerId(dto.id());
        taskService.updateTask(dto, userId, userName);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("taskId", dto.id());
        if (dto.ownerId() != null && !java.util.Objects.equals(dto.ownerId(), beforeOwnerId)) {
            appendOutbox("CollabTaskAssigned", dto.id(), tenant, Map.of("executorId", dto.ownerId()));
            out.put("executorId", dto.ownerId());
        }
        return out;
    }

    /**
     * 更新任务状态（AI/Agent 路径与页面共用）。
     *
     * <p>status 必须是领域 9 态编码（见 OaTaskStatus）；流转合法性、负责人跳态放宽、
     * 前置任务校验、完成态副作用（完成时间/进度）与重开清理全部由领域服务负责。
     * 暂不追加 Outbox 事件：契约包（spec/events）尚未声明状态变更事件，避免产生无契约事件。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStatus(String tenantId, Long userId, String userName,
                                            Long taskId, Integer status, String reason) {
        if (taskId == null || status == null) {
            throw new IllegalArgumentException("taskId 与 status 不能为空");
        }
        TenantIsolationGuard.requireTenantForRequest(tenantId, "CollabTaskAction.updateStatus");
        taskService.updateTaskStatus(taskId, status, reason, userId, userName);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("taskId", taskId);
        out.put("status", status);
        out.put("statusName", OaTaskStatus.nameOf(status));
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> assign(Long userId, String userName, Long taskId, Long executorId, String executorName) {
        return assign(currentTenant(), userId, userName, taskId, executorId, executorName);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> assign(String tenantId, Long userId, String userName, Long taskId,
                                      Long executorId, String executorName) {
        if (taskId == null || executorId == null) {
            throw new IllegalArgumentException("taskId 与 executorId 不能为空");
        }
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "CollabTaskAction.assign");
        taskService.assignExecutor(taskId, executorId, executorName, userId, userName);
        appendOutbox("CollabTaskAssigned", taskId, tenant, Map.of("executorId", executorId));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("taskId", taskId);
        out.put("executorId", executorId);
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> complete(Long userId, String userName, Long taskId) {
        return complete(currentTenant(), userId, userName, taskId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> complete(String tenantId, Long userId, String userName, Long taskId) {
        if (taskId == null) {
            throw new IllegalArgumentException("taskId 不能为空");
        }
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "CollabTaskAction.complete");
        taskService.finishTask(taskId, userId, userName);
        appendOutbox("CollabTaskCompleted", taskId, tenant, Map.of("completedBy", userId));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("taskId", taskId);
        out.put("status", "COMPLETED");
        return out;
    }

    private void appendOutbox(String eventType, Long taskId, String tenantId, Map<String, Object> extra) {
        AiEventOutbox outbox = outboxProvider.getIfAvailable();
        if (outbox == null) {
            return;
        }
        String eventId = UUID.randomUUID().toString();
        String tenant = normalizeTenant(tenantId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("event", eventType);
        payload.put("occurredAt", Instant.now().toString());
        payload.put("tenantId", tenant);
        payload.put("taskId", taskId);
        payload.put("correlationId", UUID.randomUUID().toString());
        if (extra != null) {
            payload.putAll(extra);
        }
        String json;
        try {
            json = OUTBOX_MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Outbox 事件序列化失败: " + eventType, e);
        }
        outbox.append(new OutboxMessage(eventId, eventType, "CollabTask", String.valueOf(taskId),
                tenant, String.valueOf(taskId), json));
    }

    private static String currentTenant() {
        return TenantIsolationGuard.requireTenantId();
    }

    private static String normalizeTenant(String tenantId) {
        return TenantIsolationGuard.requireNonBlankTenant(tenantId, "CollabTaskAction.outbox");
    }
}
