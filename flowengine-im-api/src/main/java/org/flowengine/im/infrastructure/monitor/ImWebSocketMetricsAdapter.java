package org.flowengine.im.infrastructure.monitor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * WebSocket Metrics Adapter
 * Bridges to existing ImWebSocketMetrics service for metrics collection
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ImWebSocketMetricsAdapter {

    private final org.flowengine.infrastructure.im.config.ImWebSocketMetrics webSocketMetrics;

    /**
     * Get active WebSocket connections
     */
    public int getActiveWebSocketConnections() {
        return webSocketMetrics.getActiveWebSocketConnections();
    }

    /**
     * Get active SSE connections
     */
    public int getActiveSseConnections() {
        return webSocketMetrics.getActiveSseConnections();
    }

    /**
     * Get total active connections
     */
    public int getTotalActiveConnections() {
        return webSocketMetrics.getTotalActiveConnections();
    }

    /**
     * Record WebSocket connection success
     */
    public void onWebSocketConnectionSuccess() {
        webSocketMetrics.onWebSocketConnectionSuccess();
    }

    /**
     * Record WebSocket connection failed
     */
    public void onWebSocketConnectionFailed(String reason) {
        webSocketMetrics.onWebSocketConnectionFailed(reason);
    }

    /**
     * Record WebSocket connection closed
     */
    public void onWebSocketConnectionClosed() {
        webSocketMetrics.onWebSocketConnectionClosed();
    }

    /**
     * Record SSE connection success
     */
    public void onSseConnectionSuccess(String userId) {
        webSocketMetrics.onSseConnectionSuccess(userId);
    }

    /**
     * Record SSE connection failed
     */
    public void onSseConnectionFailed(String userId, Throwable cause) {
        webSocketMetrics.onSseConnectionFailed(userId, cause);
    }

    /**
     * Record SSE connection closed
     */
    public void onSseConnectionClosed(String userId) {
        webSocketMetrics.onSseConnectionClosed(userId);
    }

    /**
     * Record push success
     */
    public void onPushSuccess(String userId) {
        webSocketMetrics.onPushSuccess(userId);
    }

    /**
     * Record push failed
     */
    public void onPushFailed(String userId, Throwable cause) {
        webSocketMetrics.onPushFailed(userId, cause);
    }

    /**
     * Get metrics snapshot
     */
    public org.flowengine.infrastructure.im.config.ImWebSocketMetrics.ImMetricsSnapshot getSnapshot() {
        return webSocketMetrics.getSnapshot();
    }
}
