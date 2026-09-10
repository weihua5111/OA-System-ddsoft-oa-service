package org.flowengine.infrastructure.im.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM 幂等服务。
 * <p>
 * 20260911-修复：原先仅用内存 Set 且忽略 expireSeconds，多实例互不感知、key 永不淘汰。
 * 现优先 Redis {@code SET NX EX}；Redis 不可用时降级为带 TTL 的本地 Set（单机兜底）。
 */
@Slf4j
@Service
public class ImIdempotentService {

    private static final String KEY_PREFIX = "im:idempotent:";

    /** Redis 不可用时的本地降级：key -> 过期时间戳(ms) */
    private final ConcurrentHashMap<String, Long> localKeys = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    /**
     * @param key           业务幂等键（不含前缀）
     * @param expireSeconds 过期秒数，&lt;=0 时按 60s
     * @return true=首次获得；false=重复请求
     */
    public boolean tryAcquire(String key, long expireSeconds) {
        if (key == null || key.isBlank()) {
            return false;
        }
        long ttl = expireSeconds > 0 ? expireSeconds : 60L;
        String redisKey = KEY_PREFIX + key;

        if (stringRedisTemplate != null) {
            try {
                Boolean ok = stringRedisTemplate.opsForValue()
                        .setIfAbsent(redisKey, "1", Duration.ofSeconds(ttl));
                boolean acquired = Boolean.TRUE.equals(ok);
                log.debug("[Idempotent] redis tryAcquire key={} acquired={} ttl={}s", key, acquired, ttl);
                return acquired;
            } catch (Exception e) {
                log.warn("[Idempotent] Redis 不可用，降级本地: key={}, err={}", key, e.getMessage());
            }
        }

        return tryAcquireLocal(key, ttl);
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
        if (stringRedisTemplate != null) {
            try {
                stringRedisTemplate.delete(KEY_PREFIX + key);
            } catch (Exception e) {
                log.warn("[Idempotent] release Redis key 失败: key={}, err={}", key, e.getMessage());
            }
        }
    }

    public boolean isProcessed(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        if (stringRedisTemplate != null) {
            try {
                Boolean exists = stringRedisTemplate.hasKey(KEY_PREFIX + key);
                if (Boolean.TRUE.equals(exists)) {
                    return true;
                }
            } catch (Exception ignored) {
                // fall through to local
            }
        }
        Long expireAt = localKeys.get(key);
        return expireAt != null && expireAt > System.currentTimeMillis();
    }

    public String generateKey(String userId, String sessionId, String msgId, String deviceId) {
        return String.format("idempotent:%s:%s:%s:%s", userId, sessionId, msgId, deviceId);
    }
}
