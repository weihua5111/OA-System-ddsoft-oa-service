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
import org.flowengine.application.im.service.ImTypingService;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.infrastructure.im.config.ImDevicePresenceService;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.config.ImSaTokenBinder;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.flowengine.infrastructure.im.event.UserOnlineStatusEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    // 20260912-新增：正在输入状态
    private final ImTypingService typingService;
    // 20260912-新增：设备在线登记
    private final ImDevicePresenceService devicePresenceService;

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
        registerDevicePresence(userId, session);
        log.info(">>>> [WS] Step1: 用户{}建立WebSocket连接，当前WS连接数: {}", userId, wsRegistry.onlineCount());

        // 发送连接成功消息。
        // 20261001-chenweihua：客户端可能在握手成功后半秒内就关掉标签页/刷新页面，此时 Tomcat 已关掉
        // 底层 socket，sendMessage 会抛 IllegalStateException（"...session has been closed"）。异常一旦
        // 逃出本方法，ExceptionWebSocketHandlerDecorator 会再加一条 ERROR「Closing session due to
        // exception」并强制关会话，日志里就成了两条互相干扰的错误。这里把「发不出去」直接当成
        // 「连接已消失」：注销登记并结束，后面的上线流程（拉离线消息、同步群成员）没有再跑的意义。
        String welcomeMsg = objectMapper.writeValueAsString(Map.of(
                "type", ImPushTypeConstants.OPEN,
                "userId", userId,
                "timestamp", System.currentTimeMillis()
        ));
        if (!sendSafely(session, welcomeMsg)) {
            log.info("[WS] 会话已关闭，跳过上线流程: userId={}", userId);
            wsRegistry.unregister(userId, session);
            return;
        }
        log.info(">>>> [WS] Step2: 已发送open消息给{}", userId);

        // 20260526-新增：发送所有在线用户列表给新连接的用户
        log.info(">>>> [WS] Step3: 开始调用sendOnlineUsersList给{}", userId);
        if (!sendOnlineUsersList(userId, session)) {
            log.info("[WS] 在线用户列表未发完即断线，跳过上线流程: userId={}", userId);
            wsRegistry.unregister(userId, session);
            return;
        }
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

        // 20260807-新增：同步用户所在的群组成员列表（需登录上下文）
        log.info(">>>> [WS] Step9: 开始同步群组成员");
        try {
            ImSaTokenBinder.runWithToken(extractToken(session), () -> syncUserGroups(userId));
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
     *
     * 20261001-chenweihua：改为返回是否发完。对端在名单还没发完时就把连接关掉是常态
     * （浏览器关标签页/刷新），继续往下发只会继续失败；把结果交回调用方，让它收口。
     */
    private boolean sendOnlineUsersList(String userId, WebSocketSession session) {
        try {
            // 20260526-修复：先给自己发送上线消息（让用户自己的会话显示为在线）
            String selfOnlineMsg = objectMapper.writeValueAsString(Map.of(
                    "type", ImPushTypeConstants.USER_LOGIN,
                    "userId", userId,
                    "content", "online"
            ));
            if (!sendSafely(session, selfOnlineMsg)) return false;
            log.info("[WS] 连接成功，发送自身在线状态给用户{}", userId);

            // 获取所有 WebSocket 在线用户（截断，避免 O(在线数) 打爆握手）
            final int maxList = 200;
            int pushed = 0;
            for (String onlineUserId : wsRegistry.onlineUserIds()) {
                if (onlineUserId.equals(userId)) continue;
                if (pushed >= maxList) break;

                String msg = objectMapper.writeValueAsString(Map.of(
                        "type", ImPushTypeConstants.USER_LOGIN,
                        "userId", onlineUserId,
                        "content", "online"
                ));
                if (!sendSafely(session, msg)) return false;
                pushed++;
            }

            // 同时获取所有 SSE 在线用户
            for (String sseUserId : sseService.getOnlineUsers()) {
                if (sseUserId.equals(userId)) continue;
                if (wsRegistry.isOnline(sseUserId)) continue;
                if (pushed >= maxList) break;

                String msg = objectMapper.writeValueAsString(Map.of(
                        "type", ImPushTypeConstants.USER_LOGIN,
                        "userId", sseUserId,
                        "content", "online"
                ));
                if (!sendSafely(session, msg)) return false;
                pushed++;
            }
            log.info("[WS] 已向用户{}发送在线用户列表(推送={}, WS本机={}, SSE本机={})",
                    userId, pushed, wsRegistry.onlineCount() - 1, sseService.getOnlineUsers().size());
            return true;
        } catch (Exception e) {
            log.error("[WS] 发送在线用户列表失败: {}", e.getMessage());
            return false;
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

        // 心跳消息直接返回，并续期集群 presence，避免静默在线 > TTL 后跨实例路由失效
        if ("heartCheck".equals(payload) || "\"heartCheck\"".equals(payload)) {
            wsRegistry.refreshPresence(userId);
            String deviceId = extractDeviceId(session);
            if (deviceId != null) {
                devicePresenceService.refresh(userId, deviceId);
            }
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

            // 20260911：上行业务依赖 LoginHelper，临时绑定握手时的 token
            String token = extractToken(session);
            switch (type) {
                case ImPushTypeConstants.FRIEND -> ImSaTokenBinder.runWithToken(token, () -> handleFriendMessage(userId, data, session));
                case ImPushTypeConstants.GROUP -> ImSaTokenBinder.runWithToken(token, () -> handleGroupMessage(userId, data, session));
                case ImPushTypeConstants.MSG_STATE -> ImSaTokenBinder.runWithToken(token, () -> handleMsgStateMessage(userId, data, session));
                case ImPushTypeConstants.TYPING -> ImSaTokenBinder.runWithToken(token, () -> handleTypingMessage(userId, data));
                case ImPushTypeConstants.HEARTBEAT -> handleHeartbeat(userId, session);
                // 20261017-chenweihua：未知 type 原来只 log.debug 后静默丢弃。
                // 客户端发完就等回执，收不到任何东西就永远挂着，既不知道失败也不知道原因，
                // 最后只能靠超时兜底，而超时点在业务层看不出来。
                // 这里补一条 error 回包：回包文案固定，不把 type 原样回显，
                // 避免把客户端可控的任意字符串反射回报文；原始 type 只留在服务端日志里排查。
                default -> {
                    log.debug("[WS] 未知消息类型: userId={}, type={}", userId, type);
                    sendError(session, "不支持的消息类型");
                }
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
     *
     * 20261001-chenweihua：改为不向外抛任何异常。旧实现直接取 exception.getMessage()，
     * 且清理逻辑裸奔没有兜底，一旦 exception 为 null（底层容器直接掐断连接时会出现）
     * 或清理过程本身抛错，异常就会冒泡到 ExceptionWebSocketHandlerDecorator，
     * 由它再记一条 ERROR「Closing session due to exception」并强制关会话。
     * 于是日志里出现两条互相干扰的错误，真正原因被淹没。
     * 这里三处收口：日志 null 安全、清理单独 try/catch、会话仍开着才静默关闭。
     *
     * 20261001-chenweihua：日志再分两档。浏览器刷新/关标签页时不会发关闭帧，Tomcat 读到 EOF
     * 抛 java.io.EOFException（无 message），旧代码只打 getMessage() 就成了「error=null」，
     * 每分钟几十条，真正的故障反而看不见。现在对端正常消失只留一行 info（对齐
     * PlusWebSocketHandler 的既有口径），其余仍按 warn 打全堆栈，便于定位。
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        String userId = extractUserId(session);
        if (isBenignTransportError(exception)) {
            log.info("[WS] 客户端连接中断: userId={}, cause={}", userId, describeThrowable(exception));
        } else {
            log.warn("[WS] WebSocket传输错误: userId={}", userId, exception);
        }

        // 清理 session，防止僵尸连接残留。清理失败不向上抛：抛出去只会让装饰器再关一次会话、再记一条 ERROR。
        try {
            if (userId != null) {
                wsRegistry.unregister(userId, session);
                log.info("[WS] 清理异常连接: userId={}, remaining={}, stillOnline={}",
                        userId, wsRegistry.onlineCount(), wsRegistry.isOnline(userId));
                // 20260911：仅当该用户已无任何 WS 时再通知 SSE 占线踢出，避免多端互相踢
                if (!wsRegistry.isOnline(userId)) {
                    sseService.pushOccupyUser(userId);
                }
            }
        } catch (Exception error) {
            log.warn("[WS] 传输错误后清理连接失败: userId={}, err={}", userId, error.getMessage());
        }

        // 会话仍开着就主动关闭，避免半死连接继续占内存、继续被当成推送目标
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (Exception error) {
            log.debug("[WS] 关闭异常会话失败: userId={}, err={}", userId, error.getMessage());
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
            String deviceId = extractDeviceId(session);
            wsRegistry.unregister(userId, session);
            if (deviceId != null) {
                devicePresenceService.unregister(userId, deviceId);
            }
            boolean stillOnline = wsRegistry.isOnline(userId);
            log.info("[WS] 用户{}断开连接，reason={}，remainingConnections={}，userStillOnline={}",
                    userId, status, wsRegistry.onlineCount(), stillOnline);

            // 20260911：同账号多端——仅当该用户已无剩余 WS 时才广播 offline
            if (!stillOnline) {
                broadcastToWebSocket(userId, "offline");
                sseService.pushUserOnlineStatus(userId, "offline");
            }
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
            String replyMsgId = firstString(data, "replyMsgId", "replyCid");
            String replyContent = getString(data, "replyContent");
            if ((replyMsgId == null || replyMsgId.isBlank()) && data.get("replyInfo") instanceof Map<?, ?> replyInfo) {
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
                    toUserId,
                    content,
                    contentType,
                    1,
                    replyMsgId,
                    replyContent
            );
            var result = messageService.sendMessage(command);

            String cid = result.getMsgId();
            Long timestampVal = result.getTimestamp();
            long ts = timestampVal != null ? timestampVal : System.currentTimeMillis();

            // 20260911-修复：sendMessage 事务后已通过 ImRealtimePushService 三通道推送，此处不再重复推送，避免双份消息

            String ack = objectMapper.writeValueAsString(Map.of(
                    "type", ImPushTypeConstants.ACK,
                    "msgId", cid,
                    "status", "ok",
                    "timestamp", ts
            ));
            session.sendMessage(new TextMessage(ack));

            log.debug("[WS] 私聊消息处理完成: from={}, to={}, msgId={}", userId, toUserId, cid);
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
            String replyMsgId = firstString(data, "replyMsgId", "replyCid");
            String replyContent = getString(data, "replyContent");
            if ((replyMsgId == null || replyMsgId.isBlank()) && data.get("replyInfo") instanceof Map<?, ?> replyInfo) {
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
                    groupId,
                    content,
                    contentType,
                    1,
                    replyMsgId,
                    replyContent
            );
            var result = messageService.sendMessage(command);

            String cid = result.getMsgId();
            Long timestampVal = result.getTimestamp();
            long ts = timestampVal != null ? timestampVal : System.currentTimeMillis();

            // 20260911-修复：群推送已由 sendMessage → pushWithFallback（查成员 + RealtimePush）完成，此处不再重复推送/全员广播

            String ack = objectMapper.writeValueAsString(Map.of(
                    "type", ImPushTypeConstants.ACK,
                    "msgId", cid,
                    "status", "ok",
                    "timestamp", ts
            ));
            session.sendMessage(new TextMessage(ack));

            log.debug("[WS] 群聊消息处理完成: from={}, group={}, msgId={}", userId, groupId, cid);
        } catch (Exception e) {
            log.error("[WS] 群聊消息处理失败: {}", e.getMessage());
            sendError(session, "发送失败");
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
            String fromUserId = firstString(data, "fromId", "fromUserId");
            String endMsgId = firstString(data, "endMsgId", "endCid");

            // 已读记录：endMsgId 是回执位点，代表这条消息已被 userId 阅读
            if (endMsgId != null && !endMsgId.isBlank()) {
                readRecordService.recordRead(endMsgId, userId, resolveDisplayName(userId), null);
            }

            Map<String, Object> readStateMsg = Map.ofEntries(
                    Map.entry("type", ImPushTypeConstants.MSG_STATE),
                    Map.entry("fromId", userId),
                    Map.entry("id", userId),
                    Map.entry("endMsgId", endMsgId != null ? endMsgId : ""),
                    Map.entry("toUserId", fromUserId != null ? fromUserId : "")
            );
            if (fromUserId != null && !fromUserId.isBlank()) {
                realtimePushService.pushToUser(fromUserId, readStateMsg);
            }

            log.debug("[WS] 已读回执: from={}, to={}, endMsgId={}", userId, fromUserId, endMsgId);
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
     * 处理正在输入（typing）事件
     */
    private void handleTypingMessage(String userId, Map<String, Object> data) {
        String toUserId = getString(data, "toUserId");
        if (toUserId == null || toUserId.isBlank()) {
            toUserId = firstString(data, "sessionId", "groupId");
        }
        if (toUserId == null || toUserId.isBlank()) {
            log.debug("[WS] typing 缺少 toUserId: userId={}", userId);
            return;
        }
        String sessionType = getString(data, "sessionType");
        if (sessionType == null || sessionType.isBlank()) {
            sessionType = "friend";
        }
        boolean isTyping = resolveIsTyping(data);
        if (isTyping) {
            typingService.startTyping(userId, toUserId, sessionType);
        } else {
            typingService.stopTyping(userId, toUserId, sessionType);
        }
    }

    private static boolean resolveIsTyping(Map<String, Object> data) {
        Object action = data.get("action");
        if (action != null) {
            String a = String.valueOf(action).trim().toLowerCase();
            if ("start".equals(a) || "begin".equals(a)) return true;
            if ("stop".equals(a) || "end".equals(a)) return false;
        }
        Object flag = data.get("isTyping");
        if (flag instanceof Boolean b) return b;
        if (flag != null) {
            String s = String.valueOf(flag).trim().toLowerCase();
            return "true".equals(s) || "1".equals(s) || "yes".equals(s);
        }
        return true;
    }

    /**
     * 处理心跳
     */
    private void handleHeartbeat(String userId, WebSocketSession session) {
        try {
            wsRegistry.refreshPresence(userId);
            String deviceId = extractDeviceId(session);
            if (deviceId != null) {
                devicePresenceService.refresh(userId, deviceId);
            }
            String response = objectMapper.writeValueAsString(Map.of(
                    "type", ImPushTypeConstants.HEARTBEAT,
                    "timestamp", System.currentTimeMillis()
            ));
            session.sendMessage(new TextMessage(response));
        } catch (IOException e) {
            log.warn("[WS] 心跳响应失败: userId={}", userId);
        }
    }

    private void registerDevicePresence(String userId, WebSocketSession session) {
        String deviceId = extractDeviceId(session);
        if (deviceId == null) return;
        Object typeAttr = session.getAttributes().get("deviceType");
        String deviceType = typeAttr != null ? String.valueOf(typeAttr) : "WEB";
        devicePresenceService.register(userId, deviceId, deviceType, null);
    }

    private static String extractDeviceId(WebSocketSession session) {
        if (session == null) return null;
        Object did = session.getAttributes().get("deviceId");
        if (did == null) did = session.getAttributes().get("instanceId");
        if (did == null) return null;
        String s = String.valueOf(did).trim();
        return s.isEmpty() ? null : s;
    }

    // ========== 工具方法 ==========

    /**
     * 传输错误是否属于「对端正常消失」这一类。
     *
     * 20261001-chenweihua：以异常类型为主、文案为辅。浏览器刷新或关标签页时不会发关闭帧，
     * Tomcat 读到 EOF 抛 java.io.EOFException（message 为 null），只按文案判断必然漏掉它，
     * 这正是老日志里「error=null」的来源；Connection reset 属于同类，一并收进来。
     * message 为 null 的其它异常不当作常见情况，仍要打堆栈，免得把真故障吞掉。
     */
    private static boolean isBenignTransportError(Throwable error) {
        if (error == null) return true;
        if (error instanceof EOFException || error instanceof SocketException) return true;
        String message = error.getMessage();
        if (message == null) return false;
        String text = message.toLowerCase(Locale.ROOT);
        return text.contains("connection reset")
                || text.contains("connection closed")
                || text.contains("broken pipe")
                || text.contains("socket closed")
                || text.contains("websocket session has been closed");
    }

    /** 一行描述异常：类名 + 可选 message（EOFException 这类天生没有 message） */
    private static String describeThrowable(Throwable error) {
        if (error == null) return "无异常对象";
        String message = error.getMessage();
        return message == null || message.isBlank()
                ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
    }

    /**
     * 安全发送：会话已关闭或底层写入失败时返回 false，绝不外抛。
     *
     * 20261001-chenweihua：握手成功后客户端立刻消失时，Tomcat 已关掉 socket 而 Spring 还在
     * 往下走，sendMessage 会抛 IllegalStateException。此处吞掉并交回 false，
     * 由调用方收口，避免异常冒到 ExceptionWebSocketHandlerDecorator 再刷一条 ERROR。
     */
    private boolean sendSafely(WebSocketSession session, String text) {
        try {
            if (!session.isOpen()) return false;
            session.sendMessage(new TextMessage(text));
            return true;
        } catch (Exception e) {
            log.debug("[WS] 发送失败，会话可能已断开: userId={}, err={}", extractUserId(session), e.getMessage());
            return false;
        }
    }

    /** 路径段里绝不能当作用户 ID 的保留字（无 userId 连接时曾误把 ws-im-native 当作用户） */
    private static boolean isReservedPathSegment(String part) {
        if (part == null || part.isBlank()) return true;
        String p = part.trim().toLowerCase();
        return "websocket".equals(p)
                || "ws-im-native".equals(p)
                || "ws-im".equals(p)
                || "resource".equals(p)
                || "dev-api".equals(p)
                || "api".equals(p)
                || "fe".equals(p)
                || "im".equals(p);
    }

    private String extractUserId(WebSocketSession session) {
        // 仅信任握手鉴权写入的 attributes，禁止再从 path/query 伪造身份
        Object userIdAttr = session.getAttributes().get("userId");
        if (userIdAttr != null) {
            String uid = userIdAttr.toString().trim();
            if (!uid.isEmpty() && !isReservedPathSegment(uid)) {
                return uid;
            }
        }
        return null;
    }

    private String extractToken(WebSocketSession session) {
        Object tokenAttr = session.getAttributes().get("token");
        if (tokenAttr == null) {
            return null;
        }
        String token = tokenAttr.toString().trim();
        return token.isEmpty() ? null : token;
    }

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private String firstString(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            String v = getString(map, key);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    private void sendError(WebSocketSession session, String message) {
        try {
            String error = objectMapper.writeValueAsString(Map.of(
                    "type", ImPushTypeConstants.ERROR,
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
                    "type", ImPushTypeConstants.USER_LOGIN,
                    "userId", userId,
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
