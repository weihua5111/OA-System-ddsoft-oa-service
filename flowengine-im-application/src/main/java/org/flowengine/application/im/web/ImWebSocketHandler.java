package org.flowengine.application.im.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.application.im.service.ImReadRecordService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.flowengine.infrastructure.im.event.UserOnlineStatusEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
 * 20260902-重构：连接表从本类的私有静态 Map 迁到 {@link ImWebSocketSessionRegistry}，
 * 推送统一走 {@link ImRealtimePushService}。原因是原来只有本类能推 WebSocket，
 * 业务层（发消息、标记已读）推不了，导致 HTTP 路径产生的消息到不了 WebSocket 通道。
 * <p>
 * URL: ws://host/ws-im-native/websocket/{userId}
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImWebSocketHandler extends TextWebSocketHandler {

    private final ImMessageApplicationService messageService;
    private final ImSessionApplicationService sessionService;
    private final ImMessageEndpointService messageEndpointService;
    private final ImGroupApplicationService groupService;
    private final ImSseService sseService;
    private final ImRealtimePushService realtimePushService;
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImReadRecordService readRecordService;
    private final ImSecurityUtil securityUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    // 20260908-新增：注入消息可靠性服务
    private final ImMessageReliabilityService reliabilityService;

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

        wsRegistry.register(userId, session);
        log.info(">>>> [WS] Step1: 用户{}建立WebSocket连接，当前WS连接数: {}", userId, wsRegistry.onlineCount());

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
            // 20260908-新增：使用可靠性服务推送离线消息
            reliabilityService.pushOfflineMessages(userId);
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
            for (String onlineUserId : wsRegistry.onlineUserIds()) {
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
                if (wsRegistry.isOnline(sseUserId)) continue; // 已通过 WebSocket 发送

                String msg = objectMapper.writeValueAsString(Map.of(
                        "type", "user_login",
                        "userid", sseUserId,
                        "content", "online"
                ));
                session.sendMessage(new TextMessage(msg));
            }
            log.info("[WS] 已向用户{}发送在线用户列表(WebSocket:{}, SSE:{})",
                    userId, wsRegistry.onlineCount() - 1, sseService.getOnlineUsers().size());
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
            wsRegistry.unregister(userId, session);
            log.info("[WS] 清理异常连接: userId={}, remaining={}", userId, wsRegistry.onlineCount());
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
            wsRegistry.unregister(userId, session);
            log.info("[WS] 用户{}断开连接，reason={}，remaining={}",
                    userId, status, wsRegistry.onlineCount());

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
            realtimePushService.pushToUser(toUserId, friendMsg);

            // 推送已读状态
            Map<String, Object> readStateMsg = Map.ofEntries(
                    Map.entry("type", "msg_state"),
                    Map.entry("fromid", toUserId),
                    Map.entry("id", toUserId),
                    Map.entry("end_cid", ""),
                    Map.entry("touserid", userId)
            );
            realtimePushService.pushToUser(userId, readStateMsg);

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
     * <p>
     * 20260902-修复：原来这里只有一句 {@code TODO: 实际应查询群成员列表，逐个推送}，
     * 实际靠 {@code sseService.broadcastGroupMessage} 广播了事——群成员里走 WebSocket 的人
     * 根本收不到群消息。现改为先查群成员再逐个投递，查不到成员时保留原广播逻辑兜底。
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

            // 逐个投递给群成员（排除发送者自己），三通道兜底
            List<String> memberIds = resolveGroupMemberIds(groupId);
            int delivered;
            if (memberIds.isEmpty()) {
                // 成员查不到时不静默丢弃：退回 SSE 广播 + 轮询组播，至少让在线的人收到
                log.warn("[WS] 群成员列表为空，退回广播投递: groupId={}", groupId);
                sseService.broadcastGroupMessage(groupId, groupMsg);
                delivered = -1;
            } else {
                delivered = realtimePushService.pushToGroup(memberIds, groupMsg, userId);
            }

            String ack = objectMapper.writeValueAsString(Map.of(
                    "type", "ack",
                    "cid", cid,
                    "msgId", cid,
                    "status", "ok",
                    "timestamp", ts
            ));
            session.sendMessage(new TextMessage(ack));

            log.debug("[WS] 群聊消息处理完成: from={}, group={}, cid={}, members={}, delivered={}",
                    userId, groupId, cid, memberIds.size(), delivered);
        } catch (Exception e) {
            log.error("[WS] 群聊消息处理失败: {}", e.getMessage());
            sendError(session, "发送失败");
        }
    }

    /** 查询群成员 ID 列表；查不到返回空列表，由调用方决定兜底策略。 */
    private List<String> resolveGroupMemberIds(String groupId) {
        if (groupId == null || groupId.isBlank()) return List.of();
        try {
            List<GroupDTO.GroupMemberDTO> members = groupService.getGroupMembers(groupId);
            if (members == null || members.isEmpty()) return List.of();
            return members.stream()
                    .map(GroupDTO.GroupMemberDTO::getUserId)
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .toList();
        } catch (Exception e) {
            log.error("[WS] 查询群成员失败: groupId={}, err={}", groupId, e.getMessage());
            return List.of();
        }
    }

    /**
     * 处理已读回执
     * <p>
     * 20260902-新增：除了转发给原发送者，还要落一条已读记录，
     * 否则 /fe/im/message/readInfo 查"谁读过这条消息"时拿不到 WS 通道上报的已读。
     */
    private void handleMsgStateMessage(String userId, Map<String, Object> data, WebSocketSession session) {
        try {
            String fromUserId = getString(data, "fromid");
            String endCid = getString(data, "end_cid");

            // 已读记录：end_cid 是回执位点，代表这条消息已被 userId 阅读
            if (endCid != null && !endCid.isBlank()) {
                readRecordService.recordRead(endCid, userId, resolveDisplayName(userId), null);
            }

            // 20250515-陈伟华-推送已读状态到所有通道
            Map<String, Object> readStateMsg = Map.ofEntries(
                    Map.entry("type", "msg_state"),
                    Map.entry("fromid", userId),
                    Map.entry("id", userId),
                    Map.entry("end_cid", endCid != null ? endCid : ""),
                    Map.entry("touserid", fromUserId)
            );
            if (fromUserId != null && !fromUserId.isBlank()) {
                realtimePushService.pushToUser(fromUserId, readStateMsg);
            }

            log.debug("[WS] 已读回执: from={}, to={}, endCid={}", userId, fromUserId, endCid);
        } catch (Exception e) {
            log.error("[WS] 已读回执处理失败: {}", e.getMessage());
        }
    }

    /** 取当前用户昵称快照；拿不到就退化成"用户+ID"，保证回执列表里不出现空名字。 */
    private String resolveDisplayName(String userId) {
        try {
            String username = securityUtil.getCurrentUsername();
            if (username != null && !username.isBlank()) return username;
        } catch (Exception ignored) {
            // 回执明细是旁路数据，取不到昵称不影响主流程
        }
        return "用户" + userId;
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

    // ========== 在线状态查询 ==========

    public int getOnlineCount() {
        return wsRegistry.onlineCount();
    }

    public boolean isUserOnline(String userId) {
        return wsRegistry.isOnline(userId);
    }

    public void sendToUser(String userId, String payload) {
        wsRegistry.send(userId, payload);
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
        realtimePushService.broadcastToWebSocket(msg, Set.of(userId));
        log.info("[WS] 广播用户{}状态为{}完成，WS在线{}人", userId, status, wsRegistry.onlineCount());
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
