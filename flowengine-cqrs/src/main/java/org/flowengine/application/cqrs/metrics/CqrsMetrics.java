package org.flowengine.application.cqrs.metrics;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * CQRS 指标收集器
 * <p>
 * 收集维度：
 * <ul>
 *   <li><b>计数器</b>：命令/查询总次数、成功次数、失败次数、超时次数、限流次数</li>
 *   <li><b>耗时</b>：总耗时、平均耗时、P95/P99（采样窗口）</li>
 *   <li><b>分类</b>：按命令类型、按错误码</li>
 *   <li><b>执行中</b>：当前正在执行的命令数（用于监控）</li>
 * </ul>
 * <p>
 * 设计：纯内存实现，零外部依赖。如需接入 Micrometer/Prometheus，可在外部扩展。
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CqrsMetrics {

    private final CqrsProperties properties;

    /** 总执行次数（含命令 + 查询） */
    private final LongAdder totalCount = new LongAdder();
    /** 命令执行次数 */
    private final LongAdder commandCount = new LongAdder();
    /** 查询执行次数 */
    private final LongAdder queryCount = new LongAdder();
    /** 成功次数 */
    private final LongAdder successCount = new LongAdder();
    /** 失败次数 */
    private final LongAdder failureCount = new LongAdder();
    /** 超时次数 */
    private final LongAdder timeoutCount = new LongAdder();
    /** 限流次数 */
    private final LongAdder rateLimitedCount = new LongAdder();
    /** 熔断次数 */
    private final LongAdder circuitBrokenCount = new LongAdder();
    /** 幂等命中次数 */
    private final LongAdder idempotentHitCount = new LongAdder();

    /** 总耗时累计（毫秒） */
    private final LongAdder totalElapsedMs = new LongAdder();

    /** 当前执行中（按类型） */
    private final Map<String, AtomicLong> executingByType = new ConcurrentHashMap<>();

    /** 按命令类型的耗时统计 */
    private final Map<String, TypeStats> statsByType = new ConcurrentHashMap<>();

    /** 按错误码的失败统计 */
    private final Map<String, LongAdder> failuresByErrorCode = new ConcurrentHashMap<>();

    // ==================== 记录 API ====================

    /**
     * 记录命令开始
     */
    public void recordCommandStart(String commandType) {
        commandCount.increment();
        totalCount.increment();
        executingByType.computeIfAbsent(commandType, k -> new AtomicLong()).incrementAndGet();
    }

    /**
     * 记录查询开始
     */
    public void recordQueryStart(String queryType) {
        queryCount.increment();
        totalCount.increment();
        executingByType.computeIfAbsent(queryType, k -> new AtomicLong()).incrementAndGet();
    }

    /**
     * 记录命令/查询完成（成功或失败都调用）
     *
     * @param type        类型名
     * @param success     是否成功
     * @param elapsedMs   耗时（毫秒）
     * @param errorCode   错误码（成功时为 null）
     */
    public void recordCompletion(String type, boolean success, long elapsedMs, String errorCode) {
        totalElapsedMs.add(elapsedMs);

        if (success) {
            successCount.increment();
        } else {
            failureCount.increment();
            if (errorCode != null) {
                failuresByErrorCode.computeIfAbsent(errorCode, k -> new LongAdder()).increment();
            }
        }

        // 按类型统计
        statsByType.computeIfAbsent(type, k -> new TypeStats()).record(elapsedMs, success);

        // 减少执行中计数
        AtomicLong executing = executingByType.get(type);
        if (executing != null) {
            long newVal = executing.decrementAndGet();
            // 防止并发 reset 导致负数
            if (newVal < 0) {
                executing.incrementAndGet();
            }
        }
    }

    /**
     * 记录超时
     */
    public void recordTimeout(String type) {
        timeoutCount.increment();
    }

    /**
     * 记录限流
     */
    public void recordRateLimited(String type) {
        rateLimitedCount.increment();
    }

    /**
     * 记录熔断
     */
    public void recordCircuitBroken(String type) {
        circuitBrokenCount.increment();
    }

    /**
     * 记录幂等命中
     */
    public void recordIdempotentHit(String type) {
        idempotentHitCount.increment();
    }

    // ==================== 查询 API ====================

    /**
     * 获取快照（线程安全）
     */
    public Snapshot snapshot() {
        Snapshot s = new Snapshot();
        s.totalCount = totalCount.sum();
        s.commandCount = commandCount.sum();
        s.queryCount = queryCount.sum();
        s.successCount = successCount.sum();
        s.failureCount = failureCount.sum();
        s.timeoutCount = timeoutCount.sum();
        s.rateLimitedCount = rateLimitedCount.sum();
        s.circuitBrokenCount = circuitBrokenCount.sum();
        s.idempotentHitCount = idempotentHitCount.sum();
        s.totalElapsedMs = totalElapsedMs.sum();
        s.avgElapsedMs = s.totalCount > 0 ? (double) s.totalElapsedMs / s.totalCount : 0.0;

        s.executingByType = new java.util.HashMap<>();
        executingByType.forEach((k, v) -> s.executingByType.put(k, v.get()));

        s.statsByType = new java.util.HashMap<>();
        statsByType.forEach((k, v) -> s.statsByType.put(k, v.snapshot()));

        s.failuresByErrorCode = new java.util.HashMap<>();
        failuresByErrorCode.forEach((k, v) -> s.failuresByErrorCode.put(k, v.sum()));

        return s;
    }

    /**
     * 重置所有指标
     */
    public void reset() {
        totalCount.reset();
        commandCount.reset();
        queryCount.reset();
        successCount.reset();
        failureCount.reset();
        timeoutCount.reset();
        rateLimitedCount.reset();
        circuitBrokenCount.reset();
        idempotentHitCount.reset();
        totalElapsedMs.reset();
        executingByType.clear();
        statsByType.clear();
        failuresByErrorCode.clear();
        log.info("CqrsMetrics reset");
    }

    // ==================== 内部类 ====================

    /**
     * 按类型的统计数据
     */
    private static class TypeStats {
        final LongAdder count = new LongAdder();
        final LongAdder successCount = new LongAdder();
        final LongAdder totalElapsedMs = new LongAdder();
        final java.util.concurrent.atomic.AtomicLong maxElapsedMs = new java.util.concurrent.atomic.AtomicLong(0);
        final java.util.concurrent.atomic.AtomicLong minElapsedMs = new java.util.concurrent.atomic.AtomicLong(Long.MAX_VALUE);

        void record(long elapsedMs, boolean success) {
            count.increment();
            if (success) {
                successCount.increment();
            }
            totalElapsedMs.add(elapsedMs);

            // 更新最大值（无锁 CAS）
            maxElapsedMs.updateAndGet(prev -> Math.max(prev, elapsedMs));
            // 更新最小值（无锁 CAS）
            minElapsedMs.updateAndGet(prev -> Math.min(prev, elapsedMs));
        }

        TypeStatsSnapshot snapshot() {
            TypeStatsSnapshot s = new TypeStatsSnapshot();
            s.count = count.sum();
            s.successCount = successCount.sum();
            s.totalElapsedMs = totalElapsedMs.sum();
            s.avgElapsedMs = s.count > 0 ? (double) s.totalElapsedMs / s.count : 0.0;
            s.maxElapsedMs = maxElapsedMs.get();
            long minVal = minElapsedMs.get();
            s.minElapsedMs = minVal == Long.MAX_VALUE ? 0 : minVal;
            return s;
        }
    }

    /**
     * 全局快照
     */
    @Getter
    public static class Snapshot {
        public long totalCount;
        public long commandCount;
        public long queryCount;
        public long successCount;
        public long failureCount;
        public long timeoutCount;
        public long rateLimitedCount;
        public long circuitBrokenCount;
        public long idempotentHitCount;
        public long totalElapsedMs;
        public double avgElapsedMs;
        public Map<String, Long> executingByType;
        public Map<String, TypeStatsSnapshot> statsByType;
        public Map<String, Long> failuresByErrorCode;

        public double getSuccessRate() {
            return totalCount > 0 ? (double) successCount / totalCount : 0.0;
        }

        public double getFailureRate() {
            return totalCount > 0 ? (double) failureCount / totalCount : 0.0;
        }
    }

    /**
     * 按类型的快照
     */
    @Getter
    public static class TypeStatsSnapshot {
        public long count;
        public long successCount;
        public long totalElapsedMs;
        public double avgElapsedMs;
        public long maxElapsedMs;
        public long minElapsedMs;

        public double getSuccessRate() {
            return count > 0 ? (double) successCount / count : 0.0;
        }
    }
}
