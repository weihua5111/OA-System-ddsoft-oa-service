package org.flowengine.im.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * IM 消息发送请求 DTO（兼容前端）
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SendMessageCommand(
    String fromId,
    String toUserId,
    String content,
    String contentType,
    String type,
    String cid,
    String msgId,
    Integer msgSourceType,
    String replyCid,
    String replyContent
) {

    public static SendMessageCommand friendText(String fromId, String toUserId, String content, String contentType,
                                                String replyCid, String replyContent) {
        return new SendMessageCommand(fromId, toUserId, content, contentType, "friend", null, null, 0, replyCid, replyContent);
    }

    public static SendMessageCommand groupText(String fromId, String toUserId, String content, String contentType,
                                               String replyCid, String replyContent) {
        return new SendMessageCommand(fromId, toUserId, content, contentType, "group", null, null, 1, replyCid, replyContent);
    }

    public static SendMessageCommand text(String fromId, String toUserId, String content, String contentType,
                                          String type, Integer msgSourceType, String replyCid, String replyContent) {
        return new SendMessageCommand(fromId, toUserId, content, contentType, type, null, null, msgSourceType, replyCid, replyContent);
    }

    public static SendMessageCommand text(String fromId, String toUserId, String content, String contentType,
                                          String type, String cid, String msgId, Integer msgSourceType,
                                          String replyCid, String replyContent) {
        return new SendMessageCommand(fromId, toUserId, content, contentType, type, cid, msgId, msgSourceType, replyCid, replyContent);
    }
}
