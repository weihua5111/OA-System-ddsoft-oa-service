package org.flowengine.search.application.search.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.search.config.SearchRedissonConfig;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 搜索缓存服务 - Redis多级缓存
 * 高性能：本地缓存 + Redis分布式缓存
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchCacheService {

    private static final String CACHE_PREFIX = "search:";
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);
    private static final Duration SHORT_TTL = Duration.ofMinutes(1);
    private static final Duration LONG_TTL = Duration.ofMinutes(30);

    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;

    /**
     * 获取缓存
     */
    public <T> T getFromCache(String key, Class<T> type) {
        try {
            RBucket<Object> bucket = redissonClient.getBucket(CACHE_PREFIX + key);
            Object value = bucket.get();
            if (value == null) {
                return null;
            }
            return objectMapper.convertValue(value, type);
        } catch (Exception e) {
            log.warn("获取缓存失败: key={}, error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 获取缓存(支持泛型)
     */
    public <T> T getFromCache(String key, TypeReference<T> typeRef) {
        try {
            RBucket<Object> bucket = redissonClient.getBucket(CACHE_PREFIX + key);
            Object value = bucket.get();
            if (value == null) {
                return null;
            }
            return objectMapper.convertValue(value, typeRef);
        } catch (Exception e) {
            log.warn("获取缓存失败: key={}, error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 写入缓存
     */
    public <T> void putToCache(String key, T value, long minutes) {
        try {
            RBucket<Object> bucket = redissonClient.getBucket(CACHE_PREFIX + key);
            bucket.set(value, Duration.ofMinutes(minutes));
        } catch (Exception e) {
            log.warn("写入缓存失败: key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 删除缓存
     */
    public void evictCache(String key) {
        try {
            redissonClient.getBucket(CACHE_PREFIX + key).delete();
        } catch (Exception e) {
            log.warn("删除缓存失败: key={}, error={}", key, e.getMessage());
        }
    }

    /**
     * 删除缓存(批量)
     */
    public void evictCache(Collection<String> keys) {
        try {
            keys.forEach(key -> evictCache(key));
        } catch (Exception e) {
            log.warn("批量删除缓存失败: error={}", e.getMessage());
        }
    }

    /**
     * 设置过期时间
     */
    public boolean expire(String key, long timeout, TimeUnit unit) {
        try {
            return redissonClient.getBucket(CACHE_PREFIX + key).expire(timeout, unit);
        } catch (Exception e) {
            log.warn("设置过期时间失败: key={}, error={}", key, e.getMessage());
            return false;
        }
    }

    // ========== 业务缓存方法 ==========

    public void evictHistoryCache(String userId) {
        evictCache("history:user:" + userId);
    }

    public void evictTrendingCache() {
        evictCache("trending:top:10");
        evictCache("trending:top:20");
        evictCache("trending:top:50");
    }

    public void evictFavoriteCache(String userId) {
        evictCache("favorite:user:" + userId);
    }

    public void evictShareToMeCache(String userId) {
        evictCache("share:tome:" + userId);
    }

    public void evictMyShareCache(String userId) {
        evictCache("share:mine:" + userId);
    }

    public void evictSearchResultCache(String keyword) {
        // 清理以keyword开头的搜索结果缓存
        // 实际使用时可以维护一个缓存key列表
    }
}
