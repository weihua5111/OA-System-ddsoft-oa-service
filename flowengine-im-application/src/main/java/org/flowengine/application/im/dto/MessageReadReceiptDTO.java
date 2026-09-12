package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * P0-1: 消息已读回执DTO
 * <p>
 * 用于处理消息已读回执请求
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
public record MessageReadReceiptDTO(
    @NotBlank(message = "消息ID不能为空")
    @Size(max = 64, message = "消息ID长度不能超过64")
    String msgId,

    @NotNull(message = "用户ID不能为空")
    Long userId,

    String sessionId,

    String deviceId
) {
}
