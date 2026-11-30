package org.flowengine.im.application.dto.monitor;

/**
 * Message Queue Statistics DTO
 * Tracks Redis Stream message queue metrics
 *
 */
public record MessageQueueStatsDTO(
    String streamKey,
    String consumerGroup,
    long messageCount,
    long pendingCount,
    long consumerCount,
    long avgLatencyMs,
    long minLatencyMs,
    long maxLatencyMs,
    long processedPerSecond,
    long failedPerSecond,
    long retryCount,
    String lastProcessedMessageId,
    String status,
    long timestamp
) {}
