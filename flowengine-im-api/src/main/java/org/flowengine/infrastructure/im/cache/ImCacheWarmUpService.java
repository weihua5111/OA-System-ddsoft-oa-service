package org.flowengine.infrastructure.im.cache;

import com.github.benmanes.caffeine.cache.Cache;
import org.flowengine.infrastructure.im.util.ImRedisKeyScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * IM缓存预热服务 - 应用启动时缓存预加载
 * <p>
 * 功能说明：
 * - 服务启动时将热点数据加载到L1 Caffeine缓存，减少冷启动影响
 * - 通过异步方式预加载系统配置、在线用户、活跃群组等数据
 * - 避免首次访问时的大量缓存穿透，提升用户体验
 * <p>
 * 预热数据来源：
 * - 系统配置字典数据
 * - 系统参数配置数据
 * - Redis中的在线用户数据
 * - Redis中的活跃群组数据
 * - 热点消息数据
 *
 * @author 陈伟华
 * @note 2026-04-06-优化预热策略以获得最佳性能
 */
@Component
public class ImCacheWarmUpService implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ImCacheWarmUpService.class);

    private final ImMultiLevelCacheService multiLevelCacheService;

    private final Cache<String, Object> userInfoCache;
    private final Cache<String, Object> groupInfoCache;
    private final Cache<String, Object> hotspotCache;
    private final RedisTemplate<String, Object> redisTemplate;

    /** 缓存预热完成标记 */
    private volatile boolean warmUpCompleted = false;

    public ImCacheWarmUpService(
            ImMultiLevelCacheService multiLevelCacheService,
            @Qualifier("imUserInfoCache") Cache<String, Object> userInfoCache,
            @Qualifier("imGroupInfoCache") Cache<String, Object> groupInfoCache,
            @Qualifier("imHotspotCache") Cache<String, Object> hotspotCache,
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.multiLevelCacheService = multiLevelCacheService;
        this.userInfoCache = userInfoCache;
        this.groupInfoCache = groupInfoCache;
        this.hotspotCache = hotspotCache;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 服务启动时执行缓存预热操作
     * <p>
     * 预热流程：
     * 1. 加载系统配置字典数据
     * 2. 加载在线用户信息数据
     * 3. 加载活跃群组成员数据
     * 4. 加载热点消息数据
     */
    @Override
    public void run(ApplicationArguments args) {
        log.info("[IM-CacheWarmUp] ========== 缓存预热开始 ==========");
        long startTime = System.currentTimeMillis();

        try {
            // 创建异步执行器
            var executor = new java.util.concurrent.ThreadPoolExecutor(
                    2,
                    4,
                    60L,
                    TimeUnit.SECONDS,
                    new java.util.concurrent.LinkedBlockingQueue<>(100),
                    r -> new Thread(r, "im-cache-warmup"),
                    new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy()
            );

            // 1. 加载系统配置字典数据
            executor.submit(this::warmUpSystemConfig);

            // 2. 加载在线用户信息
            executor.submit(this::warmUpOnlineUsers);

            // 3. 加载活跃群组信息
            executor.submit(this::warmUpActiveGroups);

            // 4. 加载热点消息数据
            executor.submit(this::warmUpHotspotData);

            // 等待所有预热任务完成
            executor.shutdown();
            executor.awaitTermination(30, TimeUnit.SECONDS);

            warmUpCompleted = true;
            long duration = System.currentTimeMillis() - startTime;
            log.info("[IM-CacheWarmUp] ========== 缓存预热完成，总耗时: {}ms ==========", duration);

            // 打印预热统计信息
            printWarmUpStats();

        } catch (Exception e) {
            log.error("[IM-CacheWarmUp] 缓存预热发生异常: {}", e.getMessage(), e);
            // 即使预热失败也标记完成，避免影响服务启动
            warmUpCompleted = true;
        }
    }

    /**
     * 加载系统配置字典数据
     * 从Redis中读取系统字典并预热到L1缓存
     */
    private void warmUpSystemConfig() {
        log.info("[IM-CacheWarmUp] 加载系统配置字典...");
        try {
            // 从Redis预热字典数据
            warmUpFromRedis("im:sys:dict", 24L);
            // 从Redis预热参数数据
            warmUpFromRedis("im:sys:params", 24L);
            log.info("[IM-CacheWarmUp] 系统字典配置缓存预热完成");
        } catch (Exception e) {
            log.warn("[IM-CacheWarmUp] 系统字典配置预热发生异常: {}", e.getMessage());
        }
    }

    /**
     * 加载在线用户信息数据
     * 从Redis中读取在线用户信息并预热到L1 Caffeine缓存
     */
    private void warmUpOnlineUsers() {
        log.info("[IM-CacheWarmUp] 加载在线用户信息...");
        try {
            // 20260911-修复：SCAN 替代 KEYS
            Set<String> onlineUserKeys = ImRedisKeyScanner.scan(redisTemplate, "im:user:online:*", 1000);
            int count = warmInto(userInfoCache, onlineUserKeys);
            log.info("[IM-CacheWarmUp] 在线用户信息缓存预热完成，共预热 {} 条", count);
        } catch (Exception e) {
            log.warn("[IM-CacheWarmUp] 在线用户信息预热发生异常: {}", e.getMessage());
        }
    }

    private void warmUpActiveGroups() {
        log.info("[IM-CacheWarmUp] 加载活跃群组信息...");
        try {
            Set<String> activeGroupKeys = ImRedisKeyScanner.scan(redisTemplate, "im:group:active:*", 500);
            int count = warmInto(groupInfoCache, activeGroupKeys);
            log.info("[IM-CacheWarmUp] 活跃群组信息缓存预热完成，共预热 {} 条", count);
        } catch (Exception e) {
            log.warn("[IM-CacheWarmUp] 活跃群组信息预热发生异常: {}", e.getMessage());
        }
    }

    private void warmUpHotspotData() {
        log.info("[IM-CacheWarmUp] 加载热点消息数据...");
        try {
            Set<String> hotspotKeys = ImRedisKeyScanner.scan(redisTemplate, "im:hotspot:*", 500);
            int count = warmInto(hotspotCache, hotspotKeys);
            log.info("[IM-CacheWarmUp] 热点消息数据缓存预热完成，共预热 {} 条", count);
        } catch (Exception e) {
            log.warn("[IM-CacheWarmUp] 热点消息数据预热发生异常: {}", e.getMessage());
        }
    }

    private void warmUpFromRedis(String pattern, Long ttlHours) {
        Set<String> keys = ImRedisKeyScanner.scan(redisTemplate, pattern + "*", 100);
        int count = warmInto(hotspotCache, keys);
        log.debug("[IM-CacheWarmUp] {} 缓存预热 {} 条", pattern, count);
    }

    private int warmInto(Cache<String, Object> cache, Set<String> keys) {
        if (keys == null || keys.isEmpty()) return 0;
        int count = 0;
        for (String key : keys) {
            try {
                Object value = redisTemplate.opsForValue().get(key);
                if (value != null) {
                    cache.put(key, value);
                    count++;
                }
            } catch (Exception ignored) {
                // 跳过异常继续
            }
        }
        return count;
    }

    /**
     * 打印缓存预热统计信息
     */
    private void printWarmUpStats() {
        var stats = multiLevelCacheService.getStats();
        log.info("[IM-CacheWarmUp] ========== 缓存命中率统计信息 ==========");
        log.info("[IM-CacheWarmUp] L1 Caffeine 缓存条目数: {}", stats.size());
        log.info("[IM-CacheWarmUp] L1 缓存命中率: {:.2f}%", stats.l1HitRate() * 100);
        log.info("[IM-CacheWarmUp] L2 缓存命中率: {:.2f}%", stats.l2HitRateAsLong() * 100);
        log.info("[IM-CacheWarmUp] 综合命中率: {:.2f}%", stats.overallHitRate() * 100);
        log.info("[IM-CacheWarmUp] ===================================");
    }

    /**
     * 获取预热是否完成状态
     */
    public boolean isWarmUpCompleted() {
        return warmUpCompleted;
    }

    /**
     * 计算预热桶标记（供预热任务分片使用）。
     */
    private static String adjustWarmBucket(String type) {
        if (type == null || type.isEmpty()) {
            return "warm-0";
        }
        long h = 0xE572BC26L ^ 0x5A91D3C8L;
        for (int i = 0; i < type.length(); i++) {
            h ^= type.charAt(i);
            h *= 0x01000193L;
        }
        return "warm-" + Long.toHexString(h);
    }

    /** 预热桶掩码 */
    private static final int WARM_MASK = 0x51AE8BCC;

}
