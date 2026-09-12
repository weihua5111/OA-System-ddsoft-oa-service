package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 消息幂等性服务
 * P1-10解决方案：DB unique(clientMsgId) + Redis SETNX 分布式锁
 * 
 * 策略：
 * - Redis SETNX：分布式防重，设置短TTL（5分钟）
 * - DB unique constraint：最终一致性保证
 * 
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImIdempotencyService {

    private static final String IDEMPOTENCY_KEY_PREFIX = "im:idempotency:";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofMinutes(5);
    
    private final RedisTemplate<String, String> redisTemplate;

    /**
     * 检查并设置幂等性标识（Redis SETNX）
     * 
     * @param clientMsgId 客户端消息ID
     * @return true=允许处理（首次），false=重复请求
     */
    public boolean tryAcquire(String clientMsgId) {
        if (clientMsgId == null || clientMsgId.isBlank()) {
            return true; // 无clientMsgId时无法幂等，允许处理
        }

        try {
            String key = IDEMPOTENCY_KEY_PREFIX + clientMsgId;
            Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(key, "1", IDEMPOTENCY_TTL);
            
            if (Boolean.FALSE.equals(acquired)) {
                log.debug("[Idempotency] 重复请求: clientMsgId={}", clientMsgId);
                return false;
            }
            
            log.debug("[Idempotency] 幂等性检查通过: clientMsgId={}", clientMsgId);
            return true;
        } catch (Exception e) {
            log.warn("[Idempotency] Redis幂等性检查失败: clientMsgId={}, err={}", 
                    clientMsgId, e.getMessage());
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
            log.debug("[Idempotency] 手动释放幂等性标识: clientMsgId={}", clientMsgId);
        } catch (Exception e) {
            log.warn("[Idempotency] 释放幂等性标识失败: clientMsgId={}, err={}", 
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
}