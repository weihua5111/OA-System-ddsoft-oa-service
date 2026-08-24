package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 同步消息传输对象
 *
 * @author 陈伟华
 */
public record SyncMessageDTO(
    @NotBlank(message = "消息ID不能为空")
    @Size(max = 64, message = "消息ID长度不能超过64")
    String msgId,

    @NotBlank(message = "发送者ID不能为空")
    @Size(max = 64, message = "发送者ID长度不能超过64")
    String fromId,

    @NotBlank(message = "接收者ID不能为空")
    @Size(max = 64, message = "接收者ID长度不能超过64")
    String toUserId,

    String msgSourceId,

    @NotBlank(message = "聊天类型不能为空")
    String type,

    String content,

    @NotBlank(message = "消息类型不能为空")
    String contentType,

    Long timestamp,

    Integer readState,

    Integer msgReceiveType,

    Integer msgSourceType,

    String isWithdraw,

    String encryptionType,

    String encryptedData,

    String iv,

    String senderPublicKey
) {
}
