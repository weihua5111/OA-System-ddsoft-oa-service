package org.flowengine.infrastructure.im.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Callable;

@Slf4j
@Service
public class ImMultiLevelCacheService {
    private final Map<String, Object> cache = new ConcurrentHashMap<>();

    public void set(String key, Object value) {
        cache.put(key, value);
    }

    public Object get(String key) {
        return cache.get(key);
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String cacheName, String key, Class<T> type, Callable<T> loader, long ttlSeconds) {
        Object existing = cache.get(key);
        if (existing != null) {
            return (T) existing;
        }
        try {
            T value = loader.call();
            if (value != null) {
                setWithTtl(key, value, ttlSeconds, TimeUnit.SECONDS);
            }
            return value;
        } catch (Exception e) {
            log.error("Cache loader failed for key: {}", key, e);
            return null;
        }
    }

    public void setWithTtl(String key, Object value, long ttl, TimeUnit unit) {
        cache.put(key, value);
    }

    public void delete(String key) {
        cache.remove(key);
    }

    public void evict(String cacheName, String key) {
        cache.remove(key);
    }

    public void evictPattern(String cacheName, String pattern) {
        // 简单的模式清除
        cache.keySet().removeIf(k -> k.contains(pattern));
    }

    public boolean exists(String key) {
        return cache.containsKey(key);
    }

    /**
     * 获取缓存统计信息
     */
    public CacheStats getStats() {
        return new CacheStats(
            cache.size(),
            0L,
            0L,
            0L,
            0.0,
            0L,
            0.0,
            0L
        );
    }

    /**
     * 获取 L1 缓存详情
     */
    public Map<String, Object> getL1CacheDetails() {
        Map<String, Object> details = new java.util.LinkedHashMap<>();
        details.put("totalSize", cache.size());
        details.put("timestamp", System.currentTimeMillis());
        return details;
    }

    /**
     * 缓存统计信息记录
     */
    public record CacheStats(
        long size,
        long l1HitCount,
        long l1MissCount,
        long l2HitCount,
        double l1HitRate,
        long dbLoadCount,
        double overallHitRate,
        long evictionCount
    ) {
        public double l2HitRate() {
            long total = l1MissCount + l2HitCount;
            return total > 0 ? (double) l2HitCount / total : 0.0;
        }

        public long l2HitRateAsLong() {
            return (long) (l2HitRate() * 100);
        }
    }
}
