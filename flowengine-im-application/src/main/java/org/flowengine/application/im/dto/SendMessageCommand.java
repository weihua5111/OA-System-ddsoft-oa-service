package org.flowengine.application.im.dto;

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
    String replyContent,
    Object replyInfo,
    String fileName,
    Long fileSize,
    String fileUrl,
    String extendData
) {

    public static SendMessageCommand friendText(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        Integer msgSourceType,
        String replyCid,
        String replyContent
    ) {
        return text(fromId, toUserId, content, contentType, "friend", msgSourceType, replyCid, replyContent);
    }

    public static SendMessageCommand groupText(
        String fromId,
        String groupId,
        String content,
        String contentType,
        Integer msgSourceType,
        String replyCid,
        String replyContent
    ) {
        return text(fromId, groupId, content, contentType, "group", msgSourceType, replyCid, replyContent);
    }

    public static SendMessageCommand text(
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
        return new SendMessageCommand(
            fromId,
            toUserId,
            content,
            contentType != null ? contentType : "TEXT",
            type,
            cid,
            msgId,
            msgSourceType,
            replyCid,
            replyContent,
            null,
            null,
            null,
            null,
            null
        );
    }

    public static SendMessageCommand text(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        Integer msgSourceType,
        String replyCid,
        String replyContent
    ) {
        return text(fromId, toUserId, content, contentType, type, null, null, msgSourceType, replyCid, replyContent);
    }

    public static SendMessageCommand file(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        String cid,
        String msgId,
        Integer msgSourceType,
        String replyCid,
        String replyContent,
        String fileName,
        Long fileSize,
        String fileUrl,
        String extendData
    ) {
        return new SendMessageCommand(
            fromId,
            toUserId,
            content,
            contentType,
            type,
            cid,
            msgId,
            msgSourceType,
            replyCid,
            replyContent,
            null,
            fileName,
            fileSize,
            fileUrl,
            extendData
        );
    }

    public static SendMessageCommand file(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        Integer msgSourceType,
        String replyCid,
        String replyContent,
        String fileName,
        Long fileSize,
        String fileUrl,
        String extendData
    ) {
        return file(fromId, toUserId, content, contentType, type, null, null, msgSourceType, replyCid, replyContent, fileName, fileSize, fileUrl, extendData);
    }
}
