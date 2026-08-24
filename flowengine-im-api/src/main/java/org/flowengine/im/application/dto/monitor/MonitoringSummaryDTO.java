package org.flowengine.im.application.dto.monitor;

import java.util.List;
import java.util.Map;

/**
 * Monitoring Summary DTO
 * Provides an overview of all monitoring metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
public record MonitoringSummaryDTO(
    String overallStatus,
    int totalConnections,
    int activeWebSocketConnections,
    int activeSseConnections,
    double messageDeliveryRate,
    double cacheHitRate,
    double connectionPoolUsage,
    long messageQueueBacklog,
    List<AlertDTO> activeAlerts,
    Map<String, Object> systemHealth,
    long timestamp
) {}
