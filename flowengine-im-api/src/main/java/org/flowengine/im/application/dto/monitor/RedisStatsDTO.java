package org.flowengine.im.application.dto.monitor;

/**
 * Redis Statistics DTO
 * Tracks Redis connection and performance metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
public record RedisStatsDTO(
    long connectedClients,
    long usedMemoryKb,
    long connectedSlaves,
    long opsPerSec,
    long rejectedConnections,
    String status
) {}
