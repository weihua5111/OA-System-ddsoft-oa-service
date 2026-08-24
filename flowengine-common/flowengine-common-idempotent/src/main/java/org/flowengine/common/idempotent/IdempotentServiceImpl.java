package org.flowengine.common.idempotent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 幂等性服务实现（基于Redis）
 *
 * <p>使用 Redis 的 SETNX 特性实现分布式幂等锁。
 *
 * @author 陈伟华
 */
@Slf4j
@RequiredArgsConstructor
public class IdempotentServiceImpl implements IdempotentService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String IDEMPOTENT_PREFIX = "idempotent:";

    @Override
    public boolean tryLock(String key, long expireSeconds) {
        String redisKey = IDEMPOTENT_PREFIX + key;
        Boolean result = redisTemplate.opsForValue()
                .setIfAbsent(redisKey, "1", expireSeconds, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(result);
    }

    @Override
    public void unlock(String key) {
        String redisKey = IDEMPOTENT_PREFIX + key;
        redisTemplate.delete(redisKey);
    }

    @Override
    public boolean isProcessed(String key) {
        String redisKey = IDEMPOTENT_PREFIX + key;
        return Boolean.TRUE.equals(redisTemplate.hasKey(redisKey));
    }
}
