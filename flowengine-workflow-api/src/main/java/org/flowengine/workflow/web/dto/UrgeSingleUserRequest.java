package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 单用户催办请求DTO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "单用户催办请求")
public record UrgeSingleUserRequest(
        @Schema(description = "流程实例ID")
        @NotBlank(message = "流程实例ID不能为空")
        String instanceId,

        @Schema(description = "用户ID（催办人）")
        @NotBlank(message = "用户ID不能为空")
        String userId,

        @Schema(description = "目标用户ID（被催办人）")
        @NotBlank(message = "目标用户ID不能为空")
        String targetUserId,

        @Schema(description = "催办备注")
        String remark
) {}
