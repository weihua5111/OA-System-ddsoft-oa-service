package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 20260902-新增：WebSocket 会话注册表。
 * <p>
 * 20260911-修复：去掉「每用户一个 SingleThreadExecutor」，改为共享有界发送池 +
 * 按 userId 串行锁，避免连接抖动时线程爆炸。
 */
@Slf4j
@Component
public class ImWebSocketSessionRegistry {

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    /** 同一用户的发送串行化（WebSocketSession 非线程安全） */
    private final ConcurrentHashMap<String, Object> userSendLocks = new ConcurrentHashMap<>();

    private final ImDynamicConfigService dynamicConfigService;
    private final ImClusterPushBridge clusterPushBridge;
    private final ImSseService sseService;

    private final AtomicInteger sendThreadSeq = new AtomicInteger();

    private final ExecutorService sendExecutor = new ThreadPoolExecutor(
            4,
            32,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(5000),
            r -> {
                Thread t = new Thread(r, "ws-send-shared-" + sendThreadSeq.incrementAndGet());
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    public ImWebSocketSessionRegistry(ImDynamicConfigService dynamicConfigService,
                                      ImClusterPushBridge clusterPushBridge,
                                      ImSseService sseService) {
        this.dynamicConfigService = dynamicConfigService;
        this.clusterPushBridge = clusterPushBridge;
        this.sseService = sseService;
    }

    @PreDestroy
    public void shutdown() {
        sendExecutor.shutdown();
        try {
            if (!sendExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                sendExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            sendExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public void register(String userId, WebSocketSession session) {
        if (userId == null || userId.isBlank() || session == null) return;

        int maxConnections = dynamicConfigService.getCurrentConfig().getMaxWebSocketConnections();
        if (sessions.size() >= maxConnections && !sessions.containsKey(userId)) {
            log.warn("[WS-Registry] 连接数已达上限({})，拒绝新连接: userId={}", maxConnections, userId);
            return;
        }

        sessions.put(userId, session);
        userSendLocks.putIfAbsent(userId, new Object());
        clusterPushBridge.markOnline(userId);
    }

    public void unregister(String userId, WebSocketSession session) {
        if (userId == null || session == null) return;
        if (sessions.remove(userId, session)) {
            userSendLocks.remove(userId);
            // 仍有 SSE 则保留 presence，由 SSE 心跳续期
            if (!sseService.isUserOnline(userId)) {
                clusterPushBridge.markOffline(userId);
            }
        }
    }

    public WebSocketSession get(String userId) {
        return userId == null ? null : sessions.get(userId);
    }

    public boolean isOnline(String userId) {
        WebSocketSession session = userId == null ? null : sessions.get(userId);
        return session != null && session.isOpen();
    }

    public Set<String> onlineUserIds() {
        return Collections.unmodifiableSet(sessions.keySet());
    }

    public int onlineCount() {
        return sessions.size();
    }

    /**
     * @return true=消息已提交到共享发送池；false=用户无 WS 连接或连接已失效
     */
    public boolean send(String userId, String json) {
        if (userId == null || json == null) return false;
        WebSocketSession session = sessions.get(userId);
        if (session == null || !session.isOpen()) return false;

        Object lock = userSendLocks.computeIfAbsent(userId, k -> new Object());
        try {
            sendExecutor.execute(() -> {
                synchronized (lock) {
                    try {
                        WebSocketSession current = sessions.get(userId);
                        if (current != null && current.isOpen() && current == session) {
                            current.sendMessage(new TextMessage(json));
                        }
                    } catch (Exception e) {
                        log.warn("[WS-Registry] 异步发送失败: userId={}, err={}", userId, e.getMessage());
                        sessions.remove(userId, session);
                    }
                }
            });
            return true;
        } catch (Exception e) {
            log.warn("[WS-Registry] 提交发送任务失败: userId={}, err={}", userId, e.getMessage());
            return false;
        }
    }

    public void broadcast(String json, Set<String> excludeUserIds) {
        if (json == null) return;
        for (String userId : sessions.keySet()) {
            if (excludeUserIds != null && excludeUserIds.contains(userId)) continue;
            send(userId, json);
        }
    }

    public void onDynamicConfigChanged() {
        ImDynamicConfigService.DynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[WS-Registry] 响应动态配置变更: 新配置={}", newConfig);
        int currentConnections = sessions.size();
        int maxConnections = newConfig.getMaxWebSocketConnections();
        if (currentConnections > maxConnections) {
            log.warn("[WS-Registry] 当前连接数({})超过新配置上限({})", currentConnections, maxConnections);
        }
    }

    public Map<String, Object> getStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        ThreadPoolExecutor tpe = (ThreadPoolExecutor) sendExecutor;
        return Map.of(
                "activeConnections", sessions.size(),
                "maxConnections", config.getMaxWebSocketConnections(),
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "sendPoolActive", tpe.getActiveCount(),
                "sendPoolQueue", tpe.getQueue().size()
        );
    }
}
