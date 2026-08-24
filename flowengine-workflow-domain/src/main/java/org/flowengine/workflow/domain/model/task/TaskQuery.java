package org.flowengine.workflow.domain.model.task;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 任务查询领域模型
 */
@Data
@Builder
public class TaskQuery {

    private String taskId;
    private String name;
    private String description;
    private String processInstanceId;
    private String processDefinitionKey;
    private String executionId;
    private String assignee;
    private String owner;
    private String candidateUser;
    private String candidateGroup;
    private String priority;
    private String category;
    private LocalDateTime createTime;
    private LocalDateTime dueDate;
    private LocalDateTime claimTime;
    private String suspensionState;
    private String tenantId;
    private Map<String, Object> variables;

    public boolean isSuspended() {
        return "2".equals(suspensionState);
    }

    public boolean isActive() {
        return assignee != null && !assignee.isEmpty();
    }
}
