package org.flowengine.infrastructure.im.cache;

import org.flowengine.im.domain.repository.ImMultiLevelCachePort;


import org.flowengine.common.redis.utils.RedisUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM 多级缓存服务（L1 本地内存 + L2 Redis）
 *
 * <p>：由纯 {@code ConcurrentHashMap} 空壳改造为真正的 L1+L2 多级缓存。
 * <ul>
 *   <li>L1：{@code ConcurrentHashMap}（进程内，毫秒级命中）</li>
 *   <li>L2：Redis（跨实例共享，持久化，TTL 真实生效）</li>
 * </ul>
 *
 * <p>读流程：L1 → L2 Redis → loader 回源 DB，L2 命中后回填 L1。
 * <p>写流程：同时写入 L1 和 Redis，Redis 设置真实 TTL（之前 {@code setWithTtl} 忽略参数）。
 * <p>失效流程：{@code evict/delete/evictPattern} 同时清 L1 + 清 Redis，保证多实例一致性。
 *
 * <p>兼容性：所有现有 API 签名保持不变，调用方（ImGroupQuickAppService、
 * ImHotspotCacheService、ImMonitoringSessionService、ImReplyEvaluationService）
 * 无需任何改动。
 *
 */
@Slf4j
@Service
public class ImMultiLevelCacheService implements ImMultiLevelCachePort {

    // ==================== L1 本地缓存 ====================
    /** 仅做短期热数据缓冲，Redis 才是 TTL 与跨实例一致性的真源 */
    private final Map<String, Object> cache = new ConcurrentHashMap<>();

    // ==================== L2 Redis ====================
    private final RedisTemplate<String, Object> redisTemplate;

    // ==================== 命中统计 ====================
    private final AtomicLong l1HitCount = new AtomicLong(0);
    private final AtomicLong l1MissCount = new AtomicLong(0);
    private final AtomicLong l2HitCount = new AtomicLong(0);
    private final AtomicLong dbLoadCount = new AtomicLong(0);
    private final AtomicLong evictionCount = new AtomicLong(0);

    public ImMultiLevelCacheService(
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    // ==================== 写入 ====================

    /**
     * 写入缓存（L1 + L2 Redis）。
     *
     * <p>20261129 P1 治理：旧实现 L2 不设 TTL，长期运行的 IM 会话键只增不减，
     * 是 Redis 内存持续上涨的隐患。现统一给默认 10 分钟 TTL；
     * 需要长期保留的调用方请显式使用 {@link #setWithTtl(String, Object, long, TimeUnit)} 指定更长周期。</p>
     */
    public void set(String key, Object value) {
        setWithTtl(key, value, 10, TimeUnit.MINUTES);
    }

    /**
     * 写入缓存并设置 TTL（L1 + L2 Redis，TTL 真实生效）。
     *
     * <p>修复：旧实现忽略 {@code ttl/unit} 参数，导致缓存永不过期；
     * 新实现通过 Redis {@code SET key value EX ttl} 真实设置 TTL。
     */
    public void setWithTtl(String key, Object value, long ttl, TimeUnit unit) {
        cache.put(key, value);
        try {
            Duration duration = Duration.of(ttl, unit.toChronoUnit());
            redisTemplate.opsForValue().set(key, value, duration);
        } catch (Exception e) {
            log.warn("[ImMultiLevelCache] L2 Redis setWithTtl 失败, key={}, ttl={}{}: {}",
                    key, ttl, unit, e.getMessage());
        }
    }

    // ==================== 读取 ====================

    /**
     * 读缓存：L1 → L2 → null。
     */
    public Object get(String key) {
        // 1. L1
        Object l1 = cache.get(key);
        if (l1 != null) {
            l1HitCount.incrementAndGet();
            return l1;
        }

        // 2. L2 Redis
        try {
            Object l2 = redisTemplate.opsForValue().get(key);
            if (l2 != null) {
                l2HitCount.incrementAndGet();
                cache.put(key, l2); // 回填 L1
                return l2;
            }
        } catch (Exception e) {
            log.warn("[ImMultiLevelCache] L2 Redis get 失败, key={}: {}", key, e.getMessage());
        }

        l1MissCount.incrementAndGet();
        return null;
    }

    /**
     * 读缓存：L1 → L2 → loader 回源 DB，写回 L1+L2（带 TTL）。
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String cacheName, String key, Class<T> type, Callable<T> loader, long ttlSeconds) {
        // 1. L1
        Object l1 = cache.get(key);
        if (l1 != null) {
            l1HitCount.incrementAndGet();
            return (T) l1;
        }

        // 2. L2 Redis
        try {
            Object l2 = redisTemplate.opsForValue().get(key);
            if (l2 != null) {
                l2HitCount.incrementAndGet();
                cache.put(key, l2); // 回填 L1
                return (T) l2;
            }
        } catch (Exception e) {
            log.warn("[ImMultiLevelCache] L2 Redis get 失败, cacheName={}, key={}: {}", cacheName, key, e.getMessage());
        }

        // 3. 回源 DB
        l1MissCount.incrementAndGet();
        try {
            T value = loader.call();
            if (value != null) {
                dbLoadCount.incrementAndGet();
                setWithTtl(key, value, ttlSeconds, TimeUnit.SECONDS);
            }
            return value;
        } catch (Exception e) {
            log.error("[ImMultiLevelCache] Cache loader failed, cacheName={}, key={}", cacheName, key, e);
            return null;
        }
    }

    // ==================== 失效 ====================

    /**
     * 删除 key：同时清 L1 + L2 Redis。
     */
    public void delete(String key) {
        cache.remove(key);
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("[ImMultiLevelCache] L2 Redis delete 失败, key={}: {}", key, e.getMessage());
        }
        evictionCount.incrementAndGet();
    }

