package org.flowengine.im.application.dto.monitor;

/**
 * System Statistics DTO
 * Tracks JVM and system resource metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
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
