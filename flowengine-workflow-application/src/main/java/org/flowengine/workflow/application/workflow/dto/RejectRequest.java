package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 退回请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "退回请求")
public record RejectRequest(
    @Schema(description = "用户ID")
    @NotBlank(message = "用户ID不能为空")
    String userId,

    @Schema(description = "步骤ID")
    @NotBlank(message = "步骤ID不能为空")
    String stepId,

    @Schema(description = "退回意见")
    String opinion,

    @Schema(description = "退回类型: to_starter-退回发起人, to_prev-退回上一步")
    String rejectType,

    @Schema(description = "目标步骤ID(退回指定步骤时使用)")
    String targetStepId
) {}
