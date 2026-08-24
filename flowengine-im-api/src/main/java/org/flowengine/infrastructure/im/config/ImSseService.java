package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.event.UserOnlineStatusEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 20260321-陈伟华-SSE长连接服务
 * 20260526-陈伟华-稳定性增强：
 *   - 使用 ScheduledExecutorService 替代单线程心跳
 *   - 添加连接超时清理任务
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImSseService {

    /** 每用户最大SSE连接数 */
    private static final int MAX_CONNECTIONS_PER_USER = 3;

    /** SSE超时时间（毫秒）：30分钟 */
    private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;

    /** 心跳间隔（毫秒）：30秒 */
    private static final long HEARTBEAT_INTERVAL_MS = 30 * 1000L;

    /** 心跳超时（毫秒）：90秒无心跳则判定为断线 */
    private static final long HEARTBEAT_TIMEOUT_MS = 90 * 1000L;

    /** 用户连接映射：userId -> 连接列表 */
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<UserSseConnection>> userConnections = new ConcurrentHashMap<>();

    /** 20260807-新增：群组成员映射：groupId -> 成员 userId 列表 */
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<String>> groupMembers = new ConcurrentHashMap<>();

    /** ObjectMapper for JSON serialization */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 连接计数器 */
    private final AtomicInteger totalConnections = new AtomicInteger(0);

    /** 20260526-新增：心跳定时任务执行器（使用 ScheduledExecutorService） */
    private ScheduledExecutorService heartbeatExecutor;

    /** 20260526-新增：连接清理定时任务执行器 */
    private ScheduledExecutorService cleanupExecutor;

    /** 20260526-新增：事件发布器（用于通知 WebSocket 用户上下线） */
    private ApplicationEventPublisher eventPublisher;

    public ImSseService(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    // ========== 生命周期管理 ==========

    /**
     * 20260526-新增：初始化心跳和清理任务
     */
    @PostConstruct
    public void init() {
        // 创建心跳执行器（守护线程）
        heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "im-sse-heartbeat");
            t.setDaemon(true);
            return t;
        });

        // 启动心跳任务
        heartbeatExecutor.scheduleAtFixedRate(this::sendHeartbeat, HEARTBEAT_INTERVAL_MS, HEARTBEAT_INTERVAL_MS, TimeUnit.MILLISECONDS);
        log.info("[SSE] 心跳任务已启动，间隔: {}ms", HEARTBEAT_INTERVAL_MS);

        // 创建清理执行器（守护线程）
        cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "im-sse-cleanup");
            t.setDaemon(true);
            return t;
        });

        // 每 5 分钟清理一次超时连接
        cleanupExecutor.scheduleAtFixedRate(this::cleanupStaleConnections, 5, 5, TimeUnit.MINUTES);
        log.info("[SSE] 连接清理任务已启动，间隔: 5分钟");
    }

    /**
     * 20260526-新增：关闭执行器
     */
    @PreDestroy
    public void shutdown() {
        // 关闭心跳执行器
        if (heartbeatExecutor != null && !heartbeatExecutor.isShutdown()) {
            heartbeatExecutor.shutdown();
            try {
                if (!heartbeatExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    heartbeatExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                heartbeatExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        // 关闭清理执行器
        if (cleanupExecutor != null && !cleanupExecutor.isShutdown()) {
            cleanupExecutor.shutdown();
            try {
                if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    cleanupExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                cleanupExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        log.info("[SSE] 心跳和清理任务已关闭");
    }

    /**
     * 20260526-新增：清理超时的连接
     * 处理浏览器崩溃、网络中断等导致的僵尸连接
     * 20260526-修复：添加异常处理，防止异常传播导致清理任务终止
     */
    private void cleanupStaleConnections() {
        try {
            long now = System.currentTimeMillis();
            int cleanedCount = 0;

            for (Map.Entry<String, CopyOnWriteArrayList<UserSseConnection>> entry : userConnections.entrySet()) {
                String userId = entry.getKey();
                List<UserSseConnection> connections = entry.getValue();

                List<UserSseConnection> toRemove = new CopyOnWriteArrayList<>();
                for (UserSseConnection conn : connections) {
                    // 检查心跳超时
                    if (conn.lastHeartbeat > 0 && now - conn.lastHeartbeat > HEARTBEAT_TIMEOUT_MS) {
                        log.warn("[SSE] 清理心跳超时连接: userId={}, lastHeartbeat={}ms ago",
                                userId, now - conn.lastHeartbeat);
                        toRemove.add(conn);
                    }
                }

                // 移除超时的连接
                for (UserSseConnection conn : toRemove) {
                    connections.remove(conn);
                    totalConnections.decrementAndGet();
                    cleanedCount++;
                }

                // 如果用户没有连接了，移除用户
                if (connections.isEmpty()) {
                    userConnections.remove(userId);
                }
            }

            if (cleanedCount > 0) {
                log.info("[SSE] 清理完成: 清理超时连接={}, 活跃连接={}, 在线用户={}",
                        cleanedCount, totalConnections.get(), userConnections.size());
            }
        } catch (Exception e) {
            log.warn("[SSE] 清理连接时发生异常: {}", e.getMessage());
        }
    }

    // ========== 消息推送 ==========

    /**
     * 创建SSE连接（兼容前端 /mmLayIMData/sse/connect）
     *
     * @param sessionId 用户ID
     * @param token     鉴权token（可选）
     * @return SseEmitter
     */
    public SseEmitter createConnection(String sessionId, String token) {
        return createConnectionInternal(sessionId, token, false);
    }

    /**
     * 创建SSE连接（内部使用，可指定是否需要鉴权）
     */
    private SseEmitter createConnectionInternal(String sessionId, String token, boolean skipAuth) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId不能为空");
        }

        String userId = sessionId.trim();

        // 获取或创建用户的连接列表
        List<UserSseConnection> connections = userConnections.computeIfAbsent(
                userId, k -> new CopyOnWriteArrayList<>()
        );

        // 检查用户连接数限制
        if (connections.size() >= MAX_CONNECTIONS_PER_USER) {
            log.warn("[SSE] 用户{}连接数已达上限({})，拒绝新连接", userId, MAX_CONNECTIONS_PER_USER);
            throw new IllegalStateException("连接数已达上限");
        }

        // 创建SSE发射器
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        UserSseConnection connection = new UserSseConnection(userId, emitter);

        connections.add(connection);
        totalConnections.incrementAndGet();

        // 注册回调
        emitter.onCompletion(() -> removeConnection(userId, connection));
        emitter.onTimeout(() -> removeConnection(userId, connection));
        emitter.onError(e -> {
            log.debug("[SSE] 用户{}连接错误: {}", userId, e.getMessage());
            removeConnection(userId, connection);
        });

        // 发送欢迎消息
        try {
            sendEvent(userId, "open", Map.of(
                    "type", "open",
                    "userId", userId,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (Exception e) {
            log.warn("[SSE] 发送欢迎消息失败: {}", e.getMessage());
        }

        // 20260526-新增：发送所有在线用户列表给新连接用户
        sendOnlineUsersList(userId);

        // 20260526-新增：通知其他用户该用户已上线
        broadcastUserOnlineStatus(userId, "online");

        log.info("[SSE] 用户{}创建连接，当前连接数: {}, 总连接数: {}",
                userId, connections.size(), totalConnections.get());

        return emitter;
    }

    /**
     * 20260526-新增：发送所有在线用户列表给指定用户
     */
    private void sendOnlineUsersList(String userId) {
        try {
            // 20260526-修复：先给自己发送上线消息（让用户自己的会话显示为在线）
            sendEvent(userId, "user_login", Map.of(
                    "type", "user_login",
                    "userid", userId,
                    "content", "online"
            ));

            List<String> onlineUsers = getOnlineUsers();
            for (String onlineUserId : onlineUsers) {
                if (!onlineUserId.equals(userId)) {
                    sendEvent(userId, "user_login", Map.of(
                            "type", "user_login",
                            "userid", onlineUserId,
                            "content", "online"
                    ));
                }
            }
            log.debug("[SSE] 向用户{}发送在线用户列表，共{}个用户", userId, onlineUsers.size());
        } catch (Exception e) {
            log.warn("[SSE] 发送在线用户列表失败: {}", e.getMessage());
        }
    }

    /**
     * 20260526-新增：广播用户上下线状态给所有用户（除自己外）
     * 同时发布事件通知 WebSocket 用户
     */
    private void broadcastUserOnlineStatus(String userId, String status) {
        try {
            Map<String, Object> msg = Map.of(
                    "type", "user_login",
                    "userid", userId,
                    "content", status
            );
            // 遍历所有在线用户，发送消息（除自己外）
            for (Map.Entry<String, CopyOnWriteArrayList<UserSseConnection>> entry : userConnections.entrySet()) {
                String targetUserId = entry.getKey();
                if (targetUserId.equals(userId)) continue; // 不发给自己

                List<UserSseConnection> connections = entry.getValue();
                for (UserSseConnection conn : connections) {
                    try {
                        // 不设置事件名称，让前端 onmessage 能接收到
                        conn.emitter.send(SseEmitter.event()
                                .data(objectMapper.writeValueAsString(msg)));
                    } catch (IOException e) {
                        log.debug("[SSE] 通知用户{}在线状态失败: {}", targetUserId, e.getMessage());
                        removeConnection(targetUserId, conn);
                    }
                }
            }
            // 20260526-新增：发布事件通知 WebSocket 用户
            if (eventPublisher != null) {
                eventPublisher.publishEvent(new UserOnlineStatusEvent(userId, status));
                log.debug("[SSE] 已发布 UserOnlineStatusEvent: userId={}, status={}", userId, status);
            }
            log.debug("[SSE] 广播用户{}状态为{}完成", userId, status);
        } catch (Exception e) {
            log.warn("[SSE] 广播用户状态失败: {}", e.getMessage());
        }
    }

    /**
     * 移除连接
     *
     * 20260526-修复：捕获所有异常，防止异常传播到 Tomcat 线程池
     * 20260526-新增：移除连接后广播用户下线状态
     */
    private void removeConnection(String userId, UserSseConnection connection) {
        try {
            List<UserSseConnection> connections = userConnections.get(userId);
            if (connections != null) {
                connections.remove(connection);
                totalConnections.decrementAndGet();
                if (connections.isEmpty()) {
                    userConnections.remove(userId);
                    // 用户所有连接都已断开，广播下线状态
                    broadcastUserOnlineStatus(userId, "offline");
                }
                log.info("[SSE] 用户{}断开连接，剩余连接数: {}, 总连接数: {}",
                        userId, connections.size(), totalConnections.get());
            }
        } catch (Exception e) {
            log.debug("[SSE] 移除连接时发生异常: userId={}, error={}", userId, e.getMessage());
        }
    }

    // ========== 消息推送 ==========

    /**
     * 推送私聊消息（type=friend）
     * 对齐前端 WebSocket handleMessage 中 friend 消息格式
     */
    public void pushFriendMessage(Long fromId, String fromUsername, String fromAvatar,
                                  String toUserId, String content, String contentType,
                                  String cid, Long timestamp) {
        Map<String, Object> msg = Map.ofEntries(
                Map.entry("type", "friend"),
                Map.entry("id", toUserId),
                Map.entry("cid", cid),
                Map.entry("fromid", String.valueOf(fromId)),
                Map.entry("username", fromUsername),
                Map.entry("avatar", fromAvatar != null ? fromAvatar : ""),
                Map.entry("content", content),
                Map.entry("contentType", contentType),
                Map.entry("timestamp", timestamp)
        );
        pushMessage(toUserId, msg);
    }

    /**
     * 推送群聊消息（type=group）
     */
    public void pushGroupMessage(String groupId, Long fromId, String fromUsername,
                                String fromAvatar, String content, String contentType,
                                String cid, Long timestamp) {
        Map<String, Object> msg = Map.ofEntries(
                Map.entry("type", "group"),
                Map.entry("id", groupId),
                Map.entry("cid", cid),
                Map.entry("fromid", String.valueOf(fromId)),
                Map.entry("username", fromUsername),
                Map.entry("avatar", fromAvatar != null ? fromAvatar : ""),
                Map.entry("content", content),
                Map.entry("contentType", contentType),
                Map.entry("timestamp", timestamp)
        );
        // 推送给群的所有在线成员
        broadcastGroupMessage(groupId, msg);
    }

    /**
     * 推送用户上下线状态（type=user_login）
     * 20260526-新增：发布事件通知 WebSocket 用户
     */
    public void pushUserOnlineStatus(String userId, String status) {
        Map<String, Object> msg = Map.of(
                "type", "user_login",
                "userid", userId,
                "content", status
        );
        // 广播给所有 SSE 在线用户
        broadcast("user_login", msg);
        // 20260526-新增：发布事件通知 WebSocket 用户
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new UserOnlineStatusEvent(userId, status));
            log.debug("[SSE] pushUserOnlineStatus 已发布 UserOnlineStatusEvent: userId={}, status={}", userId, status);
        }
    }

    /**
     * 推送消息已读状态（type=msg_state）
     */
    public void pushMsgReadState(String toUserId, String fromUserId, String endCid) {
        Map<String, Object> msg = Map.ofEntries(
                Map.entry("type", "msg_state"),
                Map.entry("fromid", fromUserId),
                Map.entry("id", fromUserId),
                Map.entry("end_cid", endCid),
                Map.entry("touserid", toUserId)
        );
        pushMessage(toUserId, msg);
    }

    /**
     * 推送连接异常（type=occupy_user）
     */
    public void pushOccupyUser(String userId) {
        Map<String, Object> msg = Map.of(
                "type", "occupy_user",
                "content", "消息发送异常，连接已断开"
        );
        pushMessage(userId, msg);
    }

    /**
     * 通用消息推送（推送给指定用户的所有连接）
     * 20260526-修复：增强异常处理，防止 IOException 传播
     */
    public void pushMessage(String userId, Map<String, Object> message) {
        List<UserSseConnection> connections = userConnections.get(userId);
        if (connections == null || connections.isEmpty()) {
            log.debug("[SSE] 用户{}无在线连接，消息已丢弃", userId);
            return;
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            log.error("[SSE] 序列化消息失败: {}", e.getMessage());
            return;
        }

        String eventName = message.getOrDefault("type", "message").toString();
        for (UserSseConnection conn : connections) {
            try {
                // 不设置事件名称，让前端 onmessage 能接收到
                conn.emitter.send(SseEmitter.event().data(json));
                log.debug("[SSE] 推送消息到用户{}: type={}", userId, message.get("type"));
            } catch (IOException e) {
                // 客户端已断开，移除连接（这是正常的网络行为）
                log.debug("[SSE] 用户{}连接已断开，移除连接: {}", userId, e.getMessage());
                removeConnection(userId, conn);
            } catch (Exception e) {
                log.debug("[SSE] 推送消息异常: userId={}, error={}", userId, e.getMessage());
            }
        }
    }

    /**
     * 推送消息给指定连接的指定事件
     * 20260526-修复：去掉事件名称让前端 onmessage 能接收
     */
    public void pushMessage(String userId, String event, Object data) {
        List<UserSseConnection> connections = userConnections.get(userId);
        if (connections == null || connections.isEmpty()) {
            return;
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            log.error("[SSE] 序列化消息失败: {}", e.getMessage());
            return;
        }

        for (UserSseConnection conn : connections) {
            try {
                // 不设置事件名称，让前端 onmessage 能接收到
                conn.emitter.send(SseEmitter.event().data(json));
            } catch (IOException e) {
                removeConnection(userId, conn);
            }
        }
    }

    /**
     * 发送指定事件给用户（通用）
     * 20260526-修复：增强异常处理，去掉事件名称让前端 onmessage 能接收
     */
    public void sendEvent(String userId, String eventName, Object data) {
        List<UserSseConnection> connections = userConnections.get(userId);
        if (connections == null) return;

        String json;
        try {
            json = objectMapper.writeValueAsString(data);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            log.error("[SSE] 序列化事件数据失败: {}", e.getMessage());
            return;
        }
        for (UserSseConnection conn : connections) {
            try {
                // 不设置事件名称，让前端 onmessage 能接收到
                conn.emitter.send(SseEmitter.event().data(json));
            } catch (IOException e) {
                log.debug("[SSE] 用户{}连接已断开: {}", userId, e.getMessage());
                removeConnection(userId, conn);
            } catch (Exception e) {
                log.debug("[SSE] 发送事件异常: userId={}, error={}", userId, e.getMessage());
            }
        }
    }

    /**
     * 广播消息给所有在线用户
     * 20260526-修复：去掉事件名称让前端 onmessage 能接收
     */
    public void broadcast(String eventName, Map<String, Object> message) {
        String json;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            log.error("[SSE] 序列化广播消息失败: {}", e.getMessage());
            return;
        }
        userConnections.forEach((userId, connections) -> {
            for (UserSseConnection conn : connections) {
                try {
                    // 不设置事件名称，让前端 onmessage 能接收到
                    conn.emitter.send(SseEmitter.event().data(json));
                } catch (IOException e) {
                    log.debug("[SSE] 用户{}连接已断开: {}", userId, e.getMessage());
                    removeConnection(userId, conn);
                } catch (Exception e) {
                    log.debug("[SSE] 广播消息异常: userId={}, error={}", userId, e.getMessage());
                }
            }
        });
        log.debug("[SSE] 广播消息: event={}", eventName);
    }

    /**
     * 广播群组消息（只推送给群成员）
     * 20260807-修复：真正只推送给群成员
     */
    public void broadcastGroupMessage(String groupId, Map<String, Object> message) {
        String eventName = message.getOrDefault("type", "message").toString();
        String json;
        try {
            json = objectMapper.writeValueAsString(message);
        } catch (Exception e) {
            log.error("[SSE] 群组消息序列化失败: groupId={}, error={}", groupId, e.getMessage());
            return;
        }

        // 获取群成员列表
        List<String> members = groupMembers.get(groupId);
        if (members == null || members.isEmpty()) {
            log.debug("[SSE] 群组无成员或成员列表未初始化: groupId={}", groupId);
            // 降级：广播给所有人
            broadcast(eventName, message);
            return;
        }

        int pushedCount = 0;
        for (String memberId : members) {
            List<UserSseConnection> connections = userConnections.get(memberId);
            if (connections == null || connections.isEmpty()) {
                continue; // 成员不在线，跳过
            }

            for (UserSseConnection conn : connections) {
                try {
                    conn.emitter.send(SseEmitter.event().data(json));
                    pushedCount++;
                } catch (IOException e) {
                    log.debug("[SSE] 群组成员{}连接已断开: {}", memberId, e.getMessage());
                    removeConnection(memberId, conn);
                } catch (Exception e) {
                    log.debug("[SSE] 推送群消息异常: memberId={}, error={}", memberId, e.getMessage());
                }
            }
        }

        log.debug("[SSE] 群组消息已推送: groupId={}, memberCount={}, pushedCount={}",
                groupId, members.size(), pushedCount);
    }

    /**
     * 20260807-新增：添加用户到群组
     */
    public void addUserToGroup(String groupId, String userId) {
        groupMembers.computeIfAbsent(groupId, k -> new CopyOnWriteArrayList<>())
                    .addIfAbsent(userId);
        log.debug("[SSE] 用户已加入群组: groupId={}, userId={}", groupId, userId);
    }

    /**
     * 20260807-新增：从群组移除用户
     */
    public void removeUserFromGroup(String groupId, String userId) {
        List<String> members = groupMembers.get(groupId);
        if (members != null) {
            members.remove(userId);
            log.debug("[SSE] 用户已离开群组: groupId={}, userId={}", groupId, userId);
        }
    }

    /**
     * 20260807-新增：同步群组成员（从数据库加载）
     * @param groupId 群组ID
     * @param memberIds 成员ID列表
     */
    public void syncGroupMembers(String groupId, List<String> memberIds) {
        CopyOnWriteArrayList<String> members = new CopyOnWriteArrayList<>(memberIds);
        groupMembers.put(groupId, members);
        log.info("[SSE] 群组成员已同步: groupId={}, memberCount={}", groupId, memberIds.size());
    }

    /**
     * 20260807-新增：获取群组成员数（在线）
     */
    public int getOnlineGroupMemberCount(String groupId) {
        List<String> members = groupMembers.get(groupId);
        if (members == null) return 0;
        return (int) members.stream()
                .filter(this::isUserOnline)
                .count();
    }

    // ========== 连接查询 ==========

    /**
     * 检查用户是否在线
     */
    public boolean isUserOnline(String userId) {
        List<UserSseConnection> connections = userConnections.get(userId);
        return connections != null && !connections.isEmpty();
    }

    /**
     * 获取所有在线用户列表
     */
    public List<String> getOnlineUsers() {
        return new
            ArrayList<>(userConnections.keySet());
    }

    /**
     * 获取用户连接数
     */
    public int getUserConnectionCount(String userId) {
        List<UserSseConnection> connections = userConnections.get(userId);
        return connections != null ? connections.size() : 0;
    }

    /**
     * 强制断开用户的所有连接
     */
    public void disconnectUser(String userId) {
        List<UserSseConnection> connections = userConnections.remove(userId);
        if (connections != null) {
            for (UserSseConnection conn : connections) {
                try {
                    conn.emitter.complete();
                } catch (Exception e) {
                    // ignore
                }
            }
            totalConnections.addAndGet(-connections.size());
            log.info("[SSE] 强制断开用户{}的所有连接，数量: {}", userId, connections.size());
        }
    }

    // ========== 统计信息 ==========

    /**
     * 获取SSE统计信息
     */
    public Map<String, Object> getStats() {
        return Map.of(
                "activeConnections", totalConnections.get(),
                "onlineUsers", userConnections.size(),
                "maxConnections", 10000,
                "maxPerUser", MAX_CONNECTIONS_PER_USER
        );
    }

    /**
     * 获取详细统计
     */
    public Map<String, Object> getDetailedStats() {
        return Map.of(
                "activeConnections", totalConnections.get(),
                "onlineUsers", userConnections.size(),
                "maxConnections", 10000,
                "maxPerUser", MAX_CONNECTIONS_PER_USER,
                "userDistribution", getUserDistribution()
        );
    }

    private Map<String, Integer> getUserDistribution() {
        Map<String, Integer> dist = new ConcurrentHashMap<>();
        userConnections.forEach((userId, conns) -> dist.put(userId, conns.size()));
        return dist;
    }

    // ========== 心跳机制（由 ScheduledExecutorService 驱动）==========

    /**
     * 发送心跳（由定时任务调用）
     * 20260526-修复：添加异常处理，防止 IOException 传播
     */
    private void sendHeartbeat() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, CopyOnWriteArrayList<UserSseConnection>> entry : userConnections.entrySet()) {
            String userId = entry.getKey();
            List<UserSseConnection> connections = entry.getValue();

            for (UserSseConnection conn : connections) {
                try {
                    // 检查上次心跳超时
                    if (conn.lastHeartbeat > 0 && now - conn.lastHeartbeat > HEARTBEAT_TIMEOUT_MS) {
                        log.warn("[SSE] 用户{}连接心跳超时，断开连接", userId);
                        try {
                            conn.emitter.complete();
                        } catch (Exception ignored) {}
                        removeConnection(userId, conn);
                        continue;
                    }

                    // 发送心跳
                    conn.emitter.send(SseEmitter.event()
                            .name("heartbeat")
                            .data("{\"type\":\"heartbeat\",\"timestamp\":" + now + "}"));
                    conn.lastHeartbeat = now;
                } catch (IOException e) {
                    // 客户端已断开，移除连接（这是正常的网络行为）
                    log.debug("[SSE] 用户{}连接已断开: {}", userId, e.getMessage());
                    removeConnection(userId, conn);
                } catch (Exception e) {
                    log.debug("[SSE] 心跳发送异常: userId={}, error={}", userId, e.getMessage());
                }
            }
        }
    }

    // ========== 内部类 ==========

    /**
     * 用户SSE连接封装
     */
    private static class UserSseConnection {
        final String userId;
        final SseEmitter emitter;
        volatile long lastHeartbeat = System.currentTimeMillis();

        UserSseConnection(String userId, SseEmitter emitter) {
            this.userId = userId;
            this.emitter = emitter;
        }
    }
}
