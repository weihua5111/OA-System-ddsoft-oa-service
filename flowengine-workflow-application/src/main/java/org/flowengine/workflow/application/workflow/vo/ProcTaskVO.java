package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程任务VO - 用于Controller层返回
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class ProcTaskVO {

    private Long id;
    private String taskId;
    private String instId;
    private String procId;
    private String procKey;
    private String taskName;
    private String stepId;
    private String stepName;
    private String assignee;
    private String assigneeName;
    private LocalDateTime createTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String taskStatus;
    private Integer priority;
    private Integer delegationStatus;
    private String description;
    private Integer delFlag;
}
