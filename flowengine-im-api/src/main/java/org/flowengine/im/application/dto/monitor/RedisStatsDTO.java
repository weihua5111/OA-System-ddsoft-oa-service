package org.flowengine.im.application.dto.monitor;

/**
 * Redis Statistics DTO
 * Tracks Redis connection and performance metrics
 *
 */
public record RedisStatsDTO(
    long connectedClients,
    long usedMemoryKb,
    long connectedSlaves,
    long opsPerSec,
    long rejectedConnections,
    String status
) {}
