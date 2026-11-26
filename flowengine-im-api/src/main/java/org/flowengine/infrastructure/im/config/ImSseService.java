package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.infrastructure.im.event.UserOnlineStatusEvent;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * IM 自研 SSE 长连接服务（唯一热路径）。
 * 与 {@code flowengine-common-sse} 无关；im-api 已移除对该模块的依赖，避免双栈空推。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImSseService {

    /** 20260908-优化：SSE超时时间（毫秒）：60分钟（支持长时间连接） */
    private static final long SSE_TIMEOUT_MS = 60 * 60 * 1000L;

    /** 20260908-优化：心跳间隔（毫秒）：20秒（更频繁的心跳，更快检测断线） */
    private static final long HEARTBEAT_INTERVAL_MS = 20 * 1000L;

    /** 20260908-优化：心跳超时（毫秒）：60秒无心跳则判定为断线 */
    private static final long HEARTBEAT_TIMEOUT_MS = 60 * 1000L;

    /** 20260908-新增：动态配置服务 */
    private final ImDynamicConfigService dynamicConfigService;

    /** 20260911-新增：多实例 presence */
    private final ImClusterPushBridge clusterPushBridge;
    /** 延迟取 WS 注册表，避免与 Registry→Sse 形成构造环 */
    private final ObjectProvider<ImWebSocketSessionRegistry> wsRegistryProvider;

    /** 上线列表单次推送上限，避免 O(在线数) 打爆新连接 */
    private static final int MAX_ONLINE_LIST_PUSH = 200;

    /** 20260908-优化：用户连接映射：userId -> 连接列表（使用ConcurrentLinkedQueue，写多读少场景性能更好） */
    private final ConcurrentHashMap<String, ConcurrentLinkedQueue<UserSseConnection>> userConnections = new ConcurrentHashMap<>();

    /** 20260908-优化：群组成员映射：groupId -> 成员 userId 列表（使用ConcurrentLinkedQueue） */
    private final ConcurrentHashMap<String, ConcurrentLinkedQueue<String>> groupMembers = new ConcurrentHashMap<>();

    /** ObjectMapper for JSON serialization */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 连接计数器 */
    private final AtomicInteger totalConnections = new AtomicInteger(0);

    /** 20260526-新增：心跳定时任务执行器（使用 ScheduledExecutorService） */
    private ScheduledExecutorService heartbeatExecutor;

    /** 20260526-新增：连接清理定时任务执行器 */
    private ScheduledExecutorService cleanupExecutor;

    /** 20260908-优化：异步发送执行器，避免阻塞主线程 */
    private ScheduledExecutorService asyncSendExecutor;

    /** 20260526-新增：事件发布器（用于通知 WebSocket 用户上下线） */
    private ApplicationEventPublisher eventPublisher;

    public ImSseService(ApplicationEventPublisher eventPublisher,
                        ImDynamicConfigService dynamicConfigService,
                        ImClusterPushBridge clusterPushBridge,
                        ObjectProvider<ImWebSocketSessionRegistry> wsRegistryProvider) {
        this.eventPublisher = eventPublisher;
        this.dynamicConfigService = dynamicConfigService;
        this.clusterPushBridge = clusterPushBridge;
        this.wsRegistryProvider = wsRegistryProvider;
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

        // 20260908-优化：创建异步发送执行器（使用动态配置）
        int asyncSendThreads = dynamicConfigService.getCurrentConfig().getSseAsyncSendThreads();
        asyncSendExecutor = Executors.newScheduledThreadPool(asyncSendThreads, r -> {
            Thread t = new Thread(r, "im-sse-async-send");
            t.setDaemon(true);
            return t;
        });
        log.info("[SSE] 异步发送执行器已启动，线程数: {}", asyncSendThreads);

        // G2-42 新增：注册集群群成员同步回调（跨实例收敛 SSE 群广播白名单）
        clusterPushBridge.setGroupSyncHandler((groupId, memberIds) -> {
            try {
                if (groupId == null || groupId.isBlank()) return;
                syncGroupMembers(groupId, memberIds == null ? List.of() : memberIds);
            } catch (Exception e) {
                log.warn("[SSE] 集群群成员同步落缓存失败: groupId={}, err={}", groupId, e.getMessage());
            }
        });
        log.info("[SSE] 集群群成员同步回调已注册 (G2-42)");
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

        // 20260908-优化：关闭异步发送执行器
        if (asyncSendExecutor != null && !asyncSendExecutor.isShutdown()) {
            asyncSendExecutor.shutdown();
            try {
                if (!asyncSendExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    asyncSendExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                asyncSendExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        log.info("[SSE] 心跳、清理和异步发送任务已关闭");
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

            for (Map.Entry<String, ConcurrentLinkedQueue<UserSseConnection>> entry : userConnections.entrySet()) {
                String userId = entry.getKey();
                ConcurrentLinkedQueue<UserSseConnection> connections = entry.getValue();

                List<UserSseConnection> toRemove = new ArrayList<>();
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
     * <p>
     * 20260912-P0：必须带有效 token；userId 以 token 解析结果为准，禁止客户端自报 sessionId 冒充。
     *
     * @param sessionId  客户端声称的用户ID（仅与 token 做一致性校验）
     * @param token      Sa-Token
     * @param instanceId 客户端 Tab 实例ID（与 WS 握手同源，可为 null）；
     *                   非空时先挤掉同实例的旧连接，防止刷新/断线遗留的僵尸连接占满上限
     * @return SseEmitter
     */
    public SseEmitter createConnection(String sessionId, String token, String instanceId) {
        return createConnectionInternal(sessionId, token, false, instanceId);
    }

    /**
     * 创建SSE连接（内部使用，可指定是否跳过鉴权——仅服务端内部调用）
     */
    private SseEmitter createConnectionInternal(String sessionId, String token, boolean skipAuth, String instanceId) {
        String userId;
        if (skipAuth) {
            if (sessionId == null || sessionId.isBlank()) {
                throw new IllegalArgumentException("sessionId不能为空");
            }
            userId = sessionId.trim();
        } else {
            if (token == null || token.isBlank()) {
                throw new IllegalArgumentException("缺少鉴权 token");
            }
            userId = ImSaTokenBinder.authenticate(token, sessionId);
            if (userId == null || userId.isBlank()) {
                throw new IllegalArgumentException("SSE 鉴权失败");
            }
        }

        // 获取或创建用户的连接列表
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.computeIfAbsent(
                userId, k -> new ConcurrentLinkedQueue<>()
        );

        // 20261122-chenweihua：限额检查前先挤掉同 Tab 实例的旧连接。
        // 页面刷新/切换传输策略时浏览器侧 EventSource 已关闭，但 dev 代理未必把断开
        // 传给后端，旧连接的心跳写入仍"成功"（lastHeartbeat 持续刷新），清理任务永远
        // 轮不到它，僵尸越攒越多，同一用户的新连接最终被上限拒绝（429）。
        // 同 Tab 的 instanceId 存在 sessionStorage、刷新不变，据此精确顶掉本 Tab 旧连接；
        // 先从队列移除再 complete()，onCompletion 回调里的 removeConnection 因移除失败
        // 而幂等跳过，不会重复扣减计数、也不会广播一次多余的下线。
        if (instanceId != null && !instanceId.isBlank()) {
            for (UserSseConnection old : connections) {
                if (instanceId.equals(old.instanceId) && connections.remove(old)) {
                    totalConnections.decrementAndGet();
                    try {
                        old.emitter.complete();
                    } catch (Exception ignored) {
                        // 旧连接可能早已失效，complete 失败不影响新连接建立
                    }
                }
            }
        }

        // 检查用户连接数限制（使用动态配置）
        int maxConnectionsPerUser = dynamicConfigService.getCurrentConfig().getMaxSseConnectionsPerUser();
        if (connections.size() >= maxConnectionsPerUser) {
            log.warn("[SSE] 用户{}连接数已达上限({})，拒绝新连接", userId, maxConnectionsPerUser);
            throw new IllegalStateException("连接数已达上限");
        }

        // 创建SSE发射器
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        UserSseConnection connection = new UserSseConnection(userId, emitter, instanceId);

        connections.add(connection);
        totalConnections.incrementAndGet();
        clusterPushBridge.markOnline(userId);

        // 注册回调
        emitter.onCompletion(() -> removeConnection(userId, connection));
        emitter.onTimeout(() -> {
            removeConnection(userId, connection);
            // 20261017-chenweihua：超时后必须显式 complete。
            // 背景：SSE_TIMEOUT_MS 是 1 小时，到点后 Spring 的
            // TimeoutDeferredResultProcessingInterceptor 会检查「异步结果是否已设置」，
            // 没设置就把 AsyncRequestTimeoutException 设为错误结果。该异常无人处理，
            // 一路冒到 ApplicationGlobalExceptionHandler 被打成 ERROR 全栈 ——
            // 而这根本不是错误，只是长连接正常到期、客户端该重连了。
            // 线上表现是 sys-error.log 被这类堆栈刷满，真实故障反而被淹没。
            // 显式 complete 等于告诉框架「这个异步请求我已经处理完了」，异常就不会产生。
            emitter.complete();
        });
        emitter.onError(e -> {
            log.debug("[SSE] 用户{}连接错误: {}", userId, e.getMessage());
            removeConnection(userId, connection);
        });

        // 发送欢迎消息
        try {
            sendEvent(userId, ImPushTypeConstants.OPEN, Map.of(
                    "type", ImPushTypeConstants.OPEN,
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
            sendEvent(userId, ImPushTypeConstants.USER_LOGIN, Map.of(
                    "type", ImPushTypeConstants.USER_LOGIN,
                    "userId", userId,
                    "content", "online"
            ));

            List<String> onlineUsers = getOnlineUsers();
            int pushed = 0;
            for (String onlineUserId : onlineUsers) {
                if (onlineUserId.equals(userId)) continue;
                if (pushed >= MAX_ONLINE_LIST_PUSH) {
                    log.info("[SSE] 在线列表截断至 {} 条（本机在线 {}）", MAX_ONLINE_LIST_PUSH, onlineUsers.size());
                    break;
                }
                sendEvent(userId, ImPushTypeConstants.USER_LOGIN, Map.of(
                        "type", ImPushTypeConstants.USER_LOGIN,
                        "userId", onlineUserId,
                        "content", "online"
                ));
                pushed++;
            }
            log.debug("[SSE] 向用户{}发送在线用户列表，共{}个用户", userId, pushed);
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
                    "type", ImPushTypeConstants.USER_LOGIN,
                    "userId", userId,
                    "content", status
            );
            int notified = 0;
            for (Map.Entry<String, ConcurrentLinkedQueue<UserSseConnection>> entry : userConnections.entrySet()) {
                String targetUserId = entry.getKey();
                if (targetUserId.equals(userId)) continue;
                if (notified >= MAX_ONLINE_LIST_PUSH) {
                    log.info("[SSE] 上下线广播截断至 {} 人（本机在线 {}）", MAX_ONLINE_LIST_PUSH, userConnections.size());
                    break;
                }

                ConcurrentLinkedQueue<UserSseConnection> connections = entry.getValue();
                for (UserSseConnection conn : connections) {
                    try {
                        conn.emitter.send(SseEmitter.event()
                                .data(objectMapper.writeValueAsString(msg)));
                    } catch (IOException e) {
                        log.debug("[SSE] 通知用户{}在线状态失败: {}", targetUserId, e.getMessage());
                        removeConnection(targetUserId, conn);
                    }
                }
                notified++;
            }
            if (eventPublisher != null) {
                eventPublisher.publishEvent(new UserOnlineStatusEvent(userId, status));
                log.debug("[SSE] 已发布 UserOnlineStatusEvent: userId={}, status={}", userId, status);
            }
            log.debug("[SSE] 广播用户{}状态为{}完成, notified={}", userId, status, notified);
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
            ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(userId);
            // 20261122-chenweihua：移除失败（已被同 Tab 挤掉/清理任务移除）时直接返回，
            // 保证幂等——原实现无条件扣减计数，重复回调会把 totalConnections 扣成负数。
            if (connections != null && connections.remove(connection)) {
                totalConnections.decrementAndGet();
                // 20261127-chenweihua：摘除注册后必须显式 complete 结束异步请求。
                // 客户端断开时心跳/推送写失败只走到这里摘注册，emitter 在容器视角仍"打开"，
                // Tomcat 随后经 AsyncListener.onError 进入 ERROR dispatch，StandardHostValve
                // 会把 status<400 强制置 500（setAppCommitted(false) 使其对已提交响应也生效），
                // 访问日志于是把每条「客户端断开」的 SSE 都记成 500。先 complete() 让请求以
                // COMPLETE 正常收尾（200）；若容器已先一步报错，complete 抛异常在此吞掉即可。
                // 从 onCompletion/onTimeout 回调进来时 complete 是幂等空操作，不会重复扣计数。
                try {
                    connection.emitter.complete();
                } catch (Exception ignored) {
                    // 容器已完成或已报错，无需再 complete
                }
                if (connections.isEmpty()) {
                    userConnections.remove(userId);
                    if (!isWsOnline(userId)) {
                        clusterPushBridge.markOffline(userId);
                    }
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
                Map.entry("type", ImPushTypeConstants.FRIEND),
                Map.entry("id", toUserId),
                Map.entry("msgId", cid),
                Map.entry("fromId", String.valueOf(fromId)),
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
                Map.entry("type", ImPushTypeConstants.GROUP),
                Map.entry("id", groupId),
                Map.entry("msgId", cid),
                Map.entry("fromId", String.valueOf(fromId)),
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
                "type", ImPushTypeConstants.USER_LOGIN,
                "userId", userId,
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
                Map.entry("type", ImPushTypeConstants.MSG_STATE),
                Map.entry("fromId", fromUserId),
                Map.entry("id", fromUserId),
                Map.entry("endMsgId", endCid),
                Map.entry("toUserId", toUserId)
        );
        pushMessage(toUserId, msg);
    }

    /**
     * 推送连接异常（type=occupy_user）
     */
    public void pushOccupyUser(String userId) {
        Map<String, Object> msg = Map.of(
                "type", ImPushTypeConstants.OCCUPY_USER,
                "content", "消息发送异常，连接已断开"
        );
        pushMessage(userId, msg);
    }

    /**
     * 通用消息推送（推送给指定用户的所有连接）
     * 20260526-修复：增强异常处理，防止 IOException 传播
     * 20260908-优化：改为异步发送，避免阻塞主线程
     */
    public void pushMessage(String userId, Map<String, Object> message) {
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(userId);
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
            // 20260908-优化：异步发送，避免阻塞
            asyncSendExecutor.submit(() -> {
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
            });
        }
    }

    /**
     * 推送消息给指定连接的指定事件
     * 20260526-修复：去掉事件名称让前端 onmessage 能接收
     */
    public void pushMessage(String userId, String event, Object data) {
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(userId);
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
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(userId);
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
        ConcurrentLinkedQueue<String> members = groupMembers.get(groupId);
        if (members == null || members.isEmpty()) {
            // 20260911-修复：成员表空时禁止全员广播（隐私泄漏）；应由调用方先 syncGroupMembers 或改走查库推送
            log.warn("[SSE] 群组无成员或成员列表未初始化，丢弃群广播以防泄漏: groupId={}, type={}",
                    groupId, eventName);
            return;
        }

        int pushedCount = 0;
        for (String memberId : members) {
            ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(memberId);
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
        ConcurrentLinkedQueue<String> members = groupMembers.computeIfAbsent(groupId, k -> new ConcurrentLinkedQueue<>());
        if (!members.contains(userId)) {
            members.add(userId);
        }
        log.debug("[SSE] 用户已加入群组: groupId={}, userId={}", groupId, userId);
    }

    /**
     * 20260807-新增：从群组移除用户
     */
    public void removeUserFromGroup(String groupId, String userId) {
        ConcurrentLinkedQueue<String> members = groupMembers.get(groupId);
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
        ConcurrentLinkedQueue<String> members = new ConcurrentLinkedQueue<>(memberIds);
        groupMembers.put(groupId, members);
        log.info("[SSE] 群组成员已同步: groupId={}, memberCount={}", groupId, memberIds.size());
    }

    /**
     * 20260807-新增：获取群组成员数（在线）
     */
    public int getOnlineGroupMemberCount(String groupId) {
        ConcurrentLinkedQueue<String> members = groupMembers.get(groupId);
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
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(userId);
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
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.get(userId);
        return connections != null ? connections.size() : 0;
    }

    /**
     * 强制断开用户的所有连接
     */
    public void disconnectUser(String userId) {
        ConcurrentLinkedQueue<UserSseConnection> connections = userConnections.remove(userId);
        if (connections != null) {
            for (UserSseConnection conn : connections) {
                try {
                    conn.emitter.complete();
                } catch (Exception e) {
                    // ignore
                }
            }
            totalConnections.addAndGet(-connections.size());
            if (!isWsOnline(userId)) {
                clusterPushBridge.markOffline(userId);
            }
            log.info("[SSE] 强制断开用户{}的所有连接，数量: {}", userId, connections.size());
        }
    }

    private boolean isWsOnline(String userId) {
        ImWebSocketSessionRegistry registry = wsRegistryProvider.getIfAvailable();
        return registry != null && registry.isOnline(userId);
    }

    // ========== 统计信息 ==========

    /**
     * 获取SSE统计信息
     */
    public Map<String, Object> getStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return Map.of(
                "activeConnections", totalConnections.get(),
                "onlineUsers", userConnections.size(),
                "maxConnections", config.getMaxSseConnections(),
                "maxPerUser", config.getMaxSseConnectionsPerUser(),
                "currentScale", dynamicConfigService.getCurrentScale().name()
        );
    }

    /**
     * 获取详细统计
     */
    public Map<String, Object> getDetailedStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return Map.of(
                "activeConnections", totalConnections.get(),
                "onlineUsers", userConnections.size(),
                "maxConnections", config.getMaxSseConnections(),
                "maxPerUser", config.getMaxSseConnectionsPerUser(),
                "userDistribution", getUserDistribution(),
                "currentScale", dynamicConfigService.getCurrentScale().name()
        );
    }

    /**
     * 20260908-新增：响应动态配置变更
     */
    public void onDynamicConfigChanged() {
        ImDynamicConfigService.DynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[SSE] 响应动态配置变更: 新配置={}", newConfig);

        // 重新调整异步发送执行器线程数（如果需要）
        int currentThreads = asyncSendExecutor.isShutdown() ? 0 : 
            (asyncSendExecutor instanceof java.util.concurrent.ScheduledThreadPoolExecutor ? 
                ((java.util.concurrent.ScheduledThreadPoolExecutor) asyncSendExecutor).getCorePoolSize() : 10);
        int targetThreads = newConfig.getSseAsyncSendThreads();

        if (currentThreads != targetThreads) {
            log.info("[SSE] 异步发送执行器线程数调整: {} -> {}", currentThreads, targetThreads);
            // 注意：实际生产环境可能需要更复杂的线程池动态调整逻辑
            // 这里仅记录日志，实际调整需要关闭现有线程池并重新创建
        }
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
        for (Map.Entry<String, ConcurrentLinkedQueue<UserSseConnection>> entry : userConnections.entrySet()) {
            String userId = entry.getKey();
            ConcurrentLinkedQueue<UserSseConnection> connections = entry.getValue();
            boolean refreshed = false;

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
                    if (!refreshed) {
                        clusterPushBridge.refreshPresence(userId);
                        refreshed = true;
                    }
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
        /** 客户端 Tab 实例ID（可为 null）：同实例新连接建立时据此挤掉旧连接 */
        final String instanceId;
        volatile long lastHeartbeat = System.currentTimeMillis();

        UserSseConnection(String userId, SseEmitter emitter, String instanceId) {
            this.userId = userId;
            this.emitter = emitter;
            this.instanceId = instanceId;
        }
    }
}
