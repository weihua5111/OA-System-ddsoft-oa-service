package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 恢复流程请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "恢复流程请求")
public record ActivateRequest(
        @Schema(description = "用户ID")
        @NotNull(message = "用户ID不能为空")
        Long userId,

        @Schema(description = "用户名称")
        String userName,

        @Schema(description = "恢复原因")
        String reason
) {}
