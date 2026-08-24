package org.flowengine.infrastructure.im.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * FlowEngine IM 消息推送统计服务
 * 统计消息推送成功/失败/超时/重试等各类指标，为性能优化提供数据支撑
 * 监控指标说明：
 * - 推送成功/失败/超时/重试计数器
 * - 推送延迟统计，支持P50/P90/P95/P99百分位
 * - 推送积压消息数统计
 * - 推送积压持续时间
 * - 批量推送统计
 * @author ChenWeihua
 * @since 2026-04-06
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImPushMetricsService {

    private final MeterRegistry registry;

    // ==================== 推送结果计数器指标 ====================

    /** 推送成功计数器 */
    private Counter pushSuccessCounter;

    /** 推送失败计数器 */
    private Counter pushFailCounter;

    /** 推送超时计数器 */
    private Counter pushTimeoutCounter;

    /** 推送重试计数器 */
    private Counter pushRetryCounter;

    /** 推送拒绝计数器 */
    private Counter pushRejectCounter;

    // ==================== 推送延迟统计指标 ====================

    /** 推送延迟计时器 */
    private Timer pushLatencyTimer;

    /** 端到端延迟计时器 */
    private Timer pushE2ELatencyTimer;

    // ==================== 积压消息数统计指标 ====================

    /** 当前积压消息数 */
    private final AtomicLong currentPendingMessages = new AtomicLong(0);

    /** 历史峰值消息数 */
    private final AtomicLong peakPendingMessages = new AtomicLong(0);

    /** 积压持续时间统计 */
    private final AtomicLong backlogDurationMs = new AtomicLong(0);

    /** 积压开始时间 */
    private volatile long backlogStartTime = 0;

    // ==================== 批量推送统计指标 ====================

    /** 批量推送成功计数器 */
    private Counter batchPushSuccessCounter;

    /** 批量推送失败计数器 */
    private Counter batchPushFailCounter;

    /** 批量大小计时器 */
    private Timer batchSizeTimer;

    // ==================== 初始化方法 ====================

    @PostConstruct
    public void init() {
        // ========== 推送结果计数器指标 ==========

        pushSuccessCounter = Counter.builder("im.push.success.total")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息推送成功次数")
            .register(registry);

        pushFailCounter = Counter.builder("im.push.fail.total")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息推送失败次数")
            .register(registry);

        pushTimeoutCounter = Counter.builder("im.push.timeout.total")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息推送超时次数")
            .register(registry);

        pushRetryCounter = Counter.builder("im.push.retry.total")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息推送重试次数")
            .register(registry);

        pushRejectCounter = Counter.builder("im.push.reject.total")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息推送被拒绝次数")
            .register(registry);

        // ========== 推送延迟统计指标 ==========

        pushLatencyTimer = Timer.builder("im.push.latency")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息推送延迟统计")
            .publishPercentiles(0.5, 0.9, 0.95, 0.99)
            .publishPercentileHistogram()
            .register(registry);

        pushE2ELatencyTimer = Timer.builder("im.push.e2e.latency")
            .tag("module", "im")
            .tag("type", "push")
            .description("消息端到端延迟统计")
            .publishPercentiles(0.5, 0.9, 0.95, 0.99)
            .publishPercentileHistogram()
            .register(registry);

        // ========== 积压消息数统计指标 ==========

        Gauge.builder("im.push.backlog.current", currentPendingMessages, AtomicLong::get)
            .tag("module", "im")
            .description("当前积压消息数")
            .register(registry);

        Gauge.builder("im.push.backlog.peak", peakPendingMessages, AtomicLong::get)
            .tag("module", "im")
            .description("历史峰值消息数")
            .register(registry);

        Gauge.builder("im.push.backlog.duration_ms", backlogDurationMs, AtomicLong::get)
            .tag("module", "im")
            .description("积压持续时间统计")
            .register(registry);

        // ========== 批量推送统计指标 ==========

        batchPushSuccessCounter = Counter.builder("im.push.batch.success.total")
            .tag("module", "im")
            .tag("type", "batch")
            .description("批量推送成功次数")
            .register(registry);

        batchPushFailCounter = Counter.builder("im.push.batch.fail.total")
            .tag("module", "im")
            .tag("type", "batch")
            .description("批量推送失败次数")
            .register(registry);

        batchSizeTimer = Timer.builder("im.push.batch.size")
            .tag("module", "im")
            .description("批量大小统计")
            .publishPercentiles(0.5, 0.9, 0.95, 0.99)
            .publishPercentileHistogram()
            .register(registry);

        log.info("[IM-Push-Metrics] 消息推送统计服务初始化完成，当前积压消息数: {}", currentPendingMessages.get());
    }

    // ==================== 推送结果记录方法 ====================

    /**
     * 记录推送成功
     */
    public void recordPushSuccess(long latencyMs) {
        pushSuccessCounter.increment();
        pushLatencyTimer.record(latencyMs, TimeUnit.MILLISECONDS);
        decrementPending();
        log.trace("[IM-Push-Metrics] 推送成功，延迟: {}ms", latencyMs);
    }

    /**
     * 记录推送成功（带端到端延迟）
     */
    public void recordPushSuccess(long latencyMs, long e2eLatencyMs) {
        pushSuccessCounter.increment();
        pushLatencyTimer.record(latencyMs, TimeUnit.MILLISECONDS);
        pushE2ELatencyTimer.record(e2eLatencyMs, TimeUnit.MILLISECONDS);
        decrementPending();
        log.trace("[IM-Push-Metrics] 推送成功，延迟: {}ms，端到端延迟: {}ms", latencyMs, e2eLatencyMs);
    }

    /**
     * 记录推送失败
     */
    public void recordPushFail(Throwable cause) {
        pushFailCounter.increment();
        decrementPending();
        log.warn("[IM-Push-Metrics] 推送失败: {}", cause.getMessage());
    }

    /**
     * 记录推送超时
     */
    public void recordPushTimeout() {
        pushTimeoutCounter.increment();
        decrementPending();
        log.warn("[IM-Push-Metrics] 推送超时");
    }

    /**
     * 记录推送重试
     */
    public void recordPushRetry() {
        pushRetryCounter.increment();
        log.debug("[IM-Push-Metrics] 推送重试");
    }

    /**
     * 记录推送拒绝
     */
    public void recordPushReject() {
        pushRejectCounter.increment();
        log.warn("[IM-Push-Metrics] 推送被拒绝，系统负载过高");
    }

    // ==================== 批量推送记录方法 ====================

    /**
     * 记录批量推送成功
     */
    public void recordBatchPushSuccess(int batchSize, long latencyMs) {
        batchPushSuccessCounter.increment();
        batchSizeTimer.record(batchSize, TimeUnit.MILLISECONDS);
        pushLatencyTimer.record(latencyMs, TimeUnit.MILLISECONDS);
        decrementPending(batchSize);
        log.trace("[IM-Push-Metrics] 批量推送成功，大小: {}，延迟: {}ms", batchSize, latencyMs);
    }

    /**
     * 记录批量推送失败
     */
    public void recordBatchPushFail(int batchSize, Throwable cause) {
        batchPushFailCounter.increment();
        decrementPending(batchSize);
        log.warn("[IM-Push-Metrics] 批量推送失败，大小: {}，原因: {}", batchSize, cause.getMessage());
    }

    // ==================== 积压消息数管理方法 ====================

    /**
     * 增加积压消息数
     */
    public void incrementPending() {
        long count = currentPendingMessages.incrementAndGet();
        updatePeakPending(count);
        updateBacklogDuration(true);
    }

    /**
     * 增加积压消息数（指定数量）
     */
    public void incrementPending(int count) {
        long newCount = currentPendingMessages.addAndGet(count);
        updatePeakPending(newCount);
        updateBacklogDuration(true);
    }

    /**
     * 减少积压消息数
     */
    public void decrementPending() {
        long count = currentPendingMessages.updateAndGet(v -> Math.max(0, v - 1));
        updateBacklogDuration(false);
    }

    /**
     * 减少积压消息数（指定数量）
     */
    public void decrementPending(int count) {
        currentPendingMessages.updateAndGet(v -> Math.max(0, v - count));
        updateBacklogDuration(false);
    }

    /**
     * 重置积压消息数
     */
    public void resetPending() {
        currentPendingMessages.set(0);
        backlogDurationMs.set(0);
        backlogStartTime = 0;
    }

    /**
     * 更新峰值统计
     */
    private void updatePeakPending(long count) {
        peakPendingMessages.updateAndGet(peak -> Math.max(peak, count));
    }

    /**
     * 更新积压持续时间
     */
    private void updateBacklogDuration(boolean increasing) {
        if (increasing && backlogStartTime == 0) {
            backlogStartTime = System.currentTimeMillis();
        } else if (!increasing && currentPendingMessages.get() == 0) {
            backlogStartTime = 0;
            backlogDurationMs.set(0);
        } else if (backlogStartTime > 0) {
            backlogDurationMs.set(System.currentTimeMillis() - backlogStartTime);
        }
    }

    // ==================== 指标获取方法 ====================

    /**
     * 获取当前积压消息数
     */
    public long getCurrentPending() {
        return currentPendingMessages.get();
    }

    /**
     * 获取历史峰值消息数
     */
    public long getPeakPending() {
        return peakPendingMessages.get();
    }

    /**
     * 获取积压持续时间
     */
    public long getBacklogDuration() {
        if (backlogStartTime == 0) {
            return 0;
        }
        return System.currentTimeMillis() - backlogStartTime;
    }

    /**
     * 获取推送延迟快照
     */
    public Map<String, Object> getLatencySnapshot() {
        var snapshot = pushLatencyTimer.takeSnapshot();
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("count", snapshot.count());
        // Micrometer 2.x 没有 totalTime()，通过 mean * count 计算
        double totalTime = snapshot.mean(java.util.concurrent.TimeUnit.MILLISECONDS) * snapshot.count();
        result.put("totalTime", totalTime);
        result.put("mean", snapshot.mean(java.util.concurrent.TimeUnit.MILLISECONDS));
        result.put("max", snapshot.max(java.util.concurrent.TimeUnit.MILLISECONDS));
        return result;
    }

    /**
     * 获取端到端延迟快照
     */
    public Map<String, Object> getE2ELatencySnapshot() {
        var snapshot = pushE2ELatencyTimer.takeSnapshot();
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("count", snapshot.count());
        // Micrometer 2.x 没有 totalTime()，通过 mean * count 计算
        double totalTime = snapshot.mean(java.util.concurrent.TimeUnit.MILLISECONDS) * snapshot.count();
        result.put("totalTime", totalTime);
        result.put("mean", snapshot.mean(java.util.concurrent.TimeUnit.MILLISECONDS));
        result.put("max", snapshot.max(java.util.concurrent.TimeUnit.MILLISECONDS));
        return result;
    }

    /**
     * 获取指标快照
     */
    public PushMetricsSnapshot getSnapshot() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory() / 1024 / 1024;
        long freeMemory = runtime.freeMemory() / 1024 / 1024;
        long usedMemory = totalMemory - freeMemory;
        long maxMemory = runtime.maxMemory() / 1024 / 1024;

        // 创建延迟快照
        var pushLatSnapshot = pushLatencyTimer.takeSnapshot();
        var e2eLatSnapshot = pushE2ELatencyTimer.takeSnapshot();

        // Micrometer 2.x 没有 totalTime()，通过 mean * count 计算
        double pushLatTotalTimeMs = pushLatSnapshot.mean(java.util.concurrent.TimeUnit.MILLISECONDS) * pushLatSnapshot.count();
        double e2eLatTotalTimeMs = e2eLatSnapshot.mean(java.util.concurrent.TimeUnit.MILLISECONDS) * e2eLatSnapshot.count();

        return new PushMetricsSnapshot(
            currentPendingMessages.get(),
            peakPendingMessages.get(),
            backlogDurationMs.get(),
            pushLatSnapshot.count(),
            e2eLatSnapshot.count(),
            usedMemory,
            maxMemory,
            pushLatTotalTimeMs,
            pushLatSnapshot.max(java.util.concurrent.TimeUnit.MILLISECONDS),
            e2eLatTotalTimeMs,
            e2eLatSnapshot.max(java.util.concurrent.TimeUnit.MILLISECONDS)
        );
    }

    /**
     * 指标快照记录
     */
    public record PushMetricsSnapshot(
        long currentPending,
        long peakPending,
        long backlogDurationMs,
        long pushLatencyCount,
        long e2eLatencyCount,
        long memoryUsedMB,
        long memoryMaxMB,
        double pushLatTotalTimeMs,
        double pushLatMaxMs,
        double e2eLatTotalTimeMs,
        double e2eLatMaxMs
    ) {
        /**
         * 获取推送延迟快照信息
         */
        public Map<String, Object> pushLatencySnapshot() {
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("count", pushLatencyCount);
            result.put("totalTime", pushLatTotalTimeMs);
            result.put("max", pushLatMaxMs);
            return result;
        }

        /**
         * 获取端到端延迟快照信息
         */
        public Map<String, Object> e2eLatencySnapshot() {
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("count", e2eLatencyCount);
            result.put("totalTime", e2eLatTotalTimeMs);
            result.put("max", e2eLatMaxMs);
            return result;
        }
    }

    @PreDestroy
    public void destroy() {
        log.info("[IM-Push-Metrics] 消息推送统计服务已关闭，当前积压消息数: {}", currentPendingMessages.get());
    }
}
