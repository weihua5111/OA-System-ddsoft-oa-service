package org.flowengine.application.im.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * IM 消息发送请求 DTO（结构化协议：fromId / msgId / replyMsgId / replyInfo）
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SendMessageCommand(
    String fromId,
    String toUserId,
    String content,
    String contentType,
    String type,
    /** 客户端幂等键（兼容旧字段名 cid） */
    @JsonAlias({"cid"})
    String clientMsgId,
    String msgId,
    Integer msgSourceType,
    /** 被回复消息 ID（兼容旧字段名 replyCid） */
    @JsonAlias({"replyCid"})
    String replyMsgId,
    String replyContent,
    Object replyInfo,
    String fileName,
    Long fileSize,
    String fileUrl,
    String extendData,
    /** 语音/视频时长（秒）；持久化到 ext_data.duration */
    Integer duration,
    /** 20261106-chenweihua：被@的用户 ID 列表；仅群聊生效（私聊忽略，对端必然收到） */
    java.util.List<String> atUserIds,
    /** 20261106-chenweihua：是否@所有人；仅群主或管理员可用 */
    Boolean atAll
) {

    /** 补齐 fromId，保留全部业务字段（含 replyInfo） */
    public SendMessageCommand withFromId(String fromId) {
        return new SendMessageCommand(
                fromId,
                toUserId,
                content,
                contentType,
                type,
                clientMsgId,
                msgId,
                msgSourceType,
                replyMsgId,
                replyContent,
                replyInfo,
                fileName,
                fileSize,
                fileUrl,
                extendData,
                duration,
                atUserIds,
                atAll
        );
    }

    /** 兼容旧调用：cid() 即 clientMsgId */
    public String cid() {
        return clientMsgId;
    }
    /** 兼容旧调用：replyCid() 即 replyMsgId */
    public String replyCid() {
        return replyMsgId;
    }

    public static SendMessageCommand friendText(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        Integer msgSourceType,
        String replyMsgId,
        String replyContent
    ) {
        return text(fromId, toUserId, content, contentType, "friend", msgSourceType, replyMsgId, replyContent);
    }

    public static SendMessageCommand groupText(
        String fromId,
        String groupId,
        String content,
        String contentType,
        Integer msgSourceType,
        String replyMsgId,
        String replyContent
    ) {
        return text(fromId, groupId, content, contentType, "group", msgSourceType, replyMsgId, replyContent);
    }

    public static SendMessageCommand text(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        String clientMsgId,
        String msgId,
        Integer msgSourceType,
        String replyMsgId,
        String replyContent
    ) {
        return new SendMessageCommand(
            fromId,
            toUserId,
            content,
            contentType != null ? contentType : "TEXT",
            type,
            clientMsgId,
            msgId,
            msgSourceType,
            replyMsgId,
            replyContent,
            null,
            null,
            null,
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
        String replyMsgId,
        String replyContent
    ) {
        return text(fromId, toUserId, content, contentType, type, null, null, msgSourceType, replyMsgId, replyContent);
    }

    public static SendMessageCommand file(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        String clientMsgId,
        String msgId,
        Integer msgSourceType,
        String replyMsgId,
        String replyContent,
        Object replyInfo,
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
            clientMsgId,
            msgId,
            msgSourceType,
            replyMsgId,
            replyContent,
            replyInfo,
            fileName,
            fileSize,
            fileUrl,
            extendData,
            null,
            null,
            null
        );
    }

    public static SendMessageCommand file(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        String clientMsgId,
        String msgId,
        Integer msgSourceType,
        String replyMsgId,
        String replyContent,
        String fileName,
        Long fileSize,
        String fileUrl,
        String extendData
    ) {
        return file(fromId, toUserId, content, contentType, type, clientMsgId, msgId, msgSourceType,
                replyMsgId, replyContent, null, fileName, fileSize, fileUrl, extendData);
    }

    public static SendMessageCommand file(
        String fromId,
        String toUserId,
        String content,
        String contentType,
        String type,
        Integer msgSourceType,
        String replyMsgId,
        String replyContent,
        String fileName,
        Long fileSize,
        String fileUrl,
        String extendData
    ) {
        return file(fromId, toUserId, content, contentType, type, null, null, msgSourceType,
                replyMsgId, replyContent, null, fileName, fileSize, fileUrl, extendData);
    }
}
