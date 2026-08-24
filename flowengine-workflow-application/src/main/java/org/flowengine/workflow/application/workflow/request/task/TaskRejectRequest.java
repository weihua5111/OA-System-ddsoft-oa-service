package org.flowengine.workflow.application.workflow.request.task;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务驳回请求
 *
 * @author ChenWeihua
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务驳回请求")
public class TaskRejectRequest {
    @NotBlank(message = "任务ID不能为空")
    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "驳回意见")
    private String opinion;

    @Schema(description = "目标步骤ID（驳回到指定步骤）")
    private String targetStepId;
}