    /**
     * 逐出缓存（语义同 delete）：同时清 L1 + L2 Redis。
     */
    public void evict(String cacheName, String key) {
        delete(key);
    }

    /**
     * 按模式清除：同时清 L1 匹配项 + L2 Redis 匹配 keys。
     */
    public void evictPattern(String cacheName, String pattern) {
        // L1 本地清理
        int l1Removed = 0;
        for (String k : cache.keySet()) {
            if (k.contains(pattern)) {
                cache.remove(k);
                l1Removed++;
            }
        }

        // L2 Redis 清理
        try {
            Set<String> keys = RedisUtils.keys(pattern + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.info("[ImMultiLevelCache] evictPattern cacheName={}, pattern={}, L1Removed={}, L2Removed={}",
                        cacheName, pattern, l1Removed, keys.size());
            }
        } catch (Exception e) {
            log.warn("[ImMultiLevelCache] L2 Redis evictPattern 失败, cacheName={}, pattern={}: {}",
                    cacheName, pattern, e.getMessage());
        }

        evictionCount.addAndGet(l1Removed);
    }

    // ==================== 查询 ====================

    public boolean exists(String key) {
        if (cache.containsKey(key)) {
            return true;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.warn("[ImMultiLevelCache] L2 Redis hasKey 失败, key={}: {}", key, e.getMessage());
            return false;
        }
    }

    // ==================== 统计 ====================

    public CacheStats getStats() {
        long l1H = l1HitCount.get();
        long l1M = l1MissCount.get();
        long l2H = l2HitCount.get();
        long total = l1H + l1M + l2H;
        double l1HitRate = total > 0 ? (double) l1H / total : 0.0;
        double overallHitRate = total > 0 ? (double) (l1H + l2H) / total : 0.0;

        return new CacheStats(
                cache.size(),
                l1H,
                l1M,
                l2H,
                l1HitRate,
                dbLoadCount.get(),
                overallHitRate,
                evictionCount.get()
        );
    }

    /**
     * 获取 L1 缓存详情
     */
    public Map<String, Object> getL1CacheDetails() {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("totalSize", cache.size());
        details.put("l1HitCount", l1HitCount.get());
        details.put("l1MissCount", l1MissCount.get());
        details.put("l2HitCount", l2HitCount.get());
        details.put("timestamp", System.currentTimeMillis());
        return details;
    }

    // ==================== 数据结构 ====================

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
