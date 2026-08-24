package org.flowengine.infrastructure.cache.idempotent;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 基于 Redis 的幂等性服务实现
 * <p>
 * 使用 Redis SETNX（SET if Not eXists）实现原子性令牌获取。
 * Key 格式：idempotent:command:{idempotentKey}
 * Result Key 格式：idempotent:result:{idempotentKey}
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务110
 */
@Slf4j
@Service
public class RedisIdempotentService implements IdempotentService {

    private static final String COMMAND_KEY_PREFIX = "idempotent:command:";
    private static final String RESULT_KEY_PREFIX = "idempotent:result:";

    /** 默认TTL：24小时（命令执行结果缓存时间） */
    private static final long DEFAULT_TTL_SECONDS = 86400L;

    private final StringRedisTemplate redisTemplate;

    public RedisIdempotentService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        if (this.redisTemplate == null) {
            log.warn("未检测到 StringRedisTemplate，Redis 幂等服务降级为内存放行模式（仅保证应用可启动）");
        }
    }

    @Override
    public boolean tryLock(String idempotentKey, long expireSeconds) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return false;
        }
        if (redisTemplate == null) {
            return true;
        }
        String key = COMMAND_KEY_PREFIX + idempotentKey;
        try {
            // SETNX + TTL 原子操作
            Boolean success = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", Duration.ofSeconds(expireSeconds > 0 ? expireSeconds : DEFAULT_TTL_SECONDS));
            if (Boolean.TRUE.equals(success)) {
                log.debug("幂等令牌获取成功: idempotentKey={}", idempotentKey);
                return true;
            }
            log.info("幂等令牌已存在（重复命令）: idempotentKey={}", idempotentKey);
            return false;
        } catch (Exception e) {
            log.error("幂等令牌获取异常: idempotentKey={}", idempotentKey, e);
            // 降级策略：允许执行（可能产生重复，但保证可用性）
            return true;
        }
    }

    @Override
    public void releaseLock(String idempotentKey) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return;
        }
        if (redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.delete(COMMAND_KEY_PREFIX + idempotentKey);
            redisTemplate.delete(RESULT_KEY_PREFIX + idempotentKey);
            log.debug("幂等令牌已释放: idempotentKey={}", idempotentKey);
        } catch (Exception e) {
            log.warn("幂等令牌释放失败: idempotentKey={}", idempotentKey, e);
        }
    }

    @Override
    public boolean isProcessed(String idempotentKey) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return false;
        }
        if (redisTemplate == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(
                    redisTemplate.hasKey(COMMAND_KEY_PREFIX + idempotentKey));
        } catch (Exception e) {
            log.error("幂等检查异常: idempotentKey={}", idempotentKey, e);
            return false;
        }
    }

    @Override
    public void markProcessed(String idempotentKey, String result, long ttlSeconds) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return;
        }
        if (redisTemplate == null) {
            return;
        }
        try {
            String key = RESULT_KEY_PREFIX + idempotentKey;
            redisTemplate.opsForValue().set(key, result,
                    Duration.ofSeconds(ttlSeconds > 0 ? ttlSeconds : DEFAULT_TTL_SECONDS));
            log.debug("幂等结果已保存: idempotentKey={}, ttl={}s", idempotentKey, ttlSeconds);
        } catch (Exception e) {
            log.error("幂等结果保存异常: idempotentKey={}", idempotentKey, e);
        }
    }
}
