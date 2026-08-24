package org.flowengine.im.application.dto.monitor;

/**
 * Database Statistics DTO
 * Tracks database connection pool and query performance metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
public record DatabaseStatsDTO(
    int activeConnections,
    int idleConnections,
    int maxConnections,
    long connectionTimeoutCount,
    long connectionCreationCount,
    long connectionUsageCount
) {}
