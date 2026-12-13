package org.flowengine.application.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.im.domain.repository.ImClusterPushPort;
import org.flowengine.im.domain.repository.ImRealtimePushPort;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.im.domain.repository.ImWebTransportAppBridge;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebTransport 鉴权与上行分发（对齐 WS 业务语义）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImWebTransportAppBridgeImpl implements ImWebTransportAppBridge {

    private final ImMessageApplicationService messageService;
    private final ImReadRecordService readRecordService;
    private final ImRealtimePushPort realtimePushService;
    private final ImMessageEndpointService messageEndpointService;
    private final ImMessageReliabilityService reliabilityService;
    private final ImClusterPushPort clusterPushBridge;
    /** 第二十波 im9：原直用 ImSaTokenBinder 静态类（infrastructure），改走领域端口。 */
    private final ImSecurityPort securityPort;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** userId → 最近一次鉴权成功的 token，供上行绑定登录上下文 */
    private final ConcurrentHashMap<String, String> userTokens = new ConcurrentHashMap<>();

    @Override
    public String authenticate(String token, String claimedUserId) {
        String userId = securityPort.authenticate(token, claimedUserId);
        if (userId != null) {
            userTokens.put(userId, token);
        }
        return userId;
    }

    @Override
    public void onSessionAuthenticated(String userId) {
        try {
            messageEndpointService.replayOffline(userId);
            reliabilityService.pushOfflineMessages(userId);
        } catch (Exception e) {
            log.warn("[WT-Auth] 离线补发失败: userId={}, err={}", userId, e.getMessage());
        }
    }

    @Override
    public String handleInbound(String userId, String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) return null;
        if ("heartCheck".equals(payloadJson) || "\"heartCheck\"".equals(payloadJson)) {
            if (userId != null) {
                clusterPushBridge.refreshPresence(userId);
            }
            return "heartCheck";
        }
        String token = userId != null ? userTokens.get(userId) : null;
        return securityPort.callWithToken(token, () -> {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = objectMapper.readValue(payloadJson, Map.class);
                String type = data != null ? String.valueOf(data.get("type")) : null;
                if (type == null || "null".equals(type)) return null;

                return switch (type) {
                    case "auth" -> null; // 鉴权由 Bootstrap 处理
                    case "friend" -> handleFriend(userId, data);
                    case "group" -> handleGroup(userId, data);
                    case "msg_state" -> {
                        handleMsgState(userId, data);
                        yield null;
                    }
                    case "heartbeat" -> {
                        if (userId != null) {
                            clusterPushBridge.refreshPresence(userId);
                        }
                        yield objectMapper.writeValueAsString(Map.of(
                            "type", ImPushTypeConstants.HEARTBEAT,
                            "timestamp", System.currentTimeMillis()
                        ));
                    }
                    default -> {
                        log.debug("[WT-Uplink] 未知类型: {}", type);
                        yield null;
                    }
                };
            } catch (Exception e) {
                log.error("[WT-Uplink] 处理失败: userId={}, err={}", userId, e.getMessage());
                try {
                    return objectMapper.writeValueAsString(Map.of(
                            "type", ImPushTypeConstants.ERROR,
                            "message", "消息处理失败",
                            "timestamp", System.currentTimeMillis()
                    ));
                } catch (Exception ignored) {
                    return null;
                }
            }
        });
    }

    private String handleFriend(String userId, Map<String, Object> data) throws Exception {
        String replyMsgId = firstStr(data, "replyMsgId", "replyCid");
        String replyContent = str(data, "replyContent");
        Object rawReply = data.get("replyInfo");
        if ((replyMsgId == null || replyMsgId.isBlank()) && rawReply instanceof Map<?, ?> replyInfo) {
            Object rid = replyInfo.get("msgId");
            if (rid == null) rid = replyInfo.get("cid");
            if (rid != null) replyMsgId = String.valueOf(rid);
            if (replyContent == null || replyContent.isBlank()) {
                Object rc = replyInfo.get("content");
                if (rc != null) replyContent = String.valueOf(rc);
            }
        }
        SendMessageCommand command = SendMessageCommand.friendText(
                userId,
                str(data, "toUserId"),
                str(data, "content"),
                str(data, "contentType"),
                1,
                replyMsgId,
                replyContent
        );
        var result = messageService.sendMessage(command);
        String msgId = result.getMsgId();
        long ts = result.getTimestamp() != null ? result.getTimestamp() : System.currentTimeMillis();
        return objectMapper.writeValueAsString(Map.of(
                "type", ImPushTypeConstants.ACK,
                "msgId", msgId,
                "status", "ok",
                "timestamp", ts
        ));
    }

    private String handleGroup(String userId, Map<String, Object> data) throws Exception {
        String replyMsgId = firstStr(data, "replyMsgId", "replyCid");
        String replyContent = str(data, "replyContent");
        Object rawReply = data.get("replyInfo");
        if ((replyMsgId == null || replyMsgId.isBlank()) && rawReply instanceof Map<?, ?> replyInfo) {
            Object rid = replyInfo.get("msgId");
            if (rid == null) rid = replyInfo.get("cid");
            if (rid != null) replyMsgId = String.valueOf(rid);
            if (replyContent == null || replyContent.isBlank()) {
                Object rc = replyInfo.get("content");
                if (rc != null) replyContent = String.valueOf(rc);
            }
        }
        SendMessageCommand command = SendMessageCommand.groupText(
                userId,
                str(data, "groupId"),
                str(data, "content"),
                str(data, "contentType"),
                1,
                replyMsgId,
                replyContent
        );
        var result = messageService.sendMessage(command);
        String msgId = result.getMsgId();
        long ts = result.getTimestamp() != null ? result.getTimestamp() : System.currentTimeMillis();
        return objectMapper.writeValueAsString(Map.of(
                "type", ImPushTypeConstants.ACK,
                "msgId", msgId,
                "status", "ok",
                "timestamp", ts
        ));
    }

    private void handleMsgState(String userId, Map<String, Object> data) {
        String fromUserId = firstStr(data, "fromId", "fromUserId");
        String endMsgId = firstStr(data, "endMsgId", "endCid");
        if (endMsgId != null && !endMsgId.isBlank()) {
            readRecordService.recordRead(endMsgId, userId, "用户" + userId, null);
        }
        if (fromUserId != null && !fromUserId.isBlank()) {
            realtimePushService.pushToUser(fromUserId, Map.ofEntries(
                    Map.entry("type", ImPushTypeConstants.MSG_STATE),
                    Map.entry("fromId", userId),
                    Map.entry("id", userId),
                    Map.entry("endMsgId", endMsgId != null ? endMsgId : ""),
                    Map.entry("toUserId", fromUserId)
            ));
        }
    }

    private static String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null ? String.valueOf(v) : null;
    }

    private static String firstStr(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            String v = str(map, key);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }
}
