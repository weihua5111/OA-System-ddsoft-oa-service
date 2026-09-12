package org.flowengine.infrastructure.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImIdempotencyService;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM 幂等门面（Aspect / 监控用）。
 * <p>
 * 20260912：委托 {@link ImIdempotencyService}，统一 Redis 前缀 {@code im:idempotency:}。
 * Redis 不可用且主服务 fail-open 时，本类再用本地 TTL Set 做单机兜底（Aspect 场景偏 fail-closed）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImIdempotentService {

    private final ImIdempotencyService idempotencyService;

    /** Redis fail-open 后的本地降级：key -> 过期时间戳(ms) */
    private final ConcurrentHashMap<String, Long> localKeys = new ConcurrentHashMap<>();

    /**
     * @param key           业务幂等键（不含前缀）
     * @param expireSeconds 过期秒数，&lt;=0 时按 60s
     * @return true=首次获得；false=重复请求；空 key 返回 false（Aspect 要求显式 key）
     */
    public boolean tryAcquire(String key, long expireSeconds) {
        if (key == null || key.isBlank()) {
            return false;
        }
        long ttl = expireSeconds > 0 ? expireSeconds : 60L;

        // 先查本地是否已占用（避免主服务 fail-open 后 Aspect 放行重复）
        if (isLocalHeld(key)) {
            return false;
        }

        boolean acquired = idempotencyService.tryAcquire(key, Duration.ofSeconds(ttl));
        if (!acquired) {
            return false;
        }

        // 主服务 Redis 异常时会 fail-open 返回 true：用本地锁再挡一层
        if (!idempotencyService.isHeld(key)) {
            return tryAcquireLocal(key, ttl);
        }
        // Redis 已持有：同步记本地，便于 isProcessed
        localKeys.put(key, System.currentTimeMillis() + ttl * 1000L);
        return true;
    }

    private boolean isLocalHeld(String key) {
        Long expireAt = localKeys.get(key);
        return expireAt != null && expireAt > System.currentTimeMillis();
    }

    private boolean tryAcquireLocal(String key, long ttlSeconds) {
        long now = System.currentTimeMillis();
        purgeExpiredLocal(now);
        Long expireAt = localKeys.putIfAbsent(key, now + ttlSeconds * 1000L);
        if (expireAt == null) {
            log.debug("[Idempotent] local tryAcquire key={} acquired=true ttl={}s", key, ttlSeconds);
            return true;
        }
        if (expireAt <= now) {
            localKeys.put(key, now + ttlSeconds * 1000L);
            return true;
        }
        log.debug("[Idempotent] local tryAcquire key={} acquired=false", key);
        return false;
    }

    private void purgeExpiredLocal(long now) {
        if (localKeys.size() < 256) {
            return;
        }
        localKeys.entrySet().removeIf(e -> e.getValue() <= now);
    }

    public void release(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        localKeys.remove(key);
        idempotencyService.release(key);
    }

    public boolean isProcessed(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        if (idempotencyService.isHeld(key)) {
            return true;
        }
        return isLocalHeld(key);
    }

    public String generateKey(String userId, String sessionId, String msgId, String deviceId) {
        return String.format("idempotent:%s:%s:%s:%s", userId, sessionId, msgId, deviceId);
    }
}
