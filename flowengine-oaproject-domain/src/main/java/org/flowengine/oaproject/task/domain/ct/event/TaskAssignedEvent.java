package org.flowengine.oaproject.task.domain.ct.event;

import org.flowengine.domain.event.DomainEvent;

/**
 * 20261116-chenweihua：任务转派领域事件（ct 重构 T0-03）
 * 操作人一律服务端登录态，禁止客户端传入姓名（旧系统 D7 伪造审计问题根治）。
 */
public class TaskAssignedEvent extends DomainEvent {

    private static final long serialVersionUID = 1L;

    private final Long taskId;
    private final Long previousOwnerId;
    private final Long newOwnerId;
    private final Long operatorId;

    public TaskAssignedEvent(Long taskId, Long previousOwnerId, Long newOwnerId, Long operatorId, Long version) {
        super(null, "CtTask", String.valueOf(taskId), version, "TaskAssigned");
        this.taskId = taskId;
        this.previousOwnerId = previousOwnerId;
        this.newOwnerId = newOwnerId;
        this.operatorId = operatorId;
    }

    public Long getTaskId() { return taskId; }
    public Long getPreviousOwnerId() { return previousOwnerId; }
    public Long getNewOwnerId() { return newOwnerId; }
    public Long getOperatorId() { return operatorId; }

    @Override
    public String getEventDescription() {
        return "任务 " + taskId + " 转派 " + previousOwnerId + " -> " + newOwnerId;
    }
}