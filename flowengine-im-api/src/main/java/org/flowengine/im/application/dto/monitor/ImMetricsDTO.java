package org.flowengine.im.application.dto.monitor;

import java.util.Map;

/**
 * IM Module Performance Metrics DTO
 * Aggregates all performance metrics for the IM module
 *
 */
public record ImMetricsDTO(
    WebSocketStatsDTO websocketStats,
    ConnectionPoolStatsDTO connectionPoolStats,
    MessageQueueStatsDTO messageQueueStats,
    CacheStatsDTO cacheStats,
    RedisStatsDTO redisStats,
    DatabaseStatsDTO databaseStats,
    SystemStatsDTO systemStats,
    long timestamp
) {}
