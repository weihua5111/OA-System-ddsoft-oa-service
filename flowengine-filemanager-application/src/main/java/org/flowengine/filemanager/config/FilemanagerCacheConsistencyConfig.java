package org.flowengine.filemanager.config;

import com.github.benmanes.caffeine.cache.Cache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 文件管理模块缓存一致性配置
 * <p>
 * 高性能约束（JDK 25 + 多级缓存）：
 * - 缓存失效策略：基于事件驱动的自动失效
 * - 缓存预热：系统启动时预热热点数据
 * - 缓存监控：实时监控缓存命中率和一致性
 * <p>
 * 配置开关：flowengine.filemanager.cache-consistency.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260910-新增：缓存一致性管理机制
 */
@Slf4j
@EnableScheduling
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.filemanager.cache-consistency", name = "enabled", havingValue = "true", matchIfMissing = false)
public class FilemanagerCacheConsistencyConfig {

    @Value("${flowengine.filemanager.cache-consistency.preload.enabled:true}")
    private boolean preloadEnabled;

    @Value("${flowengine.filemanager.cache-consistency.monitor.enabled:true}")
    private boolean monitorEnabled;

    @Value("${flowengine.filemanager.cache-consistency.monitor.interval:60000}")
    private long monitorInterval;

    @Bean("filemanagerCacheConsistencyManager")
    public FilemanagerCacheConsistencyManager filemanagerCacheConsistencyManager(
            @Qualifier("filemanagerRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            @Qualifier("filemanagerFileRecordCache") Cache<String, Object> fileRecordCache,
            @Qualifier("filemanagerFileAuthCache") Cache<String, Object> fileAuthCache) {
        return new FilemanagerCacheConsistencyManager(redisTemplate, fileRecordCache, fileAuthCache, 
            preloadEnabled, monitorEnabled, monitorInterval);
    }

    /**
     * 缓存一致性管理器
     */
    @Component
    @ConditionalOnProperty(prefix = "flowengine.filemanager.cache-consistency", name = "enabled", havingValue = "true", matchIfMissing = false)
    public static class FilemanagerCacheConsistencyManager {

        private final RedisTemplate<String, Object> redisTemplate;
        private final Cache<String, Object> fileRecordCache;
        private final Cache<String, Object> fileAuthCache;
        private final boolean preloadEnabled;
        private final boolean monitorEnabled;
        private final long monitorInterval;

        // 缓存统计信息
        private final Map<String, CacheStats> cacheStatsMap = new ConcurrentHashMap<>();
        private final AtomicLong totalEvictions = new AtomicLong(0);
        private final AtomicLong totalInvalidations = new AtomicLong(0);

        public FilemanagerCacheConsistencyManager(RedisTemplate<String, Object> redisTemplate,
                                                Cache<String, Object> fileRecordCache,
                                                Cache<String, Object> fileAuthCache,
                                                boolean preloadEnabled,
                                                boolean monitorEnabled,
                                                long monitorInterval) {
            this.redisTemplate = redisTemplate;
            this.fileRecordCache = fileRecordCache;
            this.fileAuthCache = fileAuthCache;
            this.preloadEnabled = preloadEnabled;
            this.monitorEnabled = monitorEnabled;
            this.monitorInterval = monitorInterval;

            // 初始化缓存统计
            cacheStatsMap.put("fileRecord", new CacheStats());
            cacheStatsMap.put("fileAuth", new CacheStats());
            cacheStatsMap.put("redis", new CacheStats());

            if (preloadEnabled) {
                preloadCache();
            }

            log.info("[Filemanager] 缓存一致性管理器初始化完成: preload={}, monitor={}", 
                preloadEnabled, monitorEnabled);
        }

        /**
         * 缓存预热
         * 预加载热点数据到缓存
         */
        private void preloadCache() {
            log.info("[Filemanager] 开始缓存预热...");
            long startTime = System.currentTimeMillis();

            try {
                // 预热文件记录缓存（示例：最近访问的文件）
                preloadRecentFiles();

                // 预热文件权限缓存（示例：常用权限）
                preloadCommonPermissions();

                long duration = System.currentTimeMillis() - startTime;
                log.info("[Filemanager] 缓存预热完成，耗时: {}ms", duration);

            } catch (Exception e) {
                log.error("[Filemanager] 缓存预热失败", e);
            }
        }

        /**
         * 预热最近访问的文件
         */
        private void preloadRecentFiles() {
            try {
                // 这里可以调用 Service 获取最近访问的文件列表
                // 然后预热到本地缓存
                log.info("[Filemanager] 预热最近访问文件缓存...");
                // 实际实现需要注入相应的 Service
            } catch (Exception e) {
                log.error("[Filemanager] 预热最近访问文件失败", e);
            }
        }

        /**
         * 预热常用权限
         */
        private void preloadCommonPermissions() {
            try {
                // 这里可以调用 Service 获取常用权限配置
                // 然后预热到本地缓存
                log.info("[Filemanager] 预热常用权限缓存...");
                // 实际实现需要注入相应的 Service
            } catch (Exception e) {
                log.error("[Filemanager] 预热常用权限失败", e);
            }
        }

        /**
         * 失效文件相关缓存
         * @param fileId 文件ID
         */
        public void invalidateFileCache(Long fileId) {
            if (fileId == null) {
                return;
            }

            String fileKey = "file:" + fileId;
            
            // 失效本地缓存
            fileRecordCache.invalidate(fileKey);
            fileAuthCache.invalidate(fileKey);
            
            // 失效 Redis 缓存
            String redisKey = "filemanager:file:detail:" + fileId;
            redisTemplate.delete(redisKey);
            
            // 失效相关列表缓存
            invalidateRelatedListCaches(fileId);

            totalInvalidations.incrementAndGet();
            cacheStatsMap.get("fileRecord").recordInvalidation();
            cacheStatsMap.get("fileAuth").recordInvalidation();
            cacheStatsMap.get("redis").recordInvalidation();

            log.debug("[Filemanager] 失效文件缓存: fileId={}", fileId);
        }

        /**
         * 失效用户相关缓存
         * @param userId 用户ID
         */
        public void invalidateUserCache(String userId) {
            if (userId == null) {
                return;
            }

            // 失效用户相关的收藏、最近访问等缓存
            String favoriteKey = "filemanager:favorite:" + userId;
            String recentKey = "filemanager:recent:" + userId;
            
            redisTemplate.delete(favoriteKey);
            redisTemplate.delete(recentKey);

            log.debug("[Filemanager] 失效用户缓存: userId={}", userId);
        }

        /**
         * 失效相关列表缓存
         * @param fileId 文件ID
         */
        private void invalidateRelatedListCaches(Long fileId) {
            // 失效可能包含该文件的列表缓存
            // 例如：父目录的子文件列表、搜索结果等
            String listKeyPattern = "filemanager:file:list:*";
            
            // 使用 Redis 的 SCAN 命令查找匹配的 key 并删除
            // 避免使用 KEYS 命令，防止阻塞 Redis
            try {
                java.util.List<String> keysToDelete = new java.util.ArrayList<>();
                redisTemplate.execute((org.springframework.data.redis.core.RedisCallback<Void>) connection -> {
                    ScanOptions options = ScanOptions.scanOptions()
                        .match(listKeyPattern)
                        .count(100)
                        .build();
                    
                    try (org.springframework.data.redis.core.Cursor<byte[]> cursor = connection.scan(options)) {
                        while (cursor.hasNext()) {
                            String key = new String(cursor.next());
                            keysToDelete.add(key);
                        }
                    }
                    return null;
                });
                
                if (!keysToDelete.isEmpty()) {
                    redisTemplate.delete(keysToDelete);
                    log.debug("[Filemanager] 失效相关列表缓存: fileId={}, count={}", fileId, keysToDelete.size());
                }
            } catch (Exception e) {
                log.warn("[Filemanager] 失效相关列表缓存失败: fileId={}", fileId, e);
            }
        }

        /**
         * 批量失效缓存
         * @param fileIds 文件ID列表
         */
        public void batchInvalidateFileCache(java.util.List<Long> fileIds) {
            if (fileIds == null || fileIds.isEmpty()) {
                return;
            }

            log.info("[Filemanager] 批量失效缓存: count={}", fileIds.size());
            
            for (Long fileId : fileIds) {
                invalidateFileCache(fileId);
            }
        }

        /**
         * 监控缓存状态
         * 定期检查缓存命中率和一致性
         */
        @Scheduled(fixedDelayString = "${flowengine.filemanager.cache-consistency.monitor.interval:60000}")
        public void monitorCacheStatus() {
            if (!monitorEnabled) {
                return;
            }

            try {
                // 监控本地缓存状态
                monitorLocalCache(fileRecordCache, "fileRecord");
                monitorLocalCache(fileAuthCache, "fileAuth");

                // 监控 Redis 缓存状态
                monitorRedisCache();

                // 记录总体统计
                logCacheStats();

            } catch (Exception e) {
                log.error("[Filemanager] 监控缓存状态失败", e);
            }
        }

        /**
         * 监控本地缓存状态
         */
        private void monitorLocalCache(Cache<String, Object> cache, String cacheName) {
            CacheStats stats = cacheStatsMap.get(cacheName);
            if (stats == null) {
                return;
            }

            com.github.benmanes.caffeine.cache.stats.CacheStats caffeineStats = cache.stats();
            
            stats.updateStats(
                caffeineStats.hitCount(),
                caffeineStats.missCount(),
                caffeineStats.evictionCount(),
                cache.estimatedSize()
            );

            double hitRate = caffeineStats.hitRate();
            if (hitRate < 0.5) {
                log.warn("[Filemanager] 缓存命中率偏低: cacheName={}, hitRate={}", 
                    cacheName, String.format("%.2f%%", hitRate * 100));
            }
        }

        /**
         * 监控 Redis 缓存状态
         */
        private void monitorRedisCache() {
            try {
                // 获取 Redis 基本信息
                java.util.Properties info = redisTemplate.getConnectionFactory().getConnection().info("stats");
                CacheStats stats = cacheStatsMap.get("redis");
                
                // 解析 Redis info 统计信息
                // 这里简化处理，实际应该解析 info 字符串
                stats.updateFromRedisInfo(info.toString());

            } catch (Exception e) {
                log.error("[Filemanager] 监控 Redis 缓存状态失败", e);
            }
        }

        /**
         * 记录缓存统计信息
         */
        private void logCacheStats() {
            log.info("[Filemanager] 缓存统计 - 总失效次数: {}, 总驱逐次数: {}", 
                totalInvalidations.get(), totalEvictions.get());

            for (Map.Entry<String, CacheStats> entry : cacheStatsMap.entrySet()) {
                CacheStats stats = entry.getValue();
                log.info("[Filemanager] 缓存统计 - {}: hits={}, misses={}, hitRate={:.2f}%, evictions={}, size={}", 
                    entry.getKey(),
                    stats.getHitCount(),
                    stats.getMissCount(),
                    stats.getHitRate() * 100,
                    stats.getEvictionCount(),
                    stats.getSize());
            }
        }

        /**
         * 获取缓存统计信息
         */
        public Map<String, Object> getCacheStats() {
            Map<String, Object> result = new java.util.HashMap<>();
            result.put("totalInvalidations", totalInvalidations.get());
            result.put("totalEvictions", totalEvictions.get());
            result.put("cacheStats", cacheStatsMap);
            result.put("lastUpdateTime", LocalDateTime.now());
            return result;
        }

        /**
         * 缓存统计信息
         */
        public static class CacheStats {
            private long hitCount;
            private long missCount;
            private long evictionCount;
            private long size;
            private long invalidationCount;

            public void updateStats(long hits, long misses, long evictions, long cacheSize) {
                this.hitCount = hits;
                this.missCount = misses;
                this.evictionCount = evictions;
                this.size = cacheSize;
            }

            public void updateFromRedisInfo(String redisInfo) {
                // 解析 Redis info 统计信息
                // 这里简化处理
            }

            public void recordInvalidation() {
                this.invalidationCount++;
            }

            public double getHitRate() {
                long total = hitCount + missCount;
                return total == 0 ? 0 : (double) hitCount / total;
            }

            // getters
            public long getHitCount() { return hitCount; }
            public long getMissCount() { return missCount; }
            public long getEvictionCount() { return evictionCount; }
            public long getSize() { return size; }
            public long getInvalidationCount() { return invalidationCount; }
        }
    }
}