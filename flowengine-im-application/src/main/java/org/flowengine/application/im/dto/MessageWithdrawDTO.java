package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * P0-1: 消息撤回DTO
 * <p>
 * 用于处理消息撤回请求
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
public record MessageWithdrawDTO(
    @NotBlank(message = "消息ID不能为空")
    @Size(max = 64, message = "消息ID长度不能超过64")
    String msgId,

    @NotNull(message = "用户ID不能为空")
    Long userId,

    @Size(max = 500, message = "撤回原因长度不能超过500")
    String reason,

    String sessionId
) {
}
