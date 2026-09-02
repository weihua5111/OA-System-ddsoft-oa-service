package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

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

    /** 登记连接。同一用户重复连接时用新连接覆盖旧连接，避免旧连接占着收不到消息。 */
    public void register(String userId, WebSocketSession session) {
        if (userId == null || userId.isBlank() || session == null) return;
        sessions.put(userId, session);
    }

    /** 注销连接。仅当传入的 session 就是当前登记的连接时才移除，防止误删后建立的新连接。 */
    public void unregister(String userId, WebSocketSession session) {
        if (userId == null || session == null) return;
        sessions.remove(userId, session);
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
     *
     * @return true=确实投递到了 WebSocket 连接；false=用户无 WS 连接或连接已失效
     */
    public boolean send(String userId, String json) {
        if (userId == null || json == null) return false;
        WebSocketSession session = sessions.get(userId);
        if (session == null || !session.isOpen()) return false;
        try {
            // 同一 session 上并发 send 会抛异常（Tomcat 不允许并发写），必须串行化
            synchronized (session) {
                if (!session.isOpen()) return false;
                session.sendMessage(new TextMessage(json));
            }
            return true;
        } catch (Exception e) {
            log.warn("[WS-Registry] 推送失败，移除失效连接: userId={}, err={}", userId, e.getMessage());
            sessions.remove(userId, session);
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
}
