package org.flowengine.workflow.domain.model.task;

import lombok.Data;
import lombok.Builder;
import java.util.Map;

/**
 * 任务操作领域模型
 */
@Data
@Builder
public class TaskAction {

    public static final String ACTION_COMPLETE = "complete";
    public static final String ACTION_CLAIM = "claim";
    public static final String ACTION_UNCLAIM = "unclaim";
    public static final String ACTION_DELEGATE = "delegate";
    public static final String ACTION_TRANSFER = "transfer";
    public static final String ACTION_REJECT = "reject";
    public static final String ACTION_BACKWARD = "backward";
    public static final String ACTION_SUSPEND = "suspend";
    public static final String ACTION_ACTIVATE = "activate";

    private String taskId;
    private String actionType;
    private String assignee;
    private String targetUserId;
    private String comment;
    private String formData;
    private Map<String, Object> variables;
    private String outcome;
    private String priority;
    private String dueDate;

    public boolean isComplete() {
        return ACTION_COMPLETE.equals(actionType);
    }

    public boolean isClaim() {
        return ACTION_CLAIM.equals(actionType);
    }

    public boolean isDelegate() {
        return ACTION_DELEGATE.equals(actionType);
    }

    public boolean isTransfer() {
        return ACTION_TRANSFER.equals(actionType);
    }
}
