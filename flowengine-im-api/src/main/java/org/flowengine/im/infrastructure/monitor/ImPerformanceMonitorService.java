package org.flowengine.im.infrastructure.monitor;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.util.ImRedisKeyScanner;
import org.flowengine.im.application.dto.monitor.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * IM Performance Monitor Service
 * Centralized service for collecting and managing IM module performance metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 不支持 Stream 命令，必须保持 stream-enabled=false。
//   等 Redis 升级到 5.0+ 后再打开，开关位置：ruoyi-admin/src/main/resources/application.yml → flowengine.im.stream-enabled
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
@Service
public class ImPerformanceMonitorService {

    private final ImConnectionPoolMonitor connectionPoolMonitor;
    private final ImWebSocketMetricsAdapter webSocketMetricsAdapter;
    private final ImPushMetricsAdapter pushMetricsAdapter;
    private final RedisConnectionFactory redisConnectionFactory;
    private final RedisTemplate<String, Object> imRedisTemplate;

    public ImPerformanceMonitorService(
            ImConnectionPoolMonitor connectionPoolMonitor,
            ImWebSocketMetricsAdapter webSocketMetricsAdapter,
            ImPushMetricsAdapter pushMetricsAdapter,
            @Qualifier("lettuceConnectionFactory") RedisConnectionFactory redisConnectionFactory,
            RedisTemplate<String, Object> imRedisTemplate) {
        this.connectionPoolMonitor = connectionPoolMonitor;
        this.webSocketMetricsAdapter = webSocketMetricsAdapter;
        this.pushMetricsAdapter = pushMetricsAdapter;
        this.redisConnectionFactory = redisConnectionFactory;
        this.imRedisTemplate = imRedisTemplate;
    }

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(
            1,
            Thread.ofVirtual().name("im-perf-monitor-").factory()
    );

    private static final String METRICS_PREFIX = "im:metrics:";
    private static final String WEBSOCKET_METRICS = METRICS_PREFIX + "websocket:";
    private static final String SSE_METRICS = METRICS_PREFIX + "sse:";
    private static final String QUEUE_METRICS = METRICS_PREFIX + "queue:";
    private static final String ALERT_KEY = METRICS_PREFIX + "alerts:active";

    private final Map<String, LongAdder> requestCounts = new ConcurrentHashMap<>();
    private final Map<String, LongAdder> requestDurations = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> maxDurations = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> minDurations = new ConcurrentHashMap<>();
    private final Map<String, LongAdder> errorCounts = new ConcurrentHashMap<>();

    private final Map<String, AtomicInteger> connectionCounts = new ConcurrentHashMap<>();
    private final AtomicInteger peakConnections = new AtomicInteger(0);
    private final AtomicLong totalMessagesSent = new AtomicLong(0);
    private final AtomicLong totalMessagesReceived = new AtomicLong(0);

    private final List<AlertDTO> activeAlerts = Collections.synchronizedList(new ArrayList<>());

    @PostConstruct
    public void init() {
        connectionCounts.put("websocket", new AtomicInteger(0));
        connectionCounts.put("sse", new AtomicInteger(0));

        scheduler.scheduleAtFixedRate(this::collectAndStoreMetrics, 30, 60, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::cleanupExpiredMetrics, 10, 60, TimeUnit.MINUTES);
        scheduler.scheduleAtFixedRate(this::checkAlerts, 15, 30, TimeUnit.SECONDS);

        log.info("[IM-PerfMonitor] Performance monitor service initialized");
    }

    /**
     * Record API request metrics
     */
    public void recordApiMetrics(String apiName, long durationMs, boolean success) {
        String key = "api:" + apiName;

        requestCounts.computeIfAbsent(key, k -> new LongAdder()).increment();
        requestDurations.computeIfAbsent(key, k -> new LongAdder()).add(durationMs);

        maxDurations.computeIfAbsent(key, k -> new AtomicLong(0))
                .updateAndGet(current -> Math.max(current, durationMs));
        minDurations.computeIfAbsent(key, k -> new AtomicLong(Long.MAX_VALUE))
                .updateAndGet(current -> Math.min(current, durationMs));

        if (!success) {
            errorCounts.computeIfAbsent(key, k -> new LongAdder()).increment();
        }

        log.debug("[IM-PerfMonitor] API metrics recorded: name={}, duration={}ms, success={}",
                apiName, durationMs, success);
    }

