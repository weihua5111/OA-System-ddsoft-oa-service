package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImTransportService;
import org.flowengine.infrastructure.im.event.UserOnlineStatusEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 20260321-陈伟华-IM WebSocket处理器
 * <p>
 * 功能说明：
 * 1. 处理WebSocket连接建立/断开
 * 2. 解析并路由WebSocket消息
 * 3. 消息类型路由：
 *    - friend: 私聊消息 → 存储 → 推送SSE/长轮询 → 返回确认
 *    - group: 群聊消息 → 存储 → 推送给所有群成员 → 返回确认
 *    - msg_state: 已读回执 → 更新消息状态 → 推送给发送者
 *    - heartbeat: 心跳保活
 * 4. 连接管理：记录每个用户的WebSocket连接
 * <p>
 * URL: ws://host/ws-im/websocket/{userId}
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImWebSocketHandler extends TextWebSocketHandler {

    /** 用户连接映射：userId -> WebSocket Session */
    private static final Map<String, WebSocketSession> userSessions = new ConcurrentHashMap<>();

    private final ImMessageApplicationService messageService;
    private final ImSessionApplicationService sessionService;
    private final ImMessageEndpointService messageEndpointService;
    private final ImGroupApplicationService groupService;
    private final ImSseService sseService;
    private final ImTransportService transportService;
    private final ImSecurityUtil securityUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 20250515-陈伟华-推送消息到所有通道（WebSocket + SSE + Polling）
     * 确保多策略降级时消息不丢失
     *
     * 20260526-增强：添加线程安全保护
     */
    private void pushToAllChannels(String userId, Map<String, Object> message) {
        String json = null;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (Exception e) {
            log.error("[WS] JSON序列化失败: userId={}, error={}", userId, e.getMessage());
            return;
        }

        // 1. WebSocket 推送（如果连接存在）
        WebSocketSession wsSession = userSessions.get(userId);
        if (wsSession != null && wsSession.isOpen()) {
            try {
                synchronized (wsSession) {
                    if (wsSession.isOpen()) {
                        wsSession.sendMessage(new TextMessage(json));
                    }
                }
                log.debug("[WS] 推送消息到用户{} (WebSocket)", userId);
            } catch (Exception e) {
                log.warn("[WS] WebSocket推送失败，移除连接: userId={}, error={}", userId, e.getMessage());
                userSessions.remove(userId);
            }
        }

        // 2. SSE 推送（如果有SSE连接）
        if (sseService.isUserOnline(userId)) {
            sseService.pushMessage(userId, message);
            log.debug("[WS] 推送消息到用户{} (SSE)", userId);
        }

        // 3. Polling 队列（兜底，确保降级到轮询时也能收到）
        transportService.pushMessage(userId, message);
        log.debug("[WS] 推送消息到用户{} (Polling队列)", userId);
    }

    // ========== 连接生命周期 ==========

    /**
     * WebSocket连接建立
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String userId = extractUserId(session);
        if (userId == null) {
            log.warn("[WS] 连接建立失败：无法获取用户ID");
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        userSessions.put(userId, session);
        log.info(">>>> [WS] Step1: 用户{}建立WebSocket连接，当前WS连接数: {}", userId, userSessions.size());

        // 发送连接成功消息
        String welcomeMsg = objectMapper.writeValueAsString(Map.of(
                "type", "open",
                "userId", userId,
                "timestamp", System.currentTimeMillis()
        ));
        session.sendMessage(new TextMessage(welcomeMsg));
        log.info(">>>> [WS] Step2: 已发送open消息给{}", userId);

        // 20260526-新增：发送所有在线用户列表给新连接的用户
        log.info(">>>> [WS] Step3: 开始调用sendOnlineUsersList给{}", userId);
        sendOnlineUsersList(userId, session);
        log.info(">>>> [WS] Step4: sendOnlineUsersList完成");

        // 20260526-新增：广播用户上线状态给所有 WebSocket 连接
        log.info(">>>> [WS] Step5: 开始广播上线状态");
        broadcastToWebSocket(userId, "online");
        // 20260526-新增：同时通知 SSE 连接
        log.info(">>>> [WS] Step6: 开始通知SSE服务");
        sseService.pushUserOnlineStatus(userId, "online");

        // 20260807-新增：用户上线时拉取离线消息
        log.info(">>>> [WS] Step7: 开始拉取离线消息");
        try {
            messageEndpointService.replayOffline(userId);
            log.info(">>>> [WS] Step8: 离线消息拉取完成");
        } catch (Exception e) {
            log.error("[WS] 拉取离线消息失败: userId={}, err={}", userId, e.getMessage());
        }

        // 20260807-新增：同步用户所在的群组成员列表
        log.info(">>>> [WS] Step9: 开始同步群组成员");
        try {
            syncUserGroups(userId);
            log.info(">>>> [WS] Step10: 群组成员同步完成");
        } catch (Exception e) {
            log.error("[WS] 同步群组成员失败: userId={}, err={}", userId, e.getMessage());
        }

        log.info(">>>> [WS] Step11: 上线流程完成");
    }

    /**
     * 20260807-新增：同步用户所在的群组成员列表
     */
    private void syncUserGroups(String userId) {
        try {
            List<GroupDTO> myGroups = groupService.getMyGroups();
            if (myGroups == null || myGroups.isEmpty()) {
                log.debug("[WS] 用户{}无群组", userId);
                return;
            }

            int syncedCount = 0;
            for (GroupDTO group : myGroups) {
                List<GroupDTO.GroupMemberDTO> members = group.getMembers();
                if (members == null || members.isEmpty()) {
                    continue;
                }

                List<String> memberIds = members.stream()
                        .map(GroupDTO.GroupMemberDTO::getUserId)
                        .toList();
                sseService.syncGroupMembers(group.getGroupId(), memberIds);
                syncedCount++;
            }

            log.info("[WS] 群组成员同步完成: userId={}, groupCount={}", userId, syncedCount);
        } catch (Exception e) {
            log.error("[WS] 同步群组成员异常: userId={}, err={}", userId, e.getMessage());
        }
    }

    /**
     * 20260526-新增：发送所有在线用户列表给指定用户
     */
    private void sendOnlineUsersList(String userId, WebSocketSession session) {
        try {
            // 20260526-修复：先给自己发送上线消息（让用户自己的会话显示为在线）
            String selfOnlineMsg = objectMapper.writeValueAsString(Map.of(
                    "type", "user_login",
                    "userid", userId,
                    "content", "online"
            ));
            session.sendMessage(new TextMessage(selfOnlineMsg));
            log.info("[WS] 连接成功，发送自身在线状态给用户{}", userId);

            // 获取所有 WebSocket 在线用户
            for (String onlineUserId : userSessions.keySet()) {
                if (onlineUserId.equals(userId)) continue; // 不重复发送自己

                String msg = objectMapper.writeValueAsString(Map.of(
                        "type", "user_login",
                        "userid", onlineUserId,
                        "content", "online"
                ));
                session.sendMessage(new TextMessage(msg));
            }

            // 同时获取所有 SSE 在线用户
            for (String sseUserId : sseService.getOnlineUsers()) {
                if (sseUserId.equals(userId)) continue;
                if (userSessions.containsKey(sseUserId)) continue; // 已通过 WebSocket 发送

                String msg = objectMapper.writeValueAsString(Map.of(
                        "type", "user_login",
                        "userid", sseUserId,
                        "content", "online"
                ));
                session.sendMessage(new TextMessage(msg));
            }
            log.info("[WS] 已向用户{}发送在线用户列表(WebSocket:{}, SSE:{})", 
                    userId, userSessions.size() - 1, sseService.getOnlineUsers().size());
        } catch (Exception e) {
            log.error("[WS] 发送在线用户列表失败: {}", e.getMessage());
        }
    }

    /**
     * 处理WebSocket消息
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String userId = extractUserId(session);
        if (userId == null) {
            log.warn("[WS] 消息处理失败：无法获取用户ID");
            return;
        }

        String payload = message.getPayload();
        if (payload == null || payload.isBlank()) {
            return;
        }

        // 心跳消息直接返回
        if ("heartCheck".equals(payload) || "\"heartCheck\"".equals(payload)) {
            session.sendMessage(new TextMessage("heartCheck"));
            return;
        }

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.readValue(payload, Map.class);
            String type = data != null ? String.valueOf(data.get("type")) : null;

            log.debug("[WS] 收到消息: userId={}, type={}", userId, type);

            if (type == null) {
                return;
            }

            switch (type) {
                case "friend" -> handleFriendMessage(userId, data, session);
                case "group" -> handleGroupMessage(userId, data, session);
                case "msg_state" -> handleMsgStateMessage(userId, data, session);
                case "heartbeat" -> handleHeartbeat(userId, session);
                default -> log.debug("[WS] 未知消息类型: {}", type);
            }
        } catch (Exception e) {
            log.error("[WS] 消息处理异常: userId={}, error={}", userId, e.getMessage());
            sendError(session, "消息处理失败");
        }
    }

    /**
     * WebSocket连接异常
     *
     * 20260526-修复：添加 session 清理，防止僵尸连接残留
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        String userId = extractUserId(session);
        log.error("[WS] WebSocket传输错误: userId={}, error={}", userId, exception.getMessage(), exception);

        // 20260526-修复：清理 session，防止僵尸连接残留
        if (userId != null) {
            WebSocketSession existing = userSessions.get(userId);
            if (existing == session) {
                userSessions.remove(userId);
                log.info("[WS] 清理异常连接: userId={}, remaining={}", userId, userSessions.size());
            }
            // 推送连接异常消息
            sseService.pushOccupyUser(userId);
        }
    }

    /**
     * WebSocket 连接远程关闭
     * 20260526-新增：确保连接断开时正确清理
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String userId = extractUserId(session);
        if (userId != null) {
            // 确保只移除自己的 session
            WebSocketSession existing = userSessions.get(userId);
            if (existing == session) {
                userSessions.remove(userId);
            }
            log.info("[WS] 用户{}断开连接，reason={}，remaining={}",
                    userId, status, userSessions.size());

            // 20260526-新增：广播用户下线状态给所有 WebSocket 连接
            broadcastToWebSocket(userId, "offline");
            // 20260526-新增：同时通知 SSE 连接
            sseService.pushUserOnlineStatus(userId, "offline");
        }
    }

    // ========== 消息处理 ==========

    /**
     * 处理私聊消息
     */
    private void handleFriendMessage(String userId, Map<String, Object> data, WebSocketSession session) {
        try {
            String content = getString(data, "content");
            String contentType = getString(data, "contentType");
            String toUserId = getString(data, "toUserId");
            String replyCid = getString(data, "replyCid");
            String replyContent = getString(data, "replyContent");

            SendMessageCommand command = SendMessageCommand.friendText(
                    userId,
                    toUserId,
                    content,
                    contentType,
                    1,
                    replyCid,
                    replyContent
            );
            var result = messageService.sendMessage(command);

            String cid = result.getMsgId();
            Long timestampVal = result.getTimestamp();
            long ts = timestampVal != null ? timestampVal : System.currentTimeMillis();
            String fromUsername = result.getUsername() != null ? result.getUsername() : "用户" + userId;
            String avatar = result.getAvatar() != null ? result.getAvatar() : "";

            // 20250515-陈伟华-推送到所有通道（WebSocket + SSE + Polling）
            Map<String, Object> friendMsg = Map.ofEntries(
                    Map.entry("type", "friend"),
                    Map.entry("id", toUserId),
                    Map.entry("cid", cid),
                    Map.entry("fromid", userId),
                    Map.entry("username", fromUsername),
                    Map.entry("avatar", avatar),
                    Map.entry("content", content),
                    Map.entry("contentType", contentType != null ? contentType : "TEXT"),
                    Map.entry("timestamp", ts)
            );
            pushToAllChannels(toUserId, friendMsg);

            // 推送已读状态
            Map<String, Object> readStateMsg = Map.ofEntries(
                    Map.entry("type", "msg_state"),
                    Map.entry("fromid", toUserId),
                    Map.entry("id", toUserId),
                    Map.entry("end_cid", ""),
                    Map.entry("touserid", userId)
            );
            pushToAllChannels(userId, readStateMsg);

            String ack = objectMapper.writeValueAsString(Map.of(
                    "type", "ack",
                    "cid", cid,
                    "msgId", cid,
                    "status", "ok",
                    "timestamp", ts
            ));
            session.sendMessage(new TextMessage(ack));

            log.debug("[WS] 私聊消息处理完成: from={}, to={}, cid={}", userId, toUserId, cid);
        } catch (Exception e) {
            log.error("[WS] 私聊消息处理失败: {}", e.getMessage());
            sendError(session, "发送失败");
        }
    }

    /**
     * 处理群聊消息
     */
    private void handleGroupMessage(String userId, Map<String, Object> data, WebSocketSession session) {
        try {
            String content = getString(data, "content");
            String contentType = getString(data, "contentType");
            String groupId = getString(data, "groupId");
            String replyCid = getString(data, "replyCid");
            String replyContent = getString(data, "replyContent");

            SendMessageCommand command = SendMessageCommand.groupText(
                    userId,
                    groupId,
                    content,
                    contentType,
                    1,
                    replyCid,
                    replyContent
            );
            var result = messageService.sendMessage(command);

            String cid = result.getMsgId();
            Long timestampVal = result.getTimestamp();
            long ts = timestampVal != null ? timestampVal : System.currentTimeMillis();
            String fromUsername = result.getUsername() != null ? result.getUsername() : "用户" + userId;
            String avatar = result.getAvatar() != null ? result.getAvatar() : "";

            // 20250515-陈伟华-推送群聊消息到所有通道（需要查询群成员列表）
            Map<String, Object> groupMsg = Map.ofEntries(
                    Map.entry("type", "group"),
                    Map.entry("id", groupId),
                    Map.entry("cid", cid),
                    Map.entry("fromid", userId),
                    Map.entry("username", fromUsername),
                    Map.entry("avatar", avatar),
                    Map.entry("content", content),
                    Map.entry("contentType", contentType != null ? contentType : "TEXT"),
                    Map.entry("timestamp", ts)
            );
            // TODO: 实际应查询群成员列表，逐个推送
            // 当前简化为通过 SSE 的 broadcastGroupMessage 处理
            sseService.broadcastGroupMessage(groupId, groupMsg);
            transportService.pushMessageToGroup(groupId, groupMsg);

            String ack = objectMapper.writeValueAsString(Map.of(
                    "type", "ack",
                    "cid", cid,
                    "msgId", cid,
                    "status", "ok",
                    "timestamp", ts
            ));
            session.sendMessage(new TextMessage(ack));

            log.debug("[WS] 群聊消息处理完成: from={}, group={}, cid={}", userId, groupId, cid);
        } catch (Exception e) {
            log.error("[WS] 群聊消息处理失败: {}", e.getMessage());
            sendError(session, "发送失败");
        }
    }

    /**
     * 处理已读回执
     */
    private void handleMsgStateMessage(String userId, Map<String, Object> data, WebSocketSession session) {
        try {
            String fromUserId = getString(data, "fromid");
            String endCid = getString(data, "end_cid");

            // 20250515-陈伟华-推送已读状态到所有通道
            Map<String, Object> readStateMsg = Map.ofEntries(
                    Map.entry("type", "msg_state"),
                    Map.entry("fromid", userId),
                    Map.entry("id", userId),
                    Map.entry("end_cid", endCid != null ? endCid : ""),
                    Map.entry("touserid", fromUserId)
            );
            pushToAllChannels(fromUserId, readStateMsg);

            log.debug("[WS] 已读回执: from={}, to={}, endCid={}", userId, fromUserId, endCid);
        } catch (Exception e) {
            log.error("[WS] 已读回执处理失败: {}", e.getMessage());
        }
    }

    /**
     * 处理心跳
     */
    private void handleHeartbeat(String userId, WebSocketSession session) {
        try {
            String response = objectMapper.writeValueAsString(Map.of(
                    "type", "heartbeat",
                    "timestamp", System.currentTimeMillis()
            ));
            session.sendMessage(new TextMessage(response));
        } catch (IOException e) {
            log.warn("[WS] 心跳响应失败: userId={}", userId);
        }
    }

    // ========== 工具方法 ==========

    private String extractUserId(WebSocketSession session) {
        // 1. 优先从 session attributes 获取（HandshakeInterceptor 放入的）
        Object userIdAttr = session.getAttributes().get("userId");
        if (userIdAttr != null && !"websocket".equals(userIdAttr.toString())) {
            return userIdAttr.toString();
        }

        // 2. 从路径中提取 userId（支持 /ws-im-native/websocket 和 /ws-im-native/websocket/{userId}）
        String path = session.getUri() != null ? session.getUri().getPath() : "";
        if (path != null && !path.isEmpty()) {
            String[] parts = path.split("/");
            // 从后往前找，找到最后一个非空且不是 "websocket" 的段
            for (int i = parts.length - 1; i >= 0; i--) {
                String part = parts[i];
                if (part != null && !part.isBlank() && !"websocket".equals(part)) {
                    return part.trim();
                }
            }
        }

        // 3. 尝试从 query 参数获取 userId
        String query = session.getUri() != null ? session.getUri().getQuery() : "";
        if (query != null && query.contains("userId=")) {
            for (String param : query.split("&")) {
                if (param.startsWith("userId=")) {
                    return param.substring(7);
                }
            }
        }

        return null;
    }

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private void sendError(WebSocketSession session, String message) {
        try {
            String error = objectMapper.writeValueAsString(Map.of(
                    "type", "error",
                    "message", message,
                    "timestamp", System.currentTimeMillis()
            ));
            session.sendMessage(new TextMessage(error));
        } catch (IOException e) {
            log.warn("[WS] 发送错误消息失败: userId={}, error={}", extractUserId(session), e.getMessage());
        }
    }

    // ========== 静态查询方法 ==========

    public static int getOnlineCount() {
        return userSessions.size();
    }

    public static boolean isUserOnline(String userId) {
        WebSocketSession session = userSessions.get(userId);
        return session != null && session.isOpen();
    }

    public static void sendToUser(String userId, String message) {
        WebSocketSession session = userSessions.get(userId);
        if (session != null && session.isOpen()) {
            try {
                session.sendMessage(new TextMessage(message));
            } catch (IOException e) {
                userSessions.remove(userId);
            }
        }
    }

    /**
     * 20260526-新增：广播用户上下线状态给所有 WebSocket 连接（除自己外）
     */
    private void broadcastToWebSocket(String userId, String status) {
        String msg;
        try {
            msg = objectMapper.writeValueAsString(Map.of(
                    "type", "user_login",
                    "userid", userId,
                    "content", status
            ));
        } catch (Exception e) {
            log.error("[WS] 序列化 user_login 消息失败: {}", e.getMessage());
            return;
        }

        userSessions.forEach((targetUserId, targetSession) -> {
            // 不发给自己
            if (targetUserId.equals(userId)) return;
            if (!targetSession.isOpen()) return;

            try {
                targetSession.sendMessage(new TextMessage(msg));
            } catch (IOException e) {
                log.debug("[WS] 发送消息失败，用户{}连接已断开: {}", targetUserId, e.getMessage());
                userSessions.remove(targetUserId);
            }
        });
        log.info("[WS] 广播用户{}状态为{}完成，接收者{}人", userId, status, userSessions.size() - 1);
    }

    /**
     * 监听用户在线状态变更事件（由 SSE 服务发布）
     * 20260526-新增：确保 SSE 用户上线时 WebSocket 用户也能收到通知
     */
    @EventListener
    public void onUserOnlineStatus(UserOnlineStatusEvent event) {
        String userId = event.getUserId();
        String status = event.getStatus();
        log.info("[WS-Event] 收到用户在线状态变更事件: userId={}, status={}", userId, status);

        // 广播给所有 WebSocket 用户
        broadcastToWebSocket(userId, status);
    }
}
