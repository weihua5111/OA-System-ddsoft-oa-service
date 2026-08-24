package org.flowengine.im.application.dto.monitor;

import java.util.Map;

/**
 * IM Module Performance Metrics DTO
 * Aggregates all performance metrics for the IM module
 *
 * @author 陈伟华
 * @since 2026-05-10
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
