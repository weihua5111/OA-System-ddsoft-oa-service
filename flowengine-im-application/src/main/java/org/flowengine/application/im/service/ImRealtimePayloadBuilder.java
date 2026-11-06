package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;

import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua：原生 IM 实时推送体构造器。
 * <p>
 * 从 {@code ImPushServiceImpl.buildRealtimePayload} 原样抽出，供两处共用：
 * 1. 原生推送（WebSocket/SSE/Polling）；
 * 2. 跨端桥接把移动端消息推给 PC 用户。
 * 字段口径必须与前端渲染链路一致，抽公共方法可避免两处各自维护导致漂移。
 */
public final class ImRealtimePayloadBuilder {

    private ImRealtimePayloadBuilder() {
    }

    /**
     * 构造实时推送体。
     *
     * @param message    消息 DTO
     * @param pushTarget 推送目标（私聊=接收者 userId，群聊=groupId）；用于定位会话对端
     */
    public static Map<String, Object> build(MessageDTO message, String pushTarget) {
        String fromId = message.getFromId() != null ? message.getFromId() : "";
        String username = message.getFromUsername() != null ? message.getFromUsername()
                : (message.getUsername() != null ? message.getUsername() : "用户" + fromId);
        String avatar = message.getFromUserPhoto() != null ? message.getFromUserPhoto()
                : (message.getAvatar() != null ? message.getAvatar() : "");
        String content = message.getContent() != null ? message.getContent() : "";
        String contentType = message.getContentType() != null ? message.getContentType() : "TEXT";
        String msgId = message.getMsgId() != null ? message.getMsgId() : "";
        long timestamp;
        if (message.getSendTime() != null) {
            timestamp = message.getSendTime().toInstant(ZoneOffset.ofHours(8)).toEpochMilli();
        } else if (message.getTimestamp() != null) {
            timestamp = message.getTimestamp();
        } else {
            timestamp = System.currentTimeMillis();
        }

        String type = message.getType();
        boolean group = "group".equalsIgnoreCase(type) || "GROUP".equalsIgnoreCase(type)
                || "groupchat".equalsIgnoreCase(type);

        // 会话对端：单聊用消息真实 toUserId（聊天对象），群聊用 groupId。
        // 注意：push 目标可能是发信方自己（多端同步），此时 toUserId 参数≠会话对端，
        // 前端 mine=true 时靠 payload.toUserId / id 定位会话，必须写会话对端而非推送目标。
        String conversationPeer;
        String dtoTo = message.getToUserId();
        if (group) {
            conversationPeer = pushTarget;
        } else if (dtoTo != null && !dtoTo.isBlank()) {
            conversationPeer = dtoTo;
        } else {
            conversationPeer = pushTarget;
        }

        // 结构化实时协议：仅 camelCase（fromId/msgId）；duration 可选故用可变 Map
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", group ? "group" : "friend");
        payload.put("id", conversationPeer);
        payload.put("groupId", group ? conversationPeer : "");
        payload.put("toUserId", conversationPeer);
        payload.put("msgId", msgId);
        payload.put("fromId", fromId);
        payload.put("fromName", username);
        payload.put("username", username);
        payload.put("fromAvatar", avatar);
        payload.put("avatar", avatar);
        payload.put("content", content);
        payload.put("contentType", contentType);
        payload.put("timestamp", timestamp);
        payload.put("fileUrl", message.getFileUrl() != null ? message.getFileUrl() : content);
        payload.put("url", message.getUrl() != null ? message.getUrl() : content);
        payload.put("fileName", message.getFileName() != null ? message.getFileName() : "");
        payload.put("fileSize", message.getFileSize() != null ? message.getFileSize() : 0L);
        if (message.getDuration() != null && message.getDuration() > 0) {
            payload.put("duration", message.getDuration());
        }
        // 20261027-chenweihua：引用回复字段透传。此前实时推送体（WS/SSE/轮询共用）丢引用信息，
        // 接收端要刷新拉历史才显示引用块。嵌套 replyInfo 为主口径，扁平两键是老协议兜底。
        if (message.getReplyInfo() != null) {
            payload.put("replyInfo", message.getReplyInfo());
        }
        if (message.getReplyMsgId() != null && !message.getReplyMsgId().isBlank()) {
            payload.put("replyMsgId", message.getReplyMsgId());
            payload.put("replyContent", message.getReplyContent() != null ? message.getReplyContent() : "");
        }
        // 20261106-chenweihua：@提及名单透传。「是否@到我」由接收端用自身 ID 比对得出：
        // 群消息推送体是一次构造、多端广播，服务端无法在共享载荷里写 per-recipient 判定。
        if (group) {
            payload.put("atUserIds", message.getAtUserIds() != null ? message.getAtUserIds() : List.of());
            payload.put("atAll", Boolean.TRUE.equals(message.getAtAll()));
        }
        return payload;
    }
}
