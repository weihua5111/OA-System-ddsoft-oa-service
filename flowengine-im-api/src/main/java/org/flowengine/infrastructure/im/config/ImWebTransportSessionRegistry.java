package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 20260911-新增：WebTransport 本机会话注册表（与 WS Registry 对称）。
 * <p>
 * 真实 HTTP/3 会话由 {@code ImWebTransportServerBootstrap} 建立后登记到此；
 * {@link ImRealtimePushService} 优先向本表投递，再降级 WS/SSE。
 */
@Slf4j
@Component
public class ImWebTransportSessionRegistry {

    @FunctionalInterface
    public interface Outbound {
        /** @return true=已提交发送 */
        boolean send(String json);
    }

    private final Map<String, Outbound> sessions = new ConcurrentHashMap<>();
    private final AtomicInteger sendOk = new AtomicInteger();
    private final AtomicInteger sendFail = new AtomicInteger();
    private volatile Consumer<String> onDisconnect;

    public void setOnDisconnect(Consumer<String> onDisconnect) {
        this.onDisconnect = onDisconnect;
    }

    public void register(String userId, Outbound outbound) {
        if (userId == null || userId.isBlank() || outbound == null) return;
        Outbound prev = sessions.put(userId, outbound);
        if (prev != null) {
            log.info("[WT-Registry] 用户重连，替换会话: userId={}", userId);
        } else {
            log.info("[WT-Registry] 用户上线: userId={}, online={}", userId, sessions.size());
        }
    }

    public void unregister(String userId, Outbound outbound) {
        if (userId == null) return;
        boolean removed = outbound == null
                ? sessions.remove(userId) != null
                : sessions.remove(userId, outbound);
        if (removed) {
            log.info("[WT-Registry] 用户下线: userId={}, online={}", userId, sessions.size());
            Consumer<String> cb = onDisconnect;
            if (cb != null) {
                try {
                    cb.accept(userId);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public boolean isOnline(String userId) {
        return userId != null && sessions.containsKey(userId);
    }

    public boolean send(String userId, String json) {
        if (userId == null || json == null) return false;
        Outbound out = sessions.get(userId);
        if (out == null) return false;
        try {
            boolean ok = out.send(json);
            if (ok) sendOk.incrementAndGet();
            else sendFail.incrementAndGet();
            return ok;
        } catch (Exception e) {
            sendFail.incrementAndGet();
            log.warn("[WT-Registry] 发送失败: userId={}, err={}", userId, e.getMessage());
            sessions.remove(userId, out);
            return false;
        }
    }

    public int onlineCount() {
        return sessions.size();
    }

    public Set<String> onlineUserIds() {
        return Collections.unmodifiableSet(sessions.keySet());
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "activeConnections", sessions.size(),
                "sendOk", sendOk.get(),
                "sendFail", sendFail.get()
        );
    }

    @PreDestroy
    public void clear() {
        sessions.clear();
    }
}
