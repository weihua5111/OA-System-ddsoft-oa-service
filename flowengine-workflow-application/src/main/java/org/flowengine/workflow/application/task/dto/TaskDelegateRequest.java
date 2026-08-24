package org.flowengine.workflow.application.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务转交请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务转交请求")
public class TaskDelegateRequest {
    @NotBlank(message = "任务ID不能为空")
    @Schema(description = "任务ID")
    private String taskId;

    @NotBlank(message = "目标用户ID不能为空")
    @Schema(description = "目标用户ID")
    private String userId;

    @Schema(description = "转交原因")
    private String reason;
}
