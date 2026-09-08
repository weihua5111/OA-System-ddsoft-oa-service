package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 20260902-新增：WebSocket 会话注册表。
 * <p>
 * 背景：原先 WebSocket session 只存在 {@code ImWebSocketHandler} 的私有静态 Map 里，
 * application 层（发消息、标记已读）想主动推 WebSocket 时拿不到连接，只能推 SSE，
 * 导致「前端跑在 WebSocket 策略上、后端却只推 SSE」的单向断裂。
 * <p>
 * 把注册表下沉到基础设施层后，{@link ImRealtimePushService} 可以统一调度
 * WebSocket + SSE + Polling 三通道，业务层不再关心具体通道。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Component
public class ImWebSocketSessionRegistry {

    /** userId -> 该用户当前的 WebSocket 连接（一个用户只保留一个主连接） */
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    /** 20260908-优化：每个用户专用的发送执行器，避免锁竞争 */
    private final Map<String, ExecutorService> sessionExecutors = new ConcurrentHashMap<>();

    /** 20260908-新增：动态配置服务 */
    private final ImDynamicConfigService dynamicConfigService;

    public ImWebSocketSessionRegistry(ImDynamicConfigService dynamicConfigService) {
        this.dynamicConfigService = dynamicConfigService;
    }

    /** 登记连接。同一用户重复连接时用新连接覆盖旧连接，避免旧连接占着收不到消息。 */
    public void register(String userId, WebSocketSession session) {
        if (userId == null || userId.isBlank() || session == null) return;

        // 20260908-优化：检查总连接数限制（使用动态配置）
        int maxConnections = dynamicConfigService.getCurrentConfig().getMaxWebSocketConnections();
        if (sessions.size() >= maxConnections) {
            log.warn("[WS-Registry] 连接数已达上限({})，拒绝新连接: userId={}", maxConnections, userId);
            return;
        }
        
        // 清理旧连接的执行器
        ExecutorService oldExecutor = sessionExecutors.remove(userId);
        if (oldExecutor != null) {
            oldExecutor.shutdown();
        }
        
        // 为新连接创建专用执行器
        ExecutorService newExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ws-send-" + userId);
            t.setDaemon(true);
            return t;
        });
        sessionExecutors.put(userId, newExecutor);
        
        sessions.put(userId, session);
    }

    /** 注销连接。仅当传入的 session 就是当前登记的连接时才移除，防止误删后建立的新连接。 */
    public void unregister(String userId, WebSocketSession session) {
        if (userId == null || session == null) return;
        sessions.remove(userId, session);
        
        // 20260908-优化：清理对应的执行器
        ExecutorService executor = sessionExecutors.remove(userId);
        if (executor != null) {
            executor.shutdown();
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
     * 向指定用户推送 JSON 文本。
     * 20260908-优化：使用专用执行器异步发送，避免锁竞争
     *
     * @return true=消息已提交到发送队列；false=用户无 WS 连接或连接已失效
     */
    public boolean send(String userId, String json) {
        if (userId == null || json == null) return false;
        WebSocketSession session = sessions.get(userId);
        if (session == null || !session.isOpen()) return false;
        
        ExecutorService executor = sessionExecutors.get(userId);
        if (executor == null || executor.isShutdown()) {
            log.warn("[WS-Registry] 发送执行器不可用: userId={}", userId);
            return false;
        }
        
        try {
            // 异步发送，避免阻塞
            executor.submit(() -> {
                try {
                    if (session.isOpen()) {
                        session.sendMessage(new TextMessage(json));
                    }
                } catch (Exception e) {
                    log.warn("[WS-Registry] 异步发送失败: userId={}, err={}", userId, e.getMessage());
                    sessions.remove(userId, session);
                }
            });
            return true;
        } catch (Exception e) {
            log.warn("[WS-Registry] 提交发送任务失败: userId={}, err={}", userId, e.getMessage());
            return false;
        }
    }

    /** 广播给所有在线用户，excludeUserIds 中的用户跳过（通常用于排除消息发送者自己）。 */
    public void broadcast(String json, Set<String> excludeUserIds) {
        if (json == null) return;
        for (String userId : sessions.keySet()) {
            if (excludeUserIds != null && excludeUserIds.contains(userId)) continue;
            send(userId, json);
        }
    }

    /**
     * 20260908-新增：响应动态配置变更
     */
    public void onDynamicConfigChanged() {
        ImDynamicConfigService.DynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[WS-Registry] 响应动态配置变更: 新配置={}", newConfig);

        int currentConnections = sessions.size();
        int maxConnections = newConfig.getMaxWebSocketConnections();

        if (currentConnections > maxConnections) {
            log.warn("[WS-Registry] 当前连接数({})超过新配置上限({})，可能需要清理部分连接",
                    currentConnections, maxConnections);
        }
    }

    /**
     * 获取统计信息
     */
    public Map<String, Object> getStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return Map.of(
                "activeConnections", sessions.size(),
                "maxConnections", config.getMaxWebSocketConnections(),
                "currentScale", dynamicConfigService.getCurrentScale().name()
        );
    }
}
