package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程抄送DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程抄送")
public class ProcessCCDTO {
    @NotBlank(message = "实例ID不能为空")
    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "目标用户ID列表")
    private List<String> toUserIds;

    @Schema(description = "发送人ID")
    private String fromUserId;
}
