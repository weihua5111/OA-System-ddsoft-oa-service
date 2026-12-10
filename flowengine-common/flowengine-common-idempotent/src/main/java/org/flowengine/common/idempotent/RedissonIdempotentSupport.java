package org.flowengine.common.idempotent;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;

import java.time.Duration;
import java.util.Collection;

/**
 * {@link IdempotentSupport} 的 Redisson 实现。
 *
 * <p>刻意不加 {@code @Service}：本模块的 bean 统一由
 * {@code IdempotentConfig} 用 {@code @Bean} 装配。加了 {@code @Service} 会被
 * 主应用的 {@code scanBasePackages=org.flowengine} 再扫一遍，与 {@code @Bean}
 * 叠成两个实例，切面就会被执行两次。
 */
@Slf4j
public class RedissonIdempotentSupport implements IdempotentSupport {

    private final RedissonClient redissonClient;

    public RedissonIdempotentSupport(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @Override
    public boolean tryAcquire(String fullKey, Duration ttl, boolean failOpenOnRedisError) {
        if (fullKey == null || fullKey.isBlank()) {
            // 空键无法代表任何一次具体请求，占位没有意义。
            // 返回 false 会让调用方误判成「重复提交」，所以由调用方自己决定空键怎么处理：
            // 需要放行的（如消息去重）应在进入本方法前就 return true。
            return false;
        }
        if (redissonClient == null) {
            log.warn("[幂等性] RedissonClient 不可用, key={}, failOpen={}", fullKey, failOpenOnRedisError);
            return failOpenOnRedisError;
        }
        try {
            RBucket<String> bucket = redissonClient.<String>getBucket(fullKey, StringCodec.INSTANCE);
            Boolean acquired = ttl == null || ttl.isZero() || ttl.isNegative()
                    ? bucket.setIfAbsent("1")
                    : bucket.setIfAbsent("1", ttl);
            return Boolean.TRUE.equals(acquired);
        } catch (Exception e) {
            log.error("[幂等性] 占位异常, key={}, failOpen={}, err={}", fullKey, failOpenOnRedisError, e.getMessage());
            if (failOpenOnRedisError) {
                // 可用性优先：Redis 故障时放行，代价是这段时间可能出现重复处理。
                return true;
            }
            throw e;
        }
    }

    @Override
    public String peek(String fullKey) {
        if (fullKey == null || fullKey.isBlank() || redissonClient == null) {
            return null;
        }
        try {
            return redissonClient.<String>getBucket(fullKey, StringCodec.INSTANCE).get();
        } catch (Exception e) {
            log.warn("[幂等性] 读取幂等值失败, key={}, err={}", fullKey, e.getMessage());
            return null;
        }
    }

    @Override
    public void putResult(String fullKey, String value, Duration ttl) {
        if (fullKey == null || fullKey.isBlank() || redissonClient == null) {
            return;
        }
        try {
            RBucket<String> bucket = redissonClient.<String>getBucket(fullKey, StringCodec.INSTANCE);
            if (ttl == null || ttl.isZero() || ttl.isNegative()) {
                bucket.set(value);
            } else {
                bucket.set(value, ttl);
            }
        } catch (Exception e) {
            log.warn("[幂等性] 写入幂等结果失败, key={}, err={}", fullKey, e.getMessage());
        }
    }

    @Override
    public void releaseAll(Collection<String> fullKeys) {
        if (fullKeys == null || fullKeys.isEmpty() || redissonClient == null) {
            return;
        }
        String[] keys = fullKeys.stream()
                .filter(k -> k != null && !k.isBlank())
                .toArray(String[]::new);
        if (keys.length == 0) {
            return;
        }
        try {
            redissonClient.getKeys().delete(keys);
        } catch (Exception e) {
            log.warn("[幂等性] 批量释放幂等键失败（将按 TTL 自然过期）, count={}, err={}", keys.length, e.getMessage());
        }
    }

    @Override
    public void release(String fullKey) {
        if (fullKey == null || fullKey.isBlank() || redissonClient == null) {
            return;
        }
        try {
            redissonClient.<String>getBucket(fullKey, StringCodec.INSTANCE).delete();
        } catch (Exception e) {
            log.warn("[幂等性] 释放幂等键失败（将按 TTL 自然过期）, key={}, err={}", fullKey, e.getMessage());
        }
    }
}