package org.flowengine.workflow.application.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 任务完成请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务完成请求")
public class TaskCompleteRequest {
    @NotBlank(message = "任务ID不能为空")
    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "审批意见")
    private String comment;

    @Schema(description = "审批结果: pass-通过, reject-驳回")
    private String approvalResult;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    @Schema(description = "下一步骤ID")
    private String nextStepId;

    @Schema(description = "目标用户ID")
    private String targetUserId;
}
