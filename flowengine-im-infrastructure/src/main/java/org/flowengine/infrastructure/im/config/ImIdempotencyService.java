package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImIdempotencyPort;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 消息幂等性服务（发信主路径 + Aspect + 监控共用）
 * <p>
 * P1-10 / 20260912：统一前缀 {@code im:idempotency:}；支持自定义 TTL。
 * Redis 不可用时 fail-open（依赖 DB UNIQUE 兜底）。
 * <p>
 * 20261001 极简收口：合并原门面 {@code ImIdempotentService}（Aspect / 监控用），
 * 本地 TTL Set 作为 Redis fail-open 后的单机兜底（Aspect 场景偏 fail-closed）。
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImIdempotencyService implements ImIdempotencyPort {

    public static final String IDEMPOTENCY_KEY_PREFIX = "im:idempotency:";
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);

    private final RedisTemplate<String, String> redisTemplate;

    /** Redis fail-open 后的本地降级：key -> 过期时间戳(ms) */
    private final ConcurrentHashMap<String, Long> localKeys = new ConcurrentHashMap<>();

    /**
     * 检查并设置幂等性标识（默认 TTL 5 分钟）
     *
     * @param clientMsgId 客户端消息ID / 业务键
     * @return true=允许处理（首次），false=重复请求；空 key 视为无法幂等，返回 true
     */
    public boolean tryAcquire(String clientMsgId) {
        return tryAcquire(clientMsgId, DEFAULT_TTL);
    }

    /**
     * 带自定义 TTL 的 SETNX（供 Aspect / 监控等复用）
     */
    public boolean tryAcquire(String key, Duration ttl) {
        if (key == null || key.isBlank()) {
            return true;
        }
        Duration effective = (ttl == null || ttl.isZero() || ttl.isNegative()) ? DEFAULT_TTL : ttl;
        try {
            String redisKey = IDEMPOTENCY_KEY_PREFIX + key;
            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(redisKey, "1", effective);

            if (Boolean.FALSE.equals(acquired)) {
                log.debug("[Idempotency] 重复请求: key={}", key);
                return false;
            }

            log.debug("[Idempotency] 幂等性检查通过: key={}, ttl={}", key, effective);
            return true;
        } catch (Exception e) {
            log.warn("[Idempotency] Redis幂等性检查失败: key={}, err={}", key, e.getMessage());
            // Redis失败时降级，允许处理（依赖DB唯一约束兜底）
            return true;
        }
    }

    /**
     * Aspect / 监控门面入口：秒级 TTL 的 tryAcquire。
     * <p>
     * 空 key 返回 false（Aspect 要求显式 key）。Redis fail-open 后由本地 TTL Set 兜底。
     *
     * @param key           业务幂等键（不含前缀）
     * @param expireSeconds 过期秒数，&lt;=0 时按 60s
     * @return true=首次获得；false=重复请求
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

        boolean acquired = tryAcquire(key, Duration.ofSeconds(ttl));
        if (!acquired) {
            return false;
        }

        // 主服务 Redis 异常时会 fail-open 返回 true：用本地锁再挡一层
        if (!isHeld(key)) {
            return tryAcquireLocal(key, ttl);
        }
        // Redis 已持有：同步记本地，便于 isProcessed
        localKeys.put(key, System.currentTimeMillis() + ttl * 1000L);
        return true;
    }

    /**
     * 释放幂等性标识（正常情况下TTL自动过期，手动释放用于提前清理）
     */
    public void release(String clientMsgId) {
        if (clientMsgId == null || clientMsgId.isBlank()) return;

        localKeys.remove(clientMsgId);
        try {
            String key = IDEMPOTENCY_KEY_PREFIX + clientMsgId;
            redisTemplate.delete(key);
            log.debug("[Idempotency] 手动释放幂等性标识: key={}", clientMsgId);
        } catch (Exception e) {
            log.warn("[Idempotency] 释放幂等性标识失败: key={}, err={}",
                    clientMsgId, e.getMessage());
        }
    }

    /**
     * 批量释放幂等性标识
     */
    public void releaseBatch(java.util.List<String> clientMsgIds) {
        if (clientMsgIds == null || clientMsgIds.isEmpty()) return;

        clientMsgIds.forEach(localKeys::remove);
        try {
            java.util.List<String> keys = clientMsgIds.stream()
                    .filter(id -> id != null && !id.isBlank())
                    .map(id -> IDEMPOTENCY_KEY_PREFIX + id)
                    .toList();
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("[Idempotency] 批量释放幂等性标识: count={}", keys.size());
            }
        } catch (Exception e) {
            log.warn("[Idempotency] 批量释放幂等性标识失败: err={}", e.getMessage());
        }
    }

    /** 是否仍持有幂等键（Redis 或本地兜底） */
    public boolean isHeld(String key) {
        if (key == null || key.isBlank()) return false;
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(IDEMPOTENCY_KEY_PREFIX + key));
        } catch (Exception e) {
            return false;
        }
    }

    /** 是否已处理（Aspect/监控判重用，含本地兜底） */
    public boolean isProcessed(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        return isHeld(key) || isLocalHeld(key);
    }

    /** 生成监控/业务幂等键 */
    public String generateKey(String userId, String sessionId, String msgId, String deviceId) {
        return String.format("idempotent:%s:%s:%s:%s", userId, sessionId, msgId, deviceId);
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
            log.debug("[Idempotency] local tryAcquire key={} acquired=true ttl={}s", key, ttlSeconds);
            return true;
        }
        if (expireAt <= now) {
            localKeys.put(key, now + ttlSeconds * 1000L);
            return true;
        }
        log.debug("[Idempotency] local tryAcquire key={} acquired=false", key);
        return false;
    }

    private void purgeExpiredLocal(long now) {
        if (localKeys.size() < 256) {
            return;
        }
        localKeys.entrySet().removeIf(e -> e.getValue() <= now);
    }
}