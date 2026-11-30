package org.flowengine.im.application.dto.monitor;

/**
 * Monitoring Alert DTO
 * Represents an alert raised by the monitoring system
 *
 */
public record AlertDTO(
    String level,
    String category,
    String metric,
    String message,
    Object currentValue,
    Object threshold,
    long timestamp
) {}
