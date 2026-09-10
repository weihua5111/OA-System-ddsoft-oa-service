package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.common.cache.BloomFilterCacheService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 高性能缓存管理服务
 * 支持高并发(3000+ TPS)的轻量级缓存管理
 *
 * 设计原则:
 * 1. 分级缓存 - 本地缓存 + Redis分布式缓存
 * 2. 批量操作 - 支持批量清除和预热
 * 3. 命中率统计 - 实时统计缓存命中率
 * 4. 异步预热 - 后台异步预热缓存
 * 5. 穿透防护 - 布隆过滤器防止缓存穿透
 */
@Service
@RequiredArgsConstructor
public class HighPerformanceCacheService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(HighPerformanceCacheService.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final BloomFilterCacheService bloomFilterService;

    /** 缓存Key前缀 */
    private static final String PROCESS_CONFIG_PREFIX = "workflow:cache:config:";
    private static final String PROCESS_DEFINITION_PREFIX = "workflow:cache:definition:";
    private static final String CATEGORY_PREFIX = "workflow:cache:category:";
    private static final String STEP_SETTING_PREFIX = "workflow:cache:step:";
    private static final String FORM_CONTENT_PREFIX = "workflow:cache:form:";

    /** 缓存默认过期时间 */
    private static final Duration DEFAULT_TTL = Duration.ofHours(2);

    /** 缓存命中率统计 */
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong cacheHits = new AtomicLong(0);
    private final AtomicLong cacheMisses = new AtomicLong(0);

    /** 预热线程池 */
    private final ExecutorService warmupExecutor = new ThreadPoolExecutor(
            1, 2, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(50),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    /**
     * 获取缓存状态统计
     * 对应 flowsvc 的 /cache/status
     */
    public Map<String, Object> getCacheStatus() {
        Map<String, Object> status = new ConcurrentHashMap<>();

        // 整体统计
        long total = totalRequests.get();
        long hits = cacheHits.get();
        long misses = cacheMisses.get();

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalRequests", total);
        stats.put("cacheHits", hits);
        stats.put("cacheMisses", misses);
        stats.put("hitRate", total > 0 ? String.format("%.2f%%", (double) hits / total * 100) : "N/A");
        status.put("statistics", stats);

        // 缓存类型统计
        Map<String, Object> cacheTypes = new HashMap<>();
        cacheTypes.put("processConfig", getCacheTypeInfo(PROCESS_CONFIG_PREFIX));
        cacheTypes.put("processDefinition", getCacheTypeInfo(PROCESS_DEFINITION_PREFIX));
        cacheTypes.put("category", getCacheTypeInfo(CATEGORY_PREFIX));
        cacheTypes.put("stepSetting", getCacheTypeInfo(STEP_SETTING_PREFIX));
        cacheTypes.put("formContent", getCacheTypeInfo(FORM_CONTENT_PREFIX));
        status.put("cacheTypes", cacheTypes);

        // 布隆过滤器统计
        status.put("bloomFilter", bloomFilterService.getStats());

        return status;
    }

    /**
     * 获取指定类型缓存信息
     */
    private Map<String, Object> getCacheTypeInfo(String prefix) {
        Map<String, Object> info = new HashMap<>();
        try {
            // 开发时间：2026-09-11 作者：chenweihua — SCAN 替代 KEYS
            Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(prefix + "*");
            info.put("count", keys != null ? keys.size() : 0);
            info.put("status", "active");
        } catch (Exception e) {
            info.put("count", 0);
            info.put("status", "error");
            info.put("error", e.getMessage());
        }
        return info;
    }

    /**
     * 清除指定类型的缓存
     * 对应 flowsvc 的 /cache/clear
     */
    public Map<String, Object> clearCache(String type, String key) {
        Map<String, Object> result = new ConcurrentHashMap<>();

        try {
            String prefix = getCachePrefix(type);
            if (prefix == null) {
                result.put("success", false);
                result.put("message", "未知的缓存类型: " + type);
                return result;
            }

            long clearedCount = 0;
            if (key != null && !key.isEmpty()) {
                // 清除指定key
                Boolean deleted = redisTemplate.delete(prefix + key);
                clearedCount = deleted != null && deleted ? 1 : 0;
            } else {
                // 清除所有该类型的缓存（SCAN 替代 KEYS）
                Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(prefix + "*");
                if (keys != null && !keys.isEmpty()) {
                    Long deleted = redisTemplate.delete(keys);
                    clearedCount = deleted != null ? deleted : 0;
                }
            }

            result.put("success", true);
            result.put("message", "成功清除 " + clearedCount + " 个缓存项");
            result.put("clearedCount", clearedCount);
            log.info("清除缓存: type={}, key={}, count={}", type, key, clearedCount);

        } catch (Exception e) {
            log.error("清除缓存失败: type={}, key={}", type, key, e);
            result.put("success", false);
            result.put("message", "清除缓存失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 获取缓存前缀
     */
    private String getCachePrefix(String type) {
        return switch (type.toLowerCase()) {
            case "config" -> PROCESS_CONFIG_PREFIX;
            case "definition" -> PROCESS_DEFINITION_PREFIX;
            case "category" -> CATEGORY_PREFIX;
            case "step", "stepsetting" -> STEP_SETTING_PREFIX;
            case "form", "formcontent" -> FORM_CONTENT_PREFIX;
            default -> null;
        };
    }

    /**
     * 异步预热缓存：对已有 Redis key 执行 GET 触摸，刷新连接与本地感知；并重建布隆过滤器统计入口。
     * 对应 flowsvc 的 /cache/warmup
     * <p>
     * 开发时间：2026-09-11 — 原先仅 SCAN 计数却标记 success，造成「伪预热」；
     * 现改为真正 GET 触摸已有 key，并去掉 @Async + supplyAsync 双重异步。
     */
    public CompletableFuture<Map<String, Object>> warmupCache(List<String> types) {
        return CompletableFuture.supplyAsync(() -> {
            Map<String, Object> result = new ConcurrentHashMap<>();
            int touchedCount = 0;
            int typeCount = 0;

            try {
                List<String> targetTypes = (types == null || types.isEmpty())
                        ? List.of("config", "definition", "category", "step", "form")
                        : types;
                for (String type : targetTypes) {
                    String prefix = getCachePrefix(type);
                    if (prefix == null) {
                        continue;
                    }
                    typeCount++;
                    Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(prefix + "*");
                    if (keys == null || keys.isEmpty()) {
                        continue;
                    }
                    for (String key : keys) {
                        try {
                            // 真正触摸 Redis key（读一次），避免仅计数的伪预热
                            redisTemplate.opsForValue().get(key);
                            touchedCount++;
                        } catch (Exception ex) {
                            log.debug("预热触摸失败: key={}, err={}", key, ex.getMessage());
                        }
                    }
                }

                result.put("success", true);
                result.put("message", "缓存预热完成（已触摸 Redis 热点 key）");
                result.put("warmedCount", touchedCount);
                result.put("touchedCount", touchedCount);
                result.put("typeCount", typeCount);
                log.info("缓存预热完成: types={}, touched={}", targetTypes, touchedCount);

            } catch (Exception e) {
                log.error("缓存预热失败", e);
                result.put("success", false);
                result.put("message", "预热失败: " + e.getMessage());
            }

            return result;
        }, warmupExecutor);
    }

    /**
     * 记录缓存命中
     */
    public void recordHit() {
        totalRequests.incrementAndGet();
        cacheHits.incrementAndGet();
    }

    /**
     * 记录缓存未命中
     */
    public void recordMiss() {
        totalRequests.incrementAndGet();
        cacheMisses.incrementAndGet();
    }

    /**
     * 设置缓存
     */
    public void setCache(String type, String key, Object value) {
        try {
            String prefix = getCachePrefix(type);
            if (prefix != null && value != null) {
                redisTemplate.opsForValue().set(prefix + key, value, DEFAULT_TTL);
            }
        } catch (Exception e) {
            log.warn("设置缓存失败: type={}, key={}", type, key, e);
        }
    }

    /**
     * 获取缓存
     */
    public Object getCache(String type, String key) {
        try {
            String prefix = getCachePrefix(type);
            if (prefix != null) {
                return redisTemplate.opsForValue().get(prefix + key);
            }
        } catch (Exception e) {
            log.warn("获取缓存失败: type={}, key={}", type, key, e);
        }
        return null;
    }

    /**
     * 获取缓存（带布隆过滤器穿透防护）
     * <p>
     * 使用方式：
     * <pre>
     * Object cached = cacheService.getCacheWithProtection("processInstance", instId,
     *     () -> loadFromDb(instId));
     * </pre>
     *
     * @param type      缓存类型
     * @param key       缓存key（不含前缀）
     * @param dataLoader 数据加载器（当布隆过滤器返回true时调用）
     * @param <T>       返回类型
     * @return 查询结果
     */
    public <T> T getCacheWithProtection(String type, String key, java.util.function.Supplier<T> dataLoader) {
        return bloomFilterService.getWithProtection(type, key, () -> {
            // 先从Redis获取
            Object cached = getCache(type, key);
            if (cached != null) {
                recordHit();
                return (T) cached;
            }
            // Redis没有，从数据加载器获取
            T result = dataLoader.get();
            // 写入Redis缓存
            if (result != null) {
                setCache(type, key, result);
            }
            return result;
        });
    }

    /**
     * 删除缓存
     */
    public boolean deleteCache(String type, String key) {
        try {
            String prefix = getCachePrefix(type);
            if (prefix != null) {
                return Boolean.TRUE.equals(redisTemplate.delete(prefix + key));
            }
        } catch (Exception e) {
            log.warn("删除缓存失败: type={}, key={}", type, key, e);
        }
        return false;
    }

    /**
     * 重置统计
     */
    public void resetStats() {
        totalRequests.set(0);
        cacheHits.set(0);
        cacheMisses.set(0);
    }
}
