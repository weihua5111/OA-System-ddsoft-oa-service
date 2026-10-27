package org.flowengine.appfa.compat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua：appfa 通道实时推送器（从 FaImTransportController 内联逻辑提炼）。
 * <p>
 * 两个调用方共用同一份字段口径，避免两端解析漂移：
 * 1. appfa 自身发消息（{@code FaImTransportController#send}）；
 * 2. PC 原生 IM 发消息后跨端桥接同步给 appfa 用户（{@code ImCrossEndBridge}）。
 * <p>
 * 推送体为裸消息 JSON，字段口径与原生 IM（{@code ImPushServiceImpl.buildRealtimePayload}）一致：
 * <b>id / toUserId 是「会话对端」</b>（私聊=对方 userId，群聊=groupId），msgId 才是消息 ID。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class FaImRealtimePublisher {

    private final FaSseHub sseHub;
    private final FaImService imService;
    private final ObjectMapper objectMapper;

    /**
     * 推送一条消息到 appfa 通道：私聊推接收者 + 发送者（多端同步），群聊推全体成员 + 发送者。
     * 无 SSE 连接的用户静默跳过（poll/longpoll 通道兜底）。
     *
     * @param peerIdForSender 发送者视角的会话对端（私聊=接收者，群聊=groupId）
     * @param timestamp       消息时间（毫秒）；null 时取当前时间
     */
    public void publish(String fromId, String targetId, String type, String content,
                        String contentType, String cid, String msgId,
                        Map<String, Object> extras, Long timestamp) {
        try {
            Map<String, Object> sender = imService.userInfo(fromId);
            boolean isGroup = "group".equals(type);
            long ts = timestamp != null ? timestamp : System.currentTimeMillis();

            // 发送方视角：私聊对端是接收者 targetId，群聊对端是群ID
            Map<String, Object> senderMsg = buildRealtimePayload(fromId, targetId, type, content,
                contentType, cid, msgId, extras, sender, ts);

            if (isGroup) {
                // 群消息：推全体成员 + 发送者自己（多端同步）
                String json = objectMapper.writeValueAsString(senderMsg);
                List<String> members = imService.groupMemberIds(targetId);
                members.forEach(m -> sseHub.push(m, json));
                sseHub.push(fromId, json);
            } else {
                // 接收方视角：对端是发送者
                Map<String, Object> receiverMsg = buildRealtimePayload(fromId, fromId, type, content,
                    contentType, cid, msgId, extras, sender, ts);
                sseHub.push(targetId, objectMapper.writeValueAsString(receiverMsg));
                sseHub.push(fromId, objectMapper.writeValueAsString(senderMsg));
            }
        } catch (Exception e) {
            log.warn("[FaImRealtime] SSE实时推送失败（轮询兜底不受影响）: {}", e.getMessage());
        }
    }

    /** 构造单条实时推送体（id/toUserId 均为会话对端，兼容原生 IM 与 appfa 两套消费口径） */
    private Map<String, Object> buildRealtimePayload(String fromId, String peerId, String type,
                                                     String content, String contentType, String cid,
                                                     String msgId, Map<String, Object> extras,
                                                     Map<String, Object> sender, long timestamp) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("msgId", msgId);
        msg.put("id", peerId);
        msg.put("toUserId", peerId);
        msg.put("groupId", "group".equals(type) ? peerId : "");
        msg.put("cid", cid);
        msg.put("fromId", fromId);
        msg.put("fromid", fromId);
        msg.put("username", sender.get("name"));
        msg.put("fromName", sender.get("name"));
        msg.put("avatar", sender.get("photo"));
        msg.put("fromAvatar", sender.get("photo"));
        msg.put("type", type);
        msg.put("content", content);
        msg.put("contentType", contentType);
        msg.put("timestamp", timestamp);
        msg.put("readState", 1);
        msg.put("status", "success");
        if (extras != null) {
            msg.putAll(extras);
            // 原生 IM 消费 fileUrl，appfa 消费 contenturl，两个键都给出避免任一端解析不到
            Object url = extras.get("contenturl");
            if (url != null) {
                msg.put("fileUrl", url);
            }
        }
        return msg;
    }
}
