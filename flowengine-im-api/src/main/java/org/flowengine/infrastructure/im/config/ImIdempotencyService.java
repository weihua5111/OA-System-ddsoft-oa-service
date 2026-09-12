package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 消息幂等性服务（发信主路径 + Aspect 共用）
 * <p>
 * P1-10 / 20260912：统一前缀 {@code im:idempotency:}；支持自定义 TTL。
 * Redis 不可用时 fail-open（依赖 DB UNIQUE 兜底）。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImIdempotencyService {

    public static final String IDEMPOTENCY_KEY_PREFIX = "im:idempotency:";
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);

    private final RedisTemplate<String, String> redisTemplate;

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
     * 释放幂等性标识（正常情况下TTL自动过期，手动释放用于提前清理）
     */
    public void release(String clientMsgId) {
        if (clientMsgId == null || clientMsgId.isBlank()) return;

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

    /** 是否仍持有幂等键（Aspect isProcessed） */
    public boolean isHeld(String key) {
        if (key == null || key.isBlank()) return false;
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(IDEMPOTENCY_KEY_PREFIX + key));
        } catch (Exception e) {
            return false;
        }
    }
}
