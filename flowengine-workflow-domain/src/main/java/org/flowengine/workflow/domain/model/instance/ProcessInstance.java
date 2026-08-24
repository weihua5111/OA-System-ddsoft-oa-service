package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import org.flowengine.workflow.domain.model.task.TaskAction;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.HashMap;

/**
 * 流程实例领域模型
 */
@Data
@Builder
public class ProcessInstance {

    private String id;
    private String processDefinitionId;
    private String processDefinitionKey;
    private String businessKey;
    private String name;
    private String description;
    private String status;
    private String startUserId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String endActivityId;
    private String cancelReason;
    private String cancelUserId;
    private Map<String, Object> variables;
    private String tenantId;

    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_TERMINATED = "TERMINATED";

    public boolean isRunning() {
        return STATUS_RUNNING.equals(status);
    }

    public boolean isCompleted() {
        return STATUS_COMPLETED.equals(status) || STATUS_CANCELLED.equals(status);
    }

    public void cancel(String reason, String userId) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例已完成，无法取消");
        }
        this.status = STATUS_CANCELLED;
        this.endTime = LocalDateTime.now();
        this.cancelReason = reason;
        this.cancelUserId = userId;
    }

    public void executeTask(String taskId, TaskAction action) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行，无法执行任务");
        }
        if (variables == null) {
            variables = new HashMap<>();
        }
        variables.putAll(action.getVariables());
    }

    public void validateTaskAction(String taskId, TaskAction action) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行");
        }
    }

    public void delegate(String targetUserId, String userId) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行");
        }
    }

    public void transfer(String targetUserId, String userId) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行");
        }
    }

    public void suspend() {
        this.status = STATUS_SUSPENDED;
    }

    public void activate() {
        this.status = STATUS_RUNNING;
    }
}
