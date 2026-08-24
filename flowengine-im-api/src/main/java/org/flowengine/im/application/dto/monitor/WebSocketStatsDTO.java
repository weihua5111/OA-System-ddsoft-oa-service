package org.flowengine.im.application.dto.monitor;

/**
 * WebSocket Connection Statistics DTO
 * Tracks WebSocket and SSE connection metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
public record WebSocketStatsDTO(
    int activeWebSocketConnections,
    int activeSseConnections,
    int totalActiveConnections,
    long webSocketConnectionsPerMinute,
    long sseConnectionsPerMinute,
    int maxConnections,
    long messageSendRate,
    double avgMessageLatencyMs,
    long totalMessagesSent,
    long websocketConnectSuccess,
    long websocketConnectFailed,
    long sseConnectSuccess,
    long sseConnectFailed,
    long heartbeatSuccess,
    long heartbeatFailed,
    String status,
    long timestamp
) {}
