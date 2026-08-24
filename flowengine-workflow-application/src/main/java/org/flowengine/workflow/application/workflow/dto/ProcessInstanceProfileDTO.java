package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程实例概要查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程实例概要查询参数")
public class ProcessInstanceProfileDTO {
    @Schema(description = "流程定义ID")
    private String procId;

    @Schema(description = "实例ID")
    @NotBlank(message = "实例ID不能为空")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "任务ID")
    private String taskId;
}
