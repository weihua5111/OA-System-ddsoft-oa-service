package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程催办DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程催办")
public class ProcessUrgeDTO {
    @NotBlank(message = "实例ID不能为空")
    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "发送人ID")
    private String fromUserId;

    @Schema(description = "接收人ID")
    private String toUserId;
}