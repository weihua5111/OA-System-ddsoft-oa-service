package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 步骤实例领域模型
 */
@Data
@Builder
public class StepInstance {

    private String id;
    private String processInstanceId;
    private String stepDefinitionId;
    private String stepName;
    private String assignee;
    private String owner;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private LocalDateTime claimTime;
    private LocalDateTime completeTime;
    private String comment;
    private String opinion;
    private String attachment;
    private String formData;
    private String outcome;
    private Integer duration;
    private String tenantId;

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CLAIMED = "CLAIMED";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_DELEGATED = "DELEGATED";
    public static final String STATUS_TRANSFERRED = "TRANSFERRED";

    public boolean isCompleted() {
        return STATUS_COMPLETED.equals(status);
    }

    public boolean isPending() {
        return STATUS_PENDING.equals(status);
    }

    public void claim(String userId) {
        this.assignee = userId;
        this.claimTime = LocalDateTime.now();
        this.status = STATUS_CLAIMED;
    }

    public void complete(String outcome, String comment) {
        this.outcome = outcome;
        this.comment = comment;
        this.completeTime = LocalDateTime.now();
        this.endTime = LocalDateTime.now();
        this.status = STATUS_COMPLETED;
        if (this.startTime != null) {
            this.duration = (int) java.time.Duration.between(this.startTime, this.endTime).toMinutes();
        }
    }
}
