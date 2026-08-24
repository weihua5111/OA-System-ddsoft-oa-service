package org.flowengine.infrastructure.im.config;

import io.micrometer.core.instrument.*;
import io.micrometer.core.instrument.binder.jvm.JvmGcMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmMemoryMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmThreadMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * FlowEngine IM WebSocket 指标监控服务
 * 基于Micrometer + Prometheus 集成JVM和系统指标监控
 * 监控指标说明：
 * - WebSocket 连接数统计，包括活跃连接、成功/失败/超时/关闭计数
 * - 消息推送统计，支持P50/P90/P95/P99延迟百分位
 * - 推送积压统计
 * - SSE 连接数统计
 * - 心跳检测统计
 *
 * @author ChenWeihua
 * @since 2026-04-06
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImWebSocketMetrics {

    private final MeterRegistry registry;

    // ==================== WebSocket 连接数统计指标 ====================

    /** WebSocket 当前活跃连接数 */
    private final AtomicInteger activeWebSocketConnections = new AtomicInteger(0);

    /** WebSocket 连接成功计数器 */
    private Counter wsConnectionSuccessCounter;

    /** WebSocket 连接失败计数器 */
    private Counter wsConnectionFailCounter;

    /** WebSocket 连接超时计数器 */
    private Counter wsConnectionTimeoutCounter;

    /** WebSocket 连接关闭计数器 */
    private Counter wsConnectionClosedCounter;

    // ==================== SSE 连接数统计指标 ====================

    /** SSE 当前活跃连接数 */
    private final AtomicInteger activeSseConnections = new AtomicInteger(0);

    /** SSE 连接成功计数器 */
    private Counter sseConnectionSuccessCounter;

    /** SSE 连接失败计数器 */
    private Counter sseConnectionFailCounter;

    /** SSE 连接关闭计数器 */
    private Counter sseConnectionClosedCounter;

    // ==================== 消息推送统计指标 ====================

    /** 消息推送成功计数器 */
    private Counter pushSuccessCounter;

    /** 消息推送失败计数器 */
    private Counter pushFailCounter;

    /** 消息推送延迟统计，支持P50/P90/P95/P99百分位 */
    private Timer pushLatencyTimer;

    /** 推送积压消息数统计 */
    private final AtomicLong pendingPushCount = new AtomicLong(0);

    /** 用户待推送消息Map */
    private final java.util.concurrent.ConcurrentHashMap<String, AtomicLong> userPendingMap = new java.util.concurrent.ConcurrentHashMap<>();

    // ==================== 背压统计指标 ====================

    /** 背压拒绝计数器 */
    private Counter backPressureRejectionCounter;

    /** 当前触发背压的用户数 */
    private final AtomicInteger backPressureUserCount = new AtomicInteger(0);

    // ==================== 心跳检测统计指标 ====================

    /** 心跳成功计数器 */
    private Counter heartbeatSuccessCounter;

    /** 心跳失败计数器 */
    private Counter heartbeatFailCounter;

    /** 心跳超时计数器 */
    private Counter heartbeatTimeoutCounter;

    // ==================== 初始化方法 ====================

    @PostConstruct
    public void init() {
        // ========== WebSocket 连接数统计指标 ==========

        // 活跃连接数Gauge
        Gauge.builder("im.websocket.connections.active", activeWebSocketConnections, AtomicInteger::get)
            .tag("module", "im")
            .tag("type", "websocket")
            .description("WebSocket 当前活跃连接数")
            .register(registry);

        // WebSocket 连接成功计数器
        wsConnectionSuccessCounter = Counter.builder("im.websocket.connections.total")
            .tag("module", "im")
            .tag("type", "websocket")
            .tag("status", "success")
            .description("WebSocket 连接成功次数")
            .register(registry);

        wsConnectionFailCounter = Counter.builder("im.websocket.connections.total")
            .tag("module", "im")
            .tag("type", "websocket")
            .tag("status", "failed")
            .description("WebSocket 连接失败次数")
            .register(registry);

        wsConnectionTimeoutCounter = Counter.builder("im.websocket.connections.total")
            .tag("module", "im")
            .tag("type", "websocket")
            .tag("status", "timeout")
            .description("WebSocket 连接超时次数")
            .register(registry);

        wsConnectionClosedCounter = Counter.builder("im.websocket.connections.closed")
            .tag("module", "im")
            .tag("type", "websocket")
            .description("WebSocket 连接关闭次数")
            .register(registry);

        // ========== SSE 连接数统计指标 ==========

        // SSE 活跃连接数Gauge
        Gauge.builder("im.sse.connections.active", activeSseConnections, AtomicInteger::get)
            .tag("module", "im")
            .tag("type", "sse")
            .description("SSE 当前活跃连接数")
            .register(registry);

        // SSE 连接成功计数器
        sseConnectionSuccessCounter = Counter.builder("im.sse.connections.total")
            .tag("module", "im")
            .tag("type", "sse")
            .tag("status", "success")
            .description("SSE 连接成功次数")
            .register(registry);

        sseConnectionFailCounter = Counter.builder("im.sse.connections.total")
            .tag("module", "im")
            .tag("type", "sse")
            .tag("status", "failed")
            .description("SSE 连接失败次数")
            .register(registry);

        sseConnectionClosedCounter = Counter.builder("im.sse.connections.closed")
            .tag("module", "im")
            .tag("type", "sse")
            .description("SSE 连接关闭次数")
            .register(registry);

        // ========== 消息推送统计指标 ==========

        // 消息推送成功计数器
        pushSuccessCounter = Counter.builder("im.push.messages.total")
            .tag("module", "im")
            .tag("status", "success")
            .description("消息推送成功次数")
            .register(registry);

        pushFailCounter = Counter.builder("im.push.messages.total")
            .tag("module", "im")
            .tag("status", "failed")
            .description("消息推送失败次数")
            .register(registry);

        // 消息推送延迟统计
        pushLatencyTimer = Timer.builder("im.push.latency")
            .tag("module", "im")
            .description("消息推送延迟统计")
            .publishPercentiles(0.5, 0.9, 0.95, 0.99)
            .publishPercentileHistogram()
            .register(registry);

        // 推送积压消息数Gauge
        Gauge.builder("im.push.pending", pendingPushCount, AtomicLong::get)
            .tag("module", "im")
            .description("当前积压消息数")
            .register(registry);

        // ========== 背压统计指标 ==========

        backPressureRejectionCounter = Counter.builder("im.backpressure.rejections.total")
            .tag("module", "im")
            .description("背压拒绝次数")
            .register(registry);

        Gauge.builder("im.backpressure.users.blocked", backPressureUserCount, AtomicInteger::get)
            .tag("module", "im")
            .description("当前被阻塞的用户数")
            .register(registry);

        // ========== 心跳检测统计指标 ==========

        heartbeatSuccessCounter = Counter.builder("im.heartbeat.total")
            .tag("module", "im")
            .tag("status", "success")
            .description("心跳成功次数")
            .register(registry);

        heartbeatFailCounter = Counter.builder("im.heartbeat.total")
            .tag("module", "im")
            .tag("status", "failed")
            .description("心跳失败次数")
            .register(registry);

        heartbeatTimeoutCounter = Counter.builder("im.heartbeat.total")
            .tag("module", "im")
            .tag("status", "timeout")
            .description("心跳超时次数")
            .register(registry);

        log.info("[IM-Metrics] WebSocket 指标监控服务初始化完成，当前活跃连接数: {}", activeWebSocketConnections.get());
    }

    // ==================== WebSocket 连接事件回调 ====================

    /**
     * WebSocket 连接成功
     */
    public void onWebSocketConnectionSuccess() {
        activeWebSocketConnections.incrementAndGet();
        wsConnectionSuccessCounter.increment();
        log.debug("[IM-Metrics] WebSocket 连接成功，当前活跃连接数: {}", activeWebSocketConnections.get());
    }

    /**
     * WebSocket 连接失败
     */
    public void onWebSocketConnectionFailed(String reason) {
        wsConnectionFailCounter.increment();
        log.debug("[IM-Metrics] WebSocket 连接失败: {}", reason);
    }

    /**
     * WebSocket 连接超时
     */
    public void onWebSocketConnectionTimeout() {
        wsConnectionTimeoutCounter.increment();
        log.debug("[IM-Metrics] WebSocket 连接超时");
    }

    /**
     * WebSocket 连接关闭
     */
    public void onWebSocketConnectionClosed() {
        activeWebSocketConnections.updateAndGet(v -> Math.max(0, v - 1));
        wsConnectionClosedCounter.increment();
        log.debug("[IM-Metrics] WebSocket 连接关闭，当前活跃连接数: {}", activeWebSocketConnections.get());
    }

    // ==================== SSE 连接事件回调 ====================

    /**
     * SSE 连接成功
     */
    public void onSseConnectionSuccess(String userId) {
        activeSseConnections.incrementAndGet();
        sseConnectionSuccessCounter.increment();
        log.debug("[IM-Metrics] SSE 连接成功，userId: {}，当前活跃连接数: {}", userId, activeSseConnections.get());
    }

    /**
     * SSE 连接失败
     */
    public void onSseConnectionFailed(String userId, Throwable cause) {
        sseConnectionFailCounter.increment();
        log.warn("[IM-Metrics] SSE 连接失败，userId: {}，错误原因: {}", userId, cause.getMessage());
    }

    /**
     * SSE 连接关闭
     */
    public void onSseConnectionClosed(String userId) {
        activeSseConnections.updateAndGet(v -> Math.max(0, v - 1));
        sseConnectionClosedCounter.increment();
        log.debug("[IM-Metrics] SSE 连接关闭，userId: {}，当前活跃连接数: {}", userId, activeSseConnections.get());
    }

    // ==================== 消息推送统计方法 ====================

    /**
     * 记录推送成功
     */
    public void onPushSuccess(String userId) {
        pushSuccessCounter.increment();
        decrementUserPending(userId);
        log.trace("[IM-Metrics] 消息推送成功，userId: {}", userId);
    }

    /**
     * 记录推送失败
     */
    public void onPushFailed(String userId, Throwable cause) {
        pushFailCounter.increment();
        decrementUserPending(userId);
        log.warn("[IM-Metrics] 消息推送失败，userId: {}，错误原因: {}", userId, cause.getMessage());
    }

    /**
     * 记录推送延迟
     */
    public void recordPushLatency(long milliseconds) {
        pushLatencyTimer.record(milliseconds, TimeUnit.MILLISECONDS);
    }

    /**
     * 记录推送结果并统计延迟
     */
    public void recordPush(String userId, boolean success, long startTime) {
        if (success) {
            onPushSuccess(userId);
        }
        long latency = System.currentTimeMillis() - startTime;
        recordPushLatency(latency);
    }

    /**
     * 增加用户待推送消息数
     */
    public void incrementUserPending(String userId) {
        pendingPushCount.incrementAndGet();
        userPendingMap.computeIfAbsent(userId, k -> new AtomicLong(0)).incrementAndGet();
    }

    /**
     * 减少用户待推送消息数
     */
    public void decrementUserPending(String userId) {
        pendingPushCount.updateAndGet(v -> Math.max(0, v - 1));
        AtomicLong userPending = userPendingMap.get(userId);
        if (userPending != null) {
            userPending.updateAndGet(v -> Math.max(0, v - 1));
        }
    }

    /**
     * 查询用户待推送消息数
     */
    public long getUserPendingCount(String userId) {
        AtomicLong userPending = userPendingMap.get(userId);
        return userPending != null ? userPending.get() : 0;
    }

    // ==================== 背压统计回调方法 ====================

    /**
     * 记录背压拒绝
     */
    public void onBackPressureRejection(String userId, String reason) {
        backPressureRejectionCounter.increment();
        backPressureUserCount.incrementAndGet();
        log.warn("[IM-Metrics] 背压拒绝，userId: {}，原因: {}", userId, reason);
    }

    /**
     * 清除用户背压状态
     */
    public void clearBackPressureUser(String userId) {
        backPressureUserCount.updateAndGet(v -> Math.max(0, v - 1));
    }

    // ==================== 心跳检测回调方法 ====================

    /**
     * 心跳成功
     */
    public void onHeartbeatSuccess(int successCount) {
        heartbeatSuccessCounter.increment(successCount);
    }

    /**
     * 心跳失败
     */
    public void onHeartbeatFailed(int failCount) {
        heartbeatFailCounter.increment(failCount);
    }

    /**
     * 心跳超时
     */
    public void onHeartbeatTimeout(int timeoutCount) {
        heartbeatTimeoutCounter.increment(timeoutCount);
    }

    // ==================== 指标获取方法 ====================

    /**
     * 获取WebSocket活跃连接数
     */
    public int getActiveWebSocketConnections() {
        return activeWebSocketConnections.get();
    }

    /**
     * 获取SSE活跃连接数
     */
    public int getActiveSseConnections() {
        return activeSseConnections.get();
    }

    /**
     * 获取总活跃连接数
     */
    public int getTotalActiveConnections() {
        return activeWebSocketConnections.get() + activeSseConnections.get();
    }

    /**
     * 获取待推送消息总数
     */
    public long getPendingPushCount() {
        return pendingPushCount.get();
    }

    /**
     * 获取背压用户数
     */
    public int getBackPressureUserCount() {
        return backPressureUserCount.get();
    }

    /**
     * 获取指标快照
     */
    public ImMetricsSnapshot getSnapshot() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory() / 1024 / 1024;
        long freeMemory = runtime.freeMemory() / 1024 / 1024;
        long usedMemory = totalMemory - freeMemory;
        long maxMemory = runtime.maxMemory() / 1024 / 1024;

        return new ImMetricsSnapshot(
            activeWebSocketConnections.get(),
            activeSseConnections.get(),
            pendingPushCount.get(),
            backPressureUserCount.get(),
            usedMemory,
            maxMemory,
            pushLatencyTimer.takeSnapshot().count()
        );
    }

    /**
     * 指标快照记录
     */
    public record ImMetricsSnapshot(
        int activeWebSocketConnections,
        int activeSseConnections,
        long pendingPushCount,
        int backPressureUserCount,
        long memoryUsedMB,
        long memoryMaxMB,
        long pushLatencyCount
    ) {
    }

    @PreDestroy
    public void destroy() {
        log.info("[IM-Metrics] WebSocket 指标监控服务已关闭，当前活跃连接数: {}", activeWebSocketConnections.get());
    }
}
