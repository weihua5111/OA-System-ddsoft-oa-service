package org.flowengine.application.im.event;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * 20261027-chenweihua：原生 IM 消息提交成功事件。
 * <p>
 * 仅用于「PC 端发出消息后同步到 appfa（im_msg_content）」，在事务提交后才发布，
 * 保证监听方读到的一定是已落库的消息。事件本身不参与原生推送链路，避免与实时推送重复。
 *
 * @param message  已落库消息的 DTO（含 msgId/fromId/toUserId/type/content/contentType 等）
 * @param chatType 归一化会话类型：friend / group
 */
public record ImMessageSentEvent(MessageDTO message, String chatType) {
}
