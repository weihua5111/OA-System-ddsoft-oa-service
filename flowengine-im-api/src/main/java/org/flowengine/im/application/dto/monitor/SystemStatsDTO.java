package org.flowengine.im.application.dto.monitor;

/**
 * System Statistics DTO
 * Tracks JVM and system resource metrics
 *
 */
public record SystemStatsDTO(
    long totalMemoryMb,
    long usedMemoryMb,
    long freeMemoryMb,
    long maxMemoryMb,
    double memoryUsagePercent,
    int availableProcessors,
    double cpuUsagePercent,
    String status
) {}
