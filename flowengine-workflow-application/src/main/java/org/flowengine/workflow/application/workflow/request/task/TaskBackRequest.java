package org.flowengine.workflow.application.workflow.request.task;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务退回请求
 *
 * @author ChenWeihua
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务退回请求")
public class TaskBackRequest {
    @NotBlank(message = "任务ID不能为空")
    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "目标步骤Key")
    private String targetStepKey;

    @Schema(description = "退回原因")
    private String reason;
}
