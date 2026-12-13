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
 * WebTransport 本机会话注册表（与 WS Registry 对称）。
 * <p>
 * 真实 HTTP/3 会话由 {@code ImWebTransportServerBootstrap} 建立后登记到此；
 * {@link ImRealtimePushService} 优先向本表投递，再降级 WS/SSE。
 * <p>
 * 同账号多端并存扇出（与 WS 对齐）。
 */
@Slf4j
@Component
public class ImWebTransportSessionRegistry implements org.flowengine.im.domain.repository.ImWebTransportSessionPort {

    private static final int MAX_SESSIONS_PER_USER = 16;

    @FunctionalInterface
    public interface Outbound {
        /** @return true=已提交发送 */
        boolean send(String json);
    }

    private final Map<String, Set<Outbound>> sessions = new ConcurrentHashMap<>();
    private final AtomicInteger sendOk = new AtomicInteger();
    private final AtomicInteger sendFail = new AtomicInteger();
    private final AtomicInteger totalConnections = new AtomicInteger();
    private volatile Consumer<String> onDisconnect;

    public void setOnDisconnect(Consumer<String> onDisconnect) {
        this.onDisconnect = onDisconnect;
    }

    public void register(String userId, Outbound outbound) {
        if (userId == null || userId.isBlank() || outbound == null) return;
        Set<Outbound> set = sessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet());
        if (set.contains(outbound)) return;

        while (set.size() >= MAX_SESSIONS_PER_USER) {
            Outbound oldest = set.iterator().next();
            if (oldest == null) break;
            if (set.remove(oldest)) {
                totalConnections.decrementAndGet();
            }
            log.warn("[WT-Registry] 用户端数超限，移除旧会话: userId={}, max={}", userId, MAX_SESSIONS_PER_USER);
        }

        if (set.add(outbound)) {
            totalConnections.incrementAndGet();
        }
        log.info("[WT-Registry] 登记: userId={}, devices={}, total={}",
                userId, set.size(), totalConnections.get());
    }

    public void unregister(String userId, Outbound outbound) {
        if (userId == null) return;
        Set<Outbound> set = sessions.get(userId);
        if (set == null) return;

        boolean removed;
        if (outbound == null) {
            int n = set.size();
            set.clear();
            removed = n > 0;
            if (removed) {
                totalConnections.addAndGet(-n);
            }
        } else {
            removed = set.remove(outbound);
            if (removed) {
                totalConnections.decrementAndGet();
            }
        }

        if (set.isEmpty()) {
            sessions.remove(userId, set);
            if (removed) {
                log.info("[WT-Registry] 用户全部 WT 下线: userId={}, total={}", userId, totalConnections.get());
                Consumer<String> cb = onDisconnect;
                if (cb != null) {
                    try {
                        cb.accept(userId);
                    } catch (Exception ignored) {
                    }
                }
            }
        } else if (removed) {
            log.info("[WT-Registry] 移除一端: userId={}, remain={}", userId, set.size());
        }
    }

    /** 第二十波 im9：应用层原直调 unregister(userId, null)，端口收敛为语义化入口，语义逐字不变。 */
    @Override
    public void dropAllSessions(String userId) {
        unregister(userId, null);
    }

    public boolean isOnline(String userId) {
        Set<Outbound> set = userId == null ? null : sessions.get(userId);
        return set != null && !set.isEmpty();
    }

    public boolean send(String userId, String json) {
        if (userId == null || json == null) return false;
        Set<Outbound> set = sessions.get(userId);
        if (set == null || set.isEmpty()) return false;

        boolean anyOk = false;
        for (Outbound out : set.toArray(Outbound[]::new)) {
            if (out == null) continue;
            try {
                boolean ok = out.send(json);
                if (ok) {
                    sendOk.incrementAndGet();
                    anyOk = true;
                } else {
                    sendFail.incrementAndGet();
                }
            } catch (Exception e) {
                sendFail.incrementAndGet();
                log.warn("[WT-Registry] 发送失败: userId={}, err={}", userId, e.getMessage());
                if (set.remove(out)) {
                    totalConnections.decrementAndGet();
                }
            }
        }
        if (set.isEmpty()) {
            sessions.remove(userId, set);
        }
        return anyOk;
    }

    public int onlineCount() {
        return totalConnections.get();
    }

    public Set<String> onlineUserIds() {
        return Collections.unmodifiableSet(sessions.keySet());
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "activeConnections", totalConnections.get(),
                "onlineUsers", sessions.size(),
                "sendOk", sendOk.get(),
                "sendFail", sendFail.get()
        );
    }

    @PreDestroy
    public void clear() {
        sessions.clear();
        totalConnections.set(0);
    }
}
