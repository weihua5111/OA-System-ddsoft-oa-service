package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程退回DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程退回")
public class ProcessBackDTO {
    @NotBlank(message = "实例ID不能为空")
    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "当前步骤ID")
    private String fromStepId;

    @Schema(description = "目标步骤ID")
    private String toStepId;

    @Schema(description = "目标用户ID")
    private String toUserId;

    @Schema(description = "退回意见")
    private String opinion;

    @Schema(description = "当前用户ID")
    private String fromUserId;
}