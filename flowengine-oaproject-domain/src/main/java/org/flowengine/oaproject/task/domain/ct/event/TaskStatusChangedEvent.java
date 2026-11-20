package org.flowengine.oaproject.task.domain.ct.event;

import org.flowengine.domain.event.DomainEvent;

/**
 * 20261116-chenweihua：任务状态变更领域事件（ct 重构 T0-03）
 * 副作用（活动日志/通知/自动化/度量）由应用层监听处理，状态机是唯一触发源。
 */
public class TaskStatusChangedEvent extends DomainEvent {

    private static final long serialVersionUID = 1L;

    private final Long taskId;
    private final String fromCode;
    private final String toCode;
    private final Long operatorId;

    public TaskStatusChangedEvent(Long taskId, String fromCode, String toCode, Long operatorId, Long version) {
        super(null, "CtTask", String.valueOf(taskId), version, "TaskStatusChanged");
        this.taskId = taskId;
        this.fromCode = fromCode;
        this.toCode = toCode;
        this.operatorId = operatorId;
    }

    public Long getTaskId() { return taskId; }
    public String getFromCode() { return fromCode; }
    public String getToCode() { return toCode; }
    public Long getOperatorId() { return operatorId; }

    @Override
    public String getEventDescription() {
        return "任务 " + taskId + " 状态 " + fromCode + " -> " + toCode;
    }
}