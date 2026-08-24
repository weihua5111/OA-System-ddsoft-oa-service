package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 挂起流程请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "挂起流程请求")
public record SuspendRequest(
        @Schema(description = "用户ID")
        @NotNull(message = "用户ID不能为空")
        Long userId,

        @Schema(description = "用户名称")
        String userName,

        @Schema(description = "挂起原因")
        String reason
) {}
