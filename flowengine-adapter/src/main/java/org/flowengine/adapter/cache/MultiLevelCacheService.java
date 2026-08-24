package org.flowengine.adapter.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 多级缓存服务适配器实现
 *
 * 六边形架构设计：
 * - 实现 ICacheService 接口
 * - 采用多级缓存架构：L1 Caffeine（本地） -> L2 Redis（分布式）
 * - 提供高性能、高可用的缓存能力
 *
 * 缓存策略：
 * - L1 Caffeine：热点数据，TTL 5-30 分钟，本地访问零延迟
 * - L2 Redis：分布式缓存，TTL 30-120 分钟，支持跨服务共享
 * - 读取时：L1 -> L2 -> DB
 * - 写入时：DB -> L2 -> L1（延迟双删）
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Component
public class MultiLevelCacheService implements ICacheService {

    private static final String L1_PREFIX = "l1:";

    private final Cache<String, Object> localCache;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public MultiLevelCacheService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;

        // 初始化 L1 Caffeine 本地缓存
        this.localCache = Caffeine.newBuilder()
                .initialCapacity(1000)
                .maximumSize(10000)
                .expireAfterWrite(Duration.ofMinutes(5))
                .recordStats()
                .build();

        log.info("多级缓存服务初始化完成，L1 Caffeine 容量: 10000");
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            return s;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            log.warn("JSON 序列化失败，key value type: {}, error: {}", value.getClass().getName(), e.getMessage());
            return value.toString();
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T fromJson(String json, Class<T> type) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            log.warn("JSON 反序列化失败，json: {}, targetType: {}, error: {}", json, type.getName(), e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T fromJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return (T) objectMapper.readValue(json, Object.class);
        } catch (JsonProcessingException e) {
            log.warn("JSON 反序列化失败，json: {}, error: {}", json, e.getMessage());
            return null;
        }
    }

    @Override
    public void set(String key, Object value) {
        set(key, value, Duration.ofMinutes(30));
    }

    @Override
    public void set(String key, Object value, Duration ttl) {
        // 1. 设置 L1 本地缓存
        localCache.put(key, value);

        // 2. 设置 L2 Redis 缓存
        try {
            String json = toJson(value);
            if (json != null) {
                redisTemplate.opsForValue().set(key, json, ttl);
                log.debug("缓存设置成功，key: {}, ttl: {}s", key, ttl.getSeconds());
            }
        } catch (Exception e) {
            log.error("Redis 缓存设置失败，key: {}, error: {}", key, e.getMessage());
        }

        log.debug("多级缓存设置，key: {}, ttl: {}s", key, ttl.getSeconds());
    }

    @Override
    public boolean setIfAbsent(String key, Object value, Duration ttl) {
        // 先检查 L1
        if (localCache.getIfPresent(key) != null) {
            return false;
        }

        // 尝试设置 Redis
        try {
            String json = toJson(value);
            if (json != null) {
                Boolean result = redisTemplate.opsForValue().setIfAbsent(key, json, ttl);
                if (Boolean.TRUE.equals(result)) {
                    localCache.put(key, value);
                    return true;
                }
            }
        } catch (Exception e) {
            log.error("Redis setIfAbsent 失败，key: {}, error: {}", key, e.getMessage());
        }
        return false;
    }

    @Override
    public Object get(String key) {
        // 1. 先查 L1 本地缓存
        Object value = localCache.getIfPresent(key);
        if (value != null) {
            log.debug("L1 缓存命中，key: {}", key);
            return value;
        }

        // 2. 查 L2 Redis 缓存
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json != null) {
                log.debug("L2 缓存命中，key: {}", key);
                // 回填 L1
                value = fromJson(json);
                if (value != null) {
                    localCache.put(key, value);
                    return value;
                }
            }
        } catch (Exception e) {
            log.warn("Redis 获取失败，key: {}, error: {}", key, e.getMessage());
        }

        log.debug("缓存未命中，key: {}", key);
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String key, Class<T> type) {
        Object value = get(key);
        if (value != null && type.isInstance(value)) {
            return (T) value;
        }
        // 尝试从 Redis 直接反序列化
        if (value == null) {
            try {
                String json = redisTemplate.opsForValue().get(key);
                if (json != null) {
                    value = fromJson(json, type);
                    if (value != null) {
                        localCache.put(key, value);
                    }
                }
            } catch (Exception e) {
                log.warn("Redis 直接反序列化失败，key: {}, error: {}", key, e.getMessage());
            }
        }
        return value != null && type.isInstance(value) ? type.cast(value) : null;
    }

    @Override
    public void delete(String key) {
        // 删除 L1
        localCache.invalidate(key);

        // 删除 L2
        try {
            redisTemplate.delete(key);
            log.debug("缓存删除，key: {}", key);
        } catch (Exception e) {
            log.error("Redis 删除失败，key: {}, error: {}", key, e.getMessage());
        }

        log.debug("多级缓存删除，key: {}", key);
    }

    @Override
    public void delete(Collection<String> keys) {
        // 删除 L1
        keys.forEach(localCache::invalidate);

        // 删除 L2
        try {
            redisTemplate.delete(keys);
            log.debug("批量缓存删除，count: {}", keys.size());
        } catch (Exception e) {
            log.error("Redis 批量删除失败，count: {}, error: {}", keys.size(), e.getMessage());
        }
    }

    @Override
    public boolean exists(String key) {
        // 检查 L1
        if (localCache.getIfPresent(key) != null) {
            return true;
        }

        // 检查 L2
        try {
            Boolean result = redisTemplate.hasKey(key);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            log.warn("Redis exists 检查失败，key: {}, error: {}", key, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean expire(String key, Duration ttl) {
        try {
            Boolean result = redisTemplate.expire(key, ttl);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            log.error("Redis expire 失败，key: {}, error: {}", key, e.getMessage());
            return false;
        }
    }

    @Override
    public long getExpire(String key) {
        try {
            Long result = redisTemplate.getExpire(key);
            return result != null ? result : -2;
        } catch (Exception e) {
            log.error("Redis getExpire 失败，key: {}, error: {}", key, e.getMessage());
            return -2;
        }
    }

    @Override
    public long increment(String key, long delta) {
        // Redis 原子递增
        try {
            Long result = redisTemplate.opsForValue().increment(key, delta);
            // 失效本地缓存
            localCache.invalidate(key);
            return result != null ? result : 0;
        } catch (Exception e) {
            log.error("Redis increment 失败，key: {}, error: {}", key, e.getMessage());
            localCache.invalidate(key);
            return 0;
        }
    }

    @Override
    public long decrement(String key, long delta) {
        try {
            Long result = redisTemplate.opsForValue().decrement(key, delta);
            localCache.invalidate(key);
            return result != null ? result : 0;
        } catch (Exception e) {
            log.error("Redis decrement 失败，key: {}, error: {}", key, e.getMessage());
            localCache.invalidate(key);
            return 0;
        }
    }

    @Override
    public void hSet(String key, String field, Object value) {
        localCache.put(key + ":" + field, value);
        try {
            String json = toJson(value);
            if (json != null) {
                redisTemplate.opsForHash().put(key, field, json);
            }
        } catch (Exception e) {
            log.error("Redis hSet 失败，key: {}, field: {}, error: {}", key, field, e.getMessage());
        }
    }

    @Override
    public Object hGet(String key, String field) {
        Object value = localCache.getIfPresent(key + ":" + field);
        if (value != null) {
            return value;
        }
        try {
            Object raw = redisTemplate.opsForHash().get(key, field);
            if (raw != null) {
                String json = raw.toString();
                value = fromJson(json);
                if (value != null) {
                    localCache.put(key + ":" + field, value);
                }
            }
        } catch (Exception e) {
            log.warn("Redis hGet 失败，key: {}, field: {}, error: {}", key, field, e.getMessage());
        }
        return value;
    }

    @Override
    public Map<Object, Object> hGetAll(String key) {
        try {
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(key);
            if (raw == null || raw.isEmpty()) {
                return Collections.emptyMap();
            }
            Map<Object, Object> result = new HashMap<>();
            for (Map.Entry<Object, Object> entry : raw.entrySet()) {
                String json = entry.getValue() != null ? entry.getValue().toString() : null;
                result.put(entry.getKey(), fromJson(json));
            }
            return result;
        } catch (Exception e) {
            log.error("Redis hGetAll 失败，key: {}, error: {}", key, e.getMessage());
            return Collections.emptyMap();
        }
    }

    @Override
    public void hDel(String key, String... fields) {
        Arrays.stream(fields).forEach(f -> localCache.invalidate(key + ":" + f));
        try {
            redisTemplate.opsForHash().delete(key, (Object[]) fields);
        } catch (Exception e) {
            log.error("Redis hDel 失败，key: {}, error: {}", key, e.getMessage());
        }
    }

    @Override
    public CompletableFuture<Void> setAsync(String key, Object value) {
        return CompletableFuture.runAsync(() -> set(key, value));
    }

    @Override
    public CompletableFuture<Object> getAsync(String key) {
        return CompletableFuture.supplyAsync(() -> get(key));
    }

    @Override
    public CompletableFuture<Void> deleteAsync(String key) {
        return CompletableFuture.runAsync(() -> delete(key));
    }

    @Override
    public List<Object> multiGet(Collection<String> keys) {
        if (keys.isEmpty()) {
            return Collections.emptyList();
        }

        // 先查 L1
        List<String> missedKeys = new ArrayList<>();
        List<Object> results = new ArrayList<>();

        for (String key : keys) {
            Object value = localCache.getIfPresent(key);
            if (value != null) {
                results.add(value);
            } else {
                missedKeys.add(key);
            }
        }

        // 批量查 L2
        if (!missedKeys.isEmpty()) {
            try {
                List<String> redisResults = redisTemplate.opsForValue().multiGet(missedKeys);
                if (redisResults != null) {
                    for (String json : redisResults) {
                        results.add(fromJson(json));
                    }
                }
            } catch (Exception e) {
                log.error("Redis multiGet 失败，error: {}", e.getMessage());
            }
        }

        return results;
    }

    @Override
    public void multiSet(Map<String, Object> map) {
        if (map.isEmpty()) {
            return;
        }

        // 设置 L1
        map.forEach(localCache::put);

        // 设置 L2：转换值为 JSON 字符串
        try {
            Map<String, String> jsonMap = new HashMap<>();
            map.forEach((k, v) -> jsonMap.put(k, toJson(v)));
            redisTemplate.opsForValue().multiSet(jsonMap);
            log.debug("批量缓存设置，count: {}", map.size());
        } catch (Exception e) {
            log.error("Redis multiSet 失败，count: {}, error: {}", map.size(), e.getMessage());
        }
    }

    /**
     * 获取缓存统计信息
     */
    public MultiLevelCacheService.CacheStats getStats() {
        com.github.benmanes.caffeine.cache.stats.CacheStats stats = localCache.stats();
        return new MultiLevelCacheService.CacheStats(
                stats.requestCount(),
                stats.hitCount(),
                stats.missCount(),
                stats.hitRate(),
                localCache.estimatedSize()
        );
    }

    /**
     * 清空本地缓存
     */
    public void clearLocal() {
        localCache.invalidateAll();
        log.info("L1 本地缓存已清空");
    }

    /**
     * 缓存统计信息
     */
    public record CacheStats(
            long requestCount,
            long hitCount,
            long missCount,
            double hitRate,
            long size
    ) {}
}
