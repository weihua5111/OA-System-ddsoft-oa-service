package org.flowengine.appfa.compat.event;

import java.util.Map;

/**
 * 20261027-chenweihua：appfa 端消息已入库事件。
 * <p>
 * appfa（移动端）通过 /fa/api/im/message/send 发消息成功后发布，供 flowengine-server 的跨端桥接
 * 把同一条消息写入原生 im_message / im_session 并推 PC 实时通道。
 * 桥接方直接调用仓储与推送门面写库，不再触发本事件，因此不存在双向回环。
 *
 * @param msgId       消息ID（两端共用同一 ID）
 * @param fromId      发送者用户ID
 * @param targetId    私聊对方用户ID / 群聊群ID
 * @param type        friend / group
 * @param content     消息内容（媒体消息为 URL 或 img[URL] 包裹文本）
 * @param contentType TEXT / IMAGE / FILE / VOICE / VIDEO ...
 * @param cid         客户端消息ID（幂等用，可为 null）
 * @param extras      fileName/fileSize/contenturl 等扩展字段
 * @param timestamp   消息时间（毫秒）
 */
public record AppfaMessageSentEvent(String msgId, String fromId, String targetId, String type,
                                    String content, String contentType, String cid,
                                    Map<String, Object> extras, long timestamp) {
}
