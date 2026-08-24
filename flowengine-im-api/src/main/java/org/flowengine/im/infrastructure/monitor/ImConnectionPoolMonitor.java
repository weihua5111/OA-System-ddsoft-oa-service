package org.flowengine.im.infrastructure.monitor;

import com.github.benmanes.caffeine.cache.Cache;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.application.dto.monitor.CacheStatsDTO;
import org.flowengine.im.application.dto.monitor.ConnectionPoolStatsDTO;
import org.flowengine.im.application.dto.monitor.DatabaseStatsDTO;
import org.flowengine.im.application.dto.monitor.MessageQueueStatsDTO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.OperatingSystemMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/**
 * IM Connection Pool Monitor
 * Monitors database connection pool, cache, and message queue statistics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
@Component
@Slf4j
public class ImConnectionPoolMonitor {

    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;
    private final RedisTemplate<String, Object> imRedisTemplate;
    private final Cache<String, Object> imUserInfoCache;
    private final Cache<String, Object> imGroupInfoCache;
    private final Cache<String, Object> imHotspotCache;

    public ImConnectionPoolMonitor(
            DataSource dataSource,
            @Qualifier("lettuceConnectionFactory") RedisConnectionFactory redisConnectionFactory,
            RedisTemplate<String, Object> imRedisTemplate,
            @Qualifier("imUserInfoCache") Cache<String, Object> imUserInfoCache,
            @Qualifier("imGroupInfoCache") Cache<String, Object> imGroupInfoCache,
            @Qualifier("imHotspotCache") Cache<String, Object> imHotspotCache) {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.imRedisTemplate = imRedisTemplate;
        this.imUserInfoCache = imUserInfoCache;
        this.imGroupInfoCache = imGroupInfoCache;
        this.imHotspotCache = imHotspotCache;
    }

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(
            1,
            Thread.ofVirtual().name("im-pool-monitor-").factory()
    );

    private final Map<String, long[]> hitMissCounters = new ConcurrentHashMap<>();
    private final Map<String, long[]> opsCounters = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        hitMissCounters.put("userInfoCache", new long[]{0, 0});
        hitMissCounters.put("groupInfoCache", new long[]{0, 0});
        hitMissCounters.put("hotspotCache", new long[]{0, 0});

        opsCounters.put("redisGet", new long[]{0, 0});
        opsCounters.put("redisSet", new long[]{0, 0});
        opsCounters.put("streamPush", new long[]{0, 0});
        opsCounters.put("streamRead", new long[]{0, 0});

        scheduler.scheduleAtFixedRate(this::collectMetrics, 10, 30, TimeUnit.SECONDS);

        log.info("[IM-PoolMonitor] Connection pool monitor initialized");
    }

    private void collectMetrics() {
        try {
            Runtime runtime = Runtime.getRuntime();
            if (runtime.totalMemory() > 0) {
                log.debug("[IM-PoolMonitor] Memory usage: {}MB / {}MB",
                        (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024,
                        runtime.maxMemory() / 1024 / 1024);
            }
        } catch (Exception e) {
            log.warn("[IM-PoolMonitor] Failed to collect metrics: {}", e.getMessage());
        }
    }

    /**
     * Get HikariCP connection pool statistics
     */
    public ConnectionPoolStatsDTO getConnectionPoolStats() {
        try {
            HikariPoolMXBean poolMXBean = null;
            int activeConnections = 0;
            int idleConnections = 0;
            int totalConnections = 0;
            int maxConnections = 0;
            int minConnections = 0;
            long waitQueueLength = 0;
            long threadsAwaiting = 0;
            long connectionTimeouts = 0;
            long connectionsCreated = 0;
            long connectionsUsed = 0;

            if (dataSource instanceof HikariDataSource hikariDS) {
                poolMXBean = hikariDS.getHikariPoolMXBean();
                if (poolMXBean != null) {
                    activeConnections = poolMXBean.getActiveConnections();
                    idleConnections = poolMXBean.getIdleConnections();
                    totalConnections = poolMXBean.getTotalConnections();
                    maxConnections = hikariDS.getMaximumPoolSize();
                    minConnections = hikariDS.getMinimumIdle();
                    waitQueueLength = poolMXBean.getThreadsAwaitingConnection();
                }
            } else {
                totalConnections = maxConnections = minConnections = 10;
            }

            double usePercent = maxConnections > 0
                    ? (double) activeConnections / maxConnections * 100
                    : 0;

            return new ConnectionPoolStatsDTO(
                    "HikariPool-IM",
                    activeConnections,
                    idleConnections,
                    totalConnections,
                    maxConnections,
                    minConnections,
                    usePercent,
                    waitQueueLength,
                    threadsAwaiting,
                    connectionTimeouts,
                    connectionsCreated,
                    connectionsUsed,
                    0,
                    0,
                    activeConnections,
                    idleConnections,
                    totalConnections,
                    maxConnections,
                    0,
                    0,
                    usePercent,
                    determinePoolStatus(usePercent),
                    System.currentTimeMillis()
            );

        } catch (Exception e) {
            log.error("[IM-PoolMonitor] Failed to get connection pool stats: {}", e.getMessage());
            return createDefaultConnectionPoolStats();
        }
    }

    /**
     * Get database query statistics
     */
    public DatabaseStatsDTO getDatabaseStats() {
        try {
            HikariPoolMXBean poolMXBean = null;
            int active = 0;
            int idle = 0;
            int max = 0;

            if (dataSource instanceof HikariDataSource hikariDS) {
                active = hikariDS.getHikariPoolMXBean().getActiveConnections();
                idle = hikariDS.getHikariPoolMXBean().getIdleConnections();
                max = hikariDS.getMaximumPoolSize();
            } else {
                max = 10;
            }

            return new DatabaseStatsDTO(
                    active,
                    idle,
                    max,
                    0,
                    0,
                    0
            );

        } catch (Exception e) {
            log.error("[IM-PoolMonitor] Failed to get database stats: {}", e.getMessage());
            return new DatabaseStatsDTO(0, 0, 10, 0, 0, 0);
        }
    }

    /**
     * Get Caffeine cache statistics
     */
    public List<CacheStatsDTO> getCacheStats() {
        List<CacheStatsDTO> stats = new ArrayList<>();

        stats.add(extractCaffeineCacheStats("userInfoCache", imUserInfoCache));
        stats.add(extractCaffeineCacheStats("groupInfoCache", imGroupInfoCache));
        stats.add(extractCaffeineCacheStats("hotspotCache", imHotspotCache));

        return stats;
    }

    private CacheStatsDTO extractCaffeineCacheStats(String name, Cache<String, Object> cache) {
        try {
            var stats = cache.stats();
            long hitCount = stats.hitCount();
            long missCount = stats.missCount();
            long total = hitCount + missCount;
            double hitRate = total > 0 ? (double) hitCount / total * 100 : 0;

            return new CacheStatsDTO(
                    name,
                    "Caffeine",
                    hitCount,
                    missCount,
                    hitRate,
                    stats.evictionCount(),
                    cache.estimatedSize(),
                    0,
                    0L,
                    0,
                    0,
                    0,
                    System.currentTimeMillis()
            );
        } catch (Exception e) {
            log.warn("[IM-PoolMonitor] Failed to get cache stats for {}: {}", name, e.getMessage());
            return new CacheStatsDTO(name, "Caffeine", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, System.currentTimeMillis());
        }
    }

    /**
     * Get Redis connection statistics
     */
    public org.flowengine.im.application.dto.monitor.RedisStatsDTO getRedisStats() {
        try {
            String pong = (String) imRedisTemplate.execute((RedisCallback<String>) (connection) -> {
                return connection.commands().ping();
            });
            String status = (pong != null) ? "connected" : "disconnected";

            long connectedClients = 0;
            long usedMemoryKb = 0;
            long connectedSlaves = 0;
            long opsPerSec = 0;
            try {
                String info = (String) imRedisTemplate.execute((RedisCallback<String>) (connection) -> {
                    return new String(connection.commands().echo("INFO".getBytes()));
                });
                if (info != null && info.contains("connected_clients")) {
                    connectedClients = parseInfoValue(info, "connected_clients");
                    usedMemoryKb = parseInfoValue(info, "used_memory") / 1024;
                    connectedSlaves = parseInfoValue(info, "connected_slaves");
                    opsPerSec = parseInfoValue(info, "instantaneous_ops_per_sec");
                }
            } catch (Exception ignored) {}

            return new org.flowengine.im.application.dto.monitor.RedisStatsDTO(
                    connectedClients,
                    usedMemoryKb,
                    connectedSlaves,
                    opsPerSec,
                    0,
                    status
            );
        } catch (Exception e) {
            log.warn("[IM-PoolMonitor] Failed to get Redis stats: {}", e.getMessage());
            return new org.flowengine.im.application.dto.monitor.RedisStatsDTO(0, 0, 0, 0, 0, "disconnected");
        }
    }

    private long parseInfoValue(String info, String key) {
        try {
            for (String line : info.split("\n")) {
                if (line.startsWith(key + ":")) {
                    return Long.parseLong(line.split(":")[1].trim());
                }
            }
        } catch (Exception ignored) {}
        return 0;
    }

    /**
     * Get system memory statistics
     */
    public org.flowengine.im.application.dto.monitor.SystemStatsDTO getSystemStats() {
        try {
            Runtime runtime = Runtime.getRuntime();
            MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
            OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();

            long totalMemory = runtime.totalMemory() / 1024 / 1024;
            long freeMemory = runtime.freeMemory() / 1024 / 1024;
            long usedMemory = totalMemory - freeMemory;
            long maxMemory = runtime.maxMemory() / 1024 / 1024;
            double memoryUsage = maxMemory > 0 ? (double) usedMemory / maxMemory * 100 : 0;

            return new org.flowengine.im.application.dto.monitor.SystemStatsDTO(
                    totalMemory,
                    usedMemory,
                    freeMemory,
                    maxMemory,
                    memoryUsage,
                    runtime.availableProcessors(),
                    0,
                    memoryUsage > 80 ? "WARNING" : "OK"
            );
        } catch (Exception e) {
            log.error("[IM-PoolMonitor] Failed to get system stats: {}", e.getMessage());
            return new org.flowengine.im.application.dto.monitor.SystemStatsDTO(0, 0, 0, 0, 0, 0, 0, "ERROR");
        }
    }

    /**
     * Record cache hit for monitoring
     */
    public void recordCacheHit(String cacheName) {
        hitMissCounters.computeIfAbsent(cacheName, k -> new long[]{0, 0})[0]++;
    }

    /**
     * Record cache miss for monitoring
     */
    public void recordCacheMiss(String cacheName) {
        hitMissCounters.computeIfAbsent(cacheName, k -> new long[]{0, 0})[1]++;
    }

    /**
     * Record Redis operation for monitoring
     */
    public void recordRedisOperation(String operation) {
        opsCounters.computeIfAbsent(operation, k -> new long[]{0, 0})[0]++;
    }

    private String determinePoolStatus(double usagePercent) {
        if (usagePercent > 90) {
            return "CRITICAL";
        } else if (usagePercent > 70) {
            return "WARNING";
        }
        return "HEALTHY";
    }

    private ConnectionPoolStatsDTO createDefaultConnectionPoolStats() {
        return new ConnectionPoolStatsDTO(
                "HikariPool-IM",
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0,
                0, 0, 0, 0, 0,
                0, 0,
                "UNKNOWN",
                System.currentTimeMillis()
        );
    }

    @PreDestroy
    public void destroy() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("[IM-PoolMonitor] Connection pool monitor shut down");
    }
}
