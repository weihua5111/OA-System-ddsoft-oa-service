package org.flowengine.im.infrastructure.monitor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Push Metrics Adapter
 * Bridges to existing ImPushMetricsService for metrics collection
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ImPushMetricsAdapter {

    private final org.flowengine.infrastructure.im.config.ImPushMetricsService pushMetricsService;

    /**
     * Record push success
     */
    public void recordPushSuccess(long latencyMs) {
        pushMetricsService.recordPushSuccess(latencyMs);
    }

    /**
     * Record push failed
     */
    public void recordPushFail(Throwable cause) {
        pushMetricsService.recordPushFail(cause);
    }

    /**
     * Record push timeout
     */
    public void recordPushTimeout() {
        pushMetricsService.recordPushTimeout();
    }

    /**
     * Record push retry
     */
    public void recordPushRetry() {
        pushMetricsService.recordPushRetry();
    }

    /**
     * Get current pending message count
     */
    public long getCurrentPending() {
        return pushMetricsService.getCurrentPending();
    }

    /**
     * Get peak pending message count
     */
    public long getPeakPending() {
        return pushMetricsService.getPeakPending();
    }

    /**
     * Get metrics snapshot
     */
    public org.flowengine.infrastructure.im.config.ImPushMetricsService.PushMetricsSnapshot getSnapshot() {
        return pushMetricsService.getSnapshot();
    }

    /**
     * Get latency snapshot
     */
    public java.util.Map<String, Object> getLatencySnapshot() {
        return pushMetricsService.getLatencySnapshot();
    }
}
