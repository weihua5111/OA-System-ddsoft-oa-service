package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 催办流程请求DTO - 催办当前步骤所有待办人
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "催办流程请求")
public record UrgeInstanceRequest(
        @Schema(description = "流程实例ID")
        @NotBlank(message = "流程实例ID不能为空")
        String instanceId,

        @Schema(description = "用户ID（催办人）")
        @NotBlank(message = "用户ID不能为空")
        String userId,

        @Schema(description = "步骤ID")
        String stepId,

        @Schema(description = "催办备注")
        String remark
) {}
