package org.flowengine.workflow.application.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "任务信息")
public class TaskDTO implements Serializable {

    @Schema(description = "任务ID")
    private String id;

    @Schema(description = "任务名称")
    private String name;

    @Schema(description = "任务描述")
    private String description;

    @Schema(description = "流程实例ID")
    private String processInstanceId;

    @Schema(description = "流程定义ID")
    private String processDefinitionId;

    @Schema(description = "任务定义Key")
    private String taskDefinitionKey;

    @Schema(description = "办理人ID")
    private String assignee;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "截止时间")
    private LocalDateTime dueDate;

    @Schema(description = "优先级")
    private Integer priority;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "发起人")
    private String initiator;
}
