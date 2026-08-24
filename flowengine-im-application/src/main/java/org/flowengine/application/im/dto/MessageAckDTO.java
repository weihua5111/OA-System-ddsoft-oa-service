package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 消息ACK回执DTO
 *
 * 用于统一记录消息发送、送达、已读等状态回执。
 */
public record MessageAckDTO(
    @NotBlank(message = "消息ID不能为空")
    @Size(max = 64, message = "消息ID长度不能超过64")
    String msgId,

    @NotBlank(message = "用户ID不能为空")
    @Size(max = 64, message = "用户ID长度不能超过64")
    String userId,

    @NotBlank(message = "状态不能为空")
    @Size(max = 32, message = "状态长度不能超过32")
    String status,

    Long timestamp,

    String traceId
) {
}