    /**
     * Record WebSocket connection event
     */
    public void recordWebSocketConnect(String userId) {
        connectionCounts.get("websocket").incrementAndGet();

        int current = connectionCounts.get("websocket").get();
        peakConnections.updateAndGet(peak -> Math.max(peak, current));

        String hourKey = WEBSOCKET_METRICS + getCurrentHour();
        try {
            imRedisTemplate.opsForHash().increment(hourKey, "connects", 1);
            imRedisTemplate.expire(hourKey, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("[IM-PerfMonitor] Failed to store WS metrics: {}", e.getMessage());
        }

        log.debug("[IM-PerfMonitor] WebSocket connected: userId={}, active={}",
                userId, current);
    }

    /**
     * Record WebSocket disconnect event
     */
    public void recordWebSocketDisconnect(String userId) {
        connectionCounts.get("websocket").updateAndGet(v -> Math.max(0, v - 1));

        String hourKey = WEBSOCKET_METRICS + getCurrentHour();
        try {
            imRedisTemplate.opsForHash().increment(hourKey, "disconnects", 1);
            imRedisTemplate.expire(hourKey, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("[IM-PerfMonitor] Failed to store WS metrics: {}", e.getMessage());
        }

        log.debug("[IM-PerfMonitor] WebSocket disconnected: userId={}", userId);
    }

    /**
     * Record SSE connection event
     */
    public void recordSseConnect(String userId) {
        connectionCounts.get("sse").incrementAndGet();

        String hourKey = SSE_METRICS + getCurrentHour();
        try {
            imRedisTemplate.opsForHash().increment(hourKey, "connects", 1);
            imRedisTemplate.expire(hourKey, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("[IM-PerfMonitor] Failed to store SSE metrics: {}", e.getMessage());
        }
    }

    /**
     * Record SSE disconnect event
     */
    public void recordSseDisconnect(String userId) {
        connectionCounts.get("sse").updateAndGet(v -> Math.max(0, v - 1));
    }

    /**
     * Record message sent
     */
    public void recordMessageSent(String userId, long latencyMs) {
        totalMessagesSent.incrementAndGet();

        String hourKey = WEBSOCKET_METRICS + getCurrentHour();
        try {
            imRedisTemplate.opsForHash().increment(hourKey, "messagesSent", 1);
            imRedisTemplate.opsForHash().increment(hourKey, "totalLatency", latencyMs);
            imRedisTemplate.expire(hourKey, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("[IM-PerfMonitor] Failed to store message metrics: {}", e.getMessage());
        }
    }

    /**
     * Record message received
     */
    public void recordMessageReceived() {
        totalMessagesReceived.incrementAndGet();
    }

    /**
     * Get WebSocket connection statistics
     */
    public WebSocketStatsDTO getWebSocketStats() {
        int wsConnections = connectionCounts.getOrDefault("websocket", new AtomicInteger(0)).get();
        int sseConnections = connectionCounts.getOrDefault("sse", new AtomicInteger(0)).get();

        String hourKey = WEBSOCKET_METRICS + getCurrentHour();
        long wsConnects = 0;
        long wsDisconnects = 0;
        long messagesSent = 0;
        long totalLatency = 0;

        try {
            Object connects = imRedisTemplate.opsForHash().get(hourKey, "connects");
            Object disconnects = imRedisTemplate.opsForHash().get(hourKey, "disconnects");
            Object msgs = imRedisTemplate.opsForHash().get(hourKey, "messagesSent");
            Object latency = imRedisTemplate.opsForHash().get(hourKey, "totalLatency");

            wsConnects = connects != null ? Long.parseLong(connects.toString()) : 0;
            wsDisconnects = disconnects != null ? Long.parseLong(disconnects.toString()) : 0;
            messagesSent = msgs != null ? Long.parseLong(msgs.toString()) : 0;
            totalLatency = latency != null ? Long.parseLong(latency.toString()) : 0;
        } catch (Exception e) {
            log.warn("[IM-PerfMonitor] Failed to get WS hour stats: {}", e.getMessage());
        }

        double avgLatency = messagesSent > 0 ? (double) totalLatency / messagesSent : 0;
        String status = determineConnectionStatus(wsConnections + sseConnections);

        return new WebSocketStatsDTO(
                wsConnections,
                sseConnections,
                wsConnections + sseConnections,
                wsConnects,
                0,
                peakConnections.get(),
                messagesSent,
                avgLatency,
                totalMessagesSent.get(),
                0,
                0,
                0,
                0,
                0,
                0,
                status,
                System.currentTimeMillis()
        );
    }

    /**
     * Get connection pool statistics
     */
    public ConnectionPoolStatsDTO getConnectionPoolStats() {
        return connectionPoolMonitor.getConnectionPoolStats();
    }

    /**
     * Get message queue statistics
     */
    public List<MessageQueueStatsDTO> getMessageQueueStats() {
        List<MessageQueueStatsDTO> stats = new ArrayList<>();
        List<String> streamKeys = List.of(
                "im:stream:msg:send",
                "im:stream:msg:push",
                "im:stream:msg:offline"
        );

        for (String streamKey : streamKeys) {
            try {
                Long size = imRedisTemplate.opsForStream().size(streamKey);
                stats.add(new MessageQueueStatsDTO(
                        streamKey,
                        "im-group",
                        size != null ? size : 0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        "",
                        "OK",
                        System.currentTimeMillis()
                ));
            } catch (Exception e) {
                stats.add(new MessageQueueStatsDTO(streamKey, "im-group", 0, 0, 0, 0, 0, 0, 0, 0, 0, "", "ERROR", System.currentTimeMillis()));
            }
        }

        return stats;
    }

    /**
     * Get cache statistics
     */
    public List<CacheStatsDTO> getCacheStats() {
        return connectionPoolMonitor.getCacheStats();
    }

    /**
     * Get Redis statistics
     */
    public RedisStatsDTO getRedisStats() {
        return connectionPoolMonitor.getRedisStats();
    }

    /**
     * Get database statistics
     */
    public DatabaseStatsDTO getDatabaseStats() {
        return connectionPoolMonitor.getDatabaseStats();
    }

    /**
     * Get system statistics
     */
    public SystemStatsDTO getSystemStats() {
        return connectionPoolMonitor.getSystemStats();
    }

    /**
     * Get complete metrics summary
     */
    public ImMetricsDTO getMetrics() {
        return new ImMetricsDTO(
                getWebSocketStats(),
                getConnectionPoolStats(),
                null,
                null,
                getRedisStats(),
                getDatabaseStats(),
                getSystemStats(),
                System.currentTimeMillis()
        );
    }

    /**
     * Get monitoring summary
     */
    public MonitoringSummaryDTO getMonitoringSummary() {
        WebSocketStatsDTO wsStats = getWebSocketStats();
        ConnectionPoolStatsDTO poolStats = getConnectionPoolStats();

        String overallStatus = determineOverallStatus(wsStats, poolStats);

        List<AlertDTO> alerts = new ArrayList<>();
        synchronized (activeAlerts) {
            alerts.addAll(activeAlerts);
        }

        Map<String, Object> systemHealth = new HashMap<>();
        systemHealth.put("memoryUsage", wsStats.status());
        systemHealth.put("connectionPoolUsage", poolStats.connectionUsePercent());

        return new MonitoringSummaryDTO(
                overallStatus,
                wsStats.totalActiveConnections(),
                wsStats.activeWebSocketConnections(),
                wsStats.activeSseConnections(),
                100.0,
                0.0,
                poolStats.connectionUsePercent(),
                0,
                alerts,
                systemHealth,
                System.currentTimeMillis()
        );
    }

    /**
     * Get active alerts
     */
    public List<AlertDTO> getAlerts() {
        synchronized (activeAlerts) {
            return new ArrayList<>(activeAlerts);
        }
    }

    /**
     * Get API performance rankings
     */
    public List<Map<String, Object>> getApiRankings(String sortBy, int limit) {
        List<Map<String, Object>> rankings = new ArrayList<>();

        for (Map.Entry<String, LongAdder> entry : requestCounts.entrySet()) {
            if (entry.getKey().startsWith("api:")) {
                String apiName = entry.getKey().substring(4);
                long count = entry.getValue().sum();
                long totalDuration = requestDurations.get(entry.getKey()).sum();
                long avgDuration = count > 0 ? totalDuration / count : 0;
                long errors = errorCounts.getOrDefault(entry.getKey(), new LongAdder()).sum();

                Map<String, Object> item = new HashMap<>();
                item.put("api", apiName);
                item.put("count", count);
                item.put("avgDuration", avgDuration);
                item.put("maxDuration", maxDurations.getOrDefault(entry.getKey(), new AtomicLong(0)).get());
                item.put("minDuration", minDurations.getOrDefault(entry.getKey(), new AtomicLong(0)).get());
                item.put("errors", errors);
                item.put("successRate", count > 0 ? (double) (count - errors) / count * 100 : 0);
                rankings.add(item);
            }
        }

        rankings.sort((a, b) -> {
            Object valueA = a.get(sortBy);
            Object valueB = b.get(sortBy);
            if (valueA instanceof Number && valueB instanceof Number) {
                return Double.compare(((Number) valueB).doubleValue(), ((Number) valueA).doubleValue());
            }
            return 0;
        });

        if (rankings.size() > limit) {
            return rankings.subList(0, limit);
        }
        return rankings;
    }

    private void collectAndStoreMetrics() {
        try {
            SystemStatsDTO systemStats = getSystemStats();
            log.debug("[IM-PerfMonitor] Metrics collection: memory={}MB, connections={}",
                    systemStats.usedMemoryMb(),
                    connectionCounts.get("websocket").get());
        } catch (Exception e) {
            log.error("[IM-PerfMonitor] Failed to collect metrics: {}", e.getMessage());
        }
    }

    private void cleanupExpiredMetrics() {
        try {
            int cleanedCount = 0;
            // 20260911-修复：SCAN 替代 KEYS
            var keys = ImRedisKeyScanner.scan(imRedisTemplate, METRICS_PREFIX + "*", 5000);
            for (String key : keys) {
                try {
                    String hour = key.substring(key.lastIndexOf(":") + 1);
                    if (isExpiredHour(hour)) {
                        imRedisTemplate.delete(key);
                        cleanedCount++;
                    }
                } catch (Exception ignored) {}
            }

            if (cleanedCount > 0) {
                log.info("[IM-PerfMonitor] Cleaned {} expired metrics keys", cleanedCount);
            }
        } catch (Exception e) {
            log.error("[IM-PerfMonitor] Failed to cleanup metrics: {}", e.getMessage());
        }
    }

    private void checkAlerts() {
        try {
            WebSocketStatsDTO wsStats = getWebSocketStats();
            ConnectionPoolStatsDTO poolStats = getConnectionPoolStats();

            synchronized (activeAlerts) {
                activeAlerts.clear();

                if (wsStats.totalActiveConnections() > 10000) {
                    activeAlerts.add(new AlertDTO(
                            "HIGH",
                            "connections",
                            "exceeded",
                            "Too many connections",
                            wsStats.totalActiveConnections(),
                            10000,
                            System.currentTimeMillis()
                    ));
                }

                if (poolStats.connectionUsePercent() > 90) {
                    activeAlerts.add(new AlertDTO(
                            "HIGH",
                            "connection_pool",
                            "exhausted",
                            "Connection pool nearly exhausted",
                            poolStats.connectionUsePercent(),
                            90.0,
                            System.currentTimeMillis()
                    ));
                }

                if (getSystemStats().memoryUsagePercent() > 80) {
                    activeAlerts.add(new AlertDTO(
                            "MEDIUM",
                            "memory",
                            "high_usage",
                            "Memory usage is high",
                            getSystemStats().memoryUsagePercent(),
                            80.0,
                            System.currentTimeMillis()
                    ));
                }
            }
        } catch (Exception e) {
            log.error("[IM-PerfMonitor] Failed to check alerts: {}", e.getMessage());
        }
    }

    private String getCurrentHour() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        String month = now.getMonthValue() < 10 ? "0" + now.getMonthValue() : String.valueOf(now.getMonthValue());
        String day = now.getDayOfMonth() < 10 ? "0" + now.getDayOfMonth() : String.valueOf(now.getDayOfMonth());
        String hour = now.getHour() < 10 ? "0" + now.getHour() : String.valueOf(now.getHour());
        return now.getYear() + "-" + month + "-" + day + "-" + hour;
    }

    private boolean isExpiredHour(String hour) {
        try {
            java.time.LocalDateTime hourTime = java.time.LocalDateTime.parse(hour,
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HH"));
            return hourTime.plusDays(7).isBefore(java.time.LocalDateTime.now());
        } catch (Exception e) {
            return false;
        }
    }

    private String determineConnectionStatus(int totalConnections) {
        if (totalConnections > 10000) {
            return "CRITICAL";
        } else if (totalConnections > 5000) {
            return "WARNING";
        }
        return "HEALTHY";
    }

    private String determineOverallStatus(WebSocketStatsDTO wsStats, ConnectionPoolStatsDTO poolStats) {
        if ("CRITICAL".equals(wsStats.status()) || "CRITICAL".equals(poolStats.status())) {
            return "CRITICAL";
        }
        if ("WARNING".equals(wsStats.status()) || "WARNING".equals(poolStats.status())) {
            return "WARNING";
        }
        return "HEALTHY";
    }

    @PreDestroy
    public void destroy() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("[IM-PerfMonitor] Performance monitor service shut down");
    }
}
