package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.workflow.domain.ports.out.WorkflowCachePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Workflow 缓存端口 Redis 适配器
 *
 * <p>遵循 DDD 依赖倒置原则：Domain 层定义 {@link WorkflowCachePort} 接口，
 * Infrastructure 层（此处）实现。适配器通过 {@link RedisUtils} 操作 Redis。
 *
 * <p>注意：应使用 flowengine-common-redis 中的 {@link RedisUtils}（提供 Spring Bean 支持），
 * 而非 ruoyi-common-redis 中的工具类。
 *
 * @author 陈伟华
 * @since 2026-04-12 阶段二十七
 */
@Component
public class RedisWorkflowCacheAdapter implements WorkflowCachePort {

    private static final Logger log = LoggerFactory.getLogger(RedisWorkflowCacheAdapter.class);

    @Override
    public long incr(String key) {
        return RedisUtils.incrAtomicValue(key);
    }

    @Override
    public long decr(String key) {
        return RedisUtils.decrAtomicValue(key);
    }

    @Override
    public void set(String key, Object value, Duration ttl) {
        RedisUtils.setCacheObject(key, value, ttl);
    }

    @Override
    public void setAtomicValue(String key, long value) {
        RedisUtils.setAtomicValue(key, value);
    }

    @Override
    public Long getAtomicValue(String key) {
        try {
            return RedisUtils.getAtomicValue(key);
        } catch (Exception e) {
            log.warn("Failed to get atomic value for key [{}]: {}", key, e.getMessage());
            return null;
        }
    }

    @Override
    public void delete(String key) {
        RedisUtils.deleteObject(key);
    }

    @Override
    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(RedisUtils.hasKey(key));
    }

    @Override
    public void deleteByPattern(String pattern) {
        RedisUtils.deleteKeys(pattern);
    }

    @Override
    public long countByPattern(String pattern) {
        Set<String> keys = new HashSet<>();
        var raw = RedisUtils.keys(pattern);
        if (raw != null) {
            keys.addAll(raw);
        }
        return keys.size();
    }

    @Override
    public Set<String> keys(String pattern) {
        Set<String> result = new HashSet<>();
        var keys = RedisUtils.keys(pattern);
        if (keys != null) {
            result.addAll(keys);
        }
        return result;
    }

    @Override
    public <T> T getOrLoad(String key, Class<T> type, Supplier<T> loader, Duration ttl) {
        Object cached = RedisUtils.getCacheObject(key);
        if (cached != null && type.isInstance(cached)) {
            return type.cast(cached);
        }
        T result = loader.get();
        RedisUtils.setCacheObject(key, result, ttl);
        return result;
    }
}
