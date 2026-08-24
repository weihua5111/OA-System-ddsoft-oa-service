package org.flowengine.im.application.dto.monitor;

/**
 * Connection Pool Statistics DTO
 * Tracks HikariCP database connection pool metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
public record ConnectionPoolStatsDTO(
    String poolName,
    int activeConnections,
    int idleConnections,
    int totalConnections,
    int maxConnections,
    int minConnections,
    double connectionUsePercent,
    long waitQueueLength,
    long threadsAwaitingConnection,
    long connectionTimeoutCount,
    long connectionCreationCount,
    long connectionUsageCount,
    double avgConnectionWaitTimeMs,
    double avgConnectionLifeTimeMs,
    long jdbcConnectionsActive,
    long jdbcConnectionsIdle,
    long jdbcConnectionsTotal,
    long jdbcConnectionsMax,
    long jdbcConnectionsMin,
    long jdbcConnectionsPending,
    double jdbcConnectionUsePercent,
    String status,
    long timestamp
) {}
