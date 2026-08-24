package org.flowengine.im.application.dto.monitor;

/**
 * Monitoring Alert DTO
 * Represents an alert raised by the monitoring system
 *
 * @author 陈伟华
 * @since 2026-05-10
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
