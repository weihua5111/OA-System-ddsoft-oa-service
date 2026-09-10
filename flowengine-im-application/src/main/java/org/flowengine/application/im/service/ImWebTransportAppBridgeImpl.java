package org.flowengine.application.im.service;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.config.ImWebTransportAppBridge;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 20260911-新增：WebTransport 鉴权与上行分发（对齐 WS 业务语义）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImWebTransportAppBridgeImpl implements ImWebTransportAppBridge {

    private final ImMessageApplicationService messageService;
    private final ImReadRecordService readRecordService;
    private final ImRealtimePushService realtimePushService;
    private final ImMessageEndpointService messageEndpointService;
    private final ImMessageReliabilityService reliabilityService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String authenticate(String token, String claimedUserId) {
        if (token == null || token.isBlank()) {
            log.warn("[WT-Auth] 缺少 token");
            return null;
        }
        try {
            Object loginId = StpUtil.getLoginIdByToken(token);
            if (loginId == null) {
                log.warn("[WT-Auth] token 无效或已过期");
                return null;
            }
            String userId = extractUserId(String.valueOf(loginId));
            if (userId == null || userId.isBlank()) {
                return null;
            }
            if (claimedUserId != null && !claimedUserId.isBlank() && !claimedUserId.equals(userId)) {
                log.warn("[WT-Auth] claimedUserId 与 token 不一致: claimed={}, tokenUser={}", claimedUserId, userId);
                return null;
            }
            return userId;
        } catch (Exception e) {
            log.warn("[WT-Auth] 鉴权失败: {}", e.getMessage());
            return null;
        }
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
            return "heartCheck";
        }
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
                case "heartbeat" -> objectMapper.writeValueAsString(Map.of(
                        "type", "heartbeat",
                        "timestamp", System.currentTimeMillis()
                ));
                default -> {
                    log.debug("[WT-Uplink] 未知类型: {}", type);
                    yield null;
                }
            };
        } catch (Exception e) {
            log.error("[WT-Uplink] 处理失败: userId={}, err={}", userId, e.getMessage());
            try {
                return objectMapper.writeValueAsString(Map.of(
                        "type", "error",
                        "message", "消息处理失败",
                        "timestamp", System.currentTimeMillis()
                ));
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    private String handleFriend(String userId, Map<String, Object> data) throws Exception {
        SendMessageCommand command = SendMessageCommand.friendText(
                userId,
                str(data, "toUserId"),
                str(data, "content"),
                str(data, "contentType"),
                1,
                str(data, "replyCid"),
                str(data, "replyContent")
        );
        var result = messageService.sendMessage(command);
        String cid = result.getMsgId();
        long ts = result.getTimestamp() != null ? result.getTimestamp() : System.currentTimeMillis();
        return objectMapper.writeValueAsString(Map.of(
                "type", "ack",
                "cid", cid,
                "msgId", cid,
                "status", "ok",
                "timestamp", ts
        ));
    }

    private String handleGroup(String userId, Map<String, Object> data) throws Exception {
        SendMessageCommand command = SendMessageCommand.groupText(
                userId,
                str(data, "groupId"),
                str(data, "content"),
                str(data, "contentType"),
                1,
                str(data, "replyCid"),
                str(data, "replyContent")
        );
        var result = messageService.sendMessage(command);
        String cid = result.getMsgId();
        long ts = result.getTimestamp() != null ? result.getTimestamp() : System.currentTimeMillis();
        return objectMapper.writeValueAsString(Map.of(
                "type", "ack",
                "cid", cid,
                "msgId", cid,
                "status", "ok",
                "timestamp", ts
        ));
    }

    private void handleMsgState(String userId, Map<String, Object> data) {
        String fromUserId = str(data, "fromid");
        String endCid = str(data, "end_cid");
        if (endCid != null && !endCid.isBlank()) {
            readRecordService.recordRead(endCid, userId, "用户" + userId, null);
        }
        if (fromUserId != null && !fromUserId.isBlank()) {
            realtimePushService.pushToUser(fromUserId, Map.ofEntries(
                    Map.entry("type", "msg_state"),
                    Map.entry("fromid", userId),
                    Map.entry("id", userId),
                    Map.entry("end_cid", endCid != null ? endCid : ""),
                    Map.entry("touserid", fromUserId)
            ));
        }
    }

    /** loginId 形如 userType:userId 或纯 userId */
    private static String extractUserId(String loginId) {
        if (loginId == null || loginId.isBlank()) return null;
        int idx = loginId.lastIndexOf(':');
        if (idx >= 0 && idx < loginId.length() - 1) {
            return loginId.substring(idx + 1).trim();
        }
        return loginId.trim();
    }

    private static String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v != null ? String.valueOf(v) : null;
    }
}
