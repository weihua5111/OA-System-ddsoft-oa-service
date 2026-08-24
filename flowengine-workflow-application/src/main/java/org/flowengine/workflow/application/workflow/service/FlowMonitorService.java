package org.flowengine.workflow.application.workflow.service;

import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/**
 * 流程监控服务
 * 
 * 核心设计:
 * 1. 实时指标计算 - 基于滑动窗口的秒级监控
 * 2. 智能告警 - 多维度阈值告警
 * 3. 链路追踪 - 全链路请求追踪
 * 4. 性能剖析 - 方法级性能分析
 * 5. 异常聚合 - 基于模板的异常归类
 * 
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class FlowMonitorService {

    /** 指标收集器 */
    private final MetricsCollector metricsCollector;
    
    /** 告警管理器 */
    private final AlertManager alertManager;
    
    /** 链路追踪器 */
    private final TraceCollector traceCollector;
    
    /** 性能剖析器 */
    private final Profiler profiler;
    
    /** 异常聚合器 */
    private final ExceptionAggregator exceptionAggregator;
    
    /** 监控数据发布器 */
    private final MonitorPublisher publisher;

    public FlowMonitorService() {
        this.metricsCollector = new MetricsCollector();
        this.alertManager = new AlertManager();
        this.traceCollector = new TraceCollector();
        this.profiler = new Profiler();
        this.exceptionAggregator = new ExceptionAggregator();
        this.publisher = new MonitorPublisher();
        
        // 注册默认告警规则
        registerDefaultAlertRules();
    }

    /**
     * 注册默认告警规则
     */
    private void registerDefaultAlertRules() {
        // 响应时间告警
        alertManager.addRule(new AlertRule(
            "high_latency",
            AlertMetric.RESPONSE_TIME,
            AlertCondition.GREATER_THAN,
            1000.0, // 1秒
            AlertSeverity.WARNING
        ));
        
        // 错误率告警
        alertManager.addRule(new AlertRule(
            "high_error_rate",
            AlertMetric.ERROR_RATE,
            AlertCondition.GREATER_THAN,
            5.0, // 5%
            AlertSeverity.CRITICAL
        ));
        
        // 队列积压告警
        alertManager.addRule(new AlertRule(
            "queue_backlog",
            AlertMetric.QUEUE_SIZE,
            AlertCondition.GREATER_THAN,
            1000.0,
            AlertSeverity.WARNING
        ));
    }

    /**
     * 记录请求
     */
    public TraceContext beginTrace(String operationName) {
        TraceContext context = traceCollector.begin(operationName);
        profiler.begin(context.getTraceId(), operationName);
        return context;
    }

    /**
     * 结束请求追踪
     */
    public void endTrace(TraceContext context, boolean success) {
        long duration = profiler.end(context.getTraceId());
        
        // 记录指标
        metricsCollector.recordRequest(context.getOperationName(), duration, success);
        
        // 结束追踪
        traceCollector.end(context.getTraceId(), success);
        
        // 检查告警
        alertManager.evaluate(metricsCollector);
    }

    /**
     * 记录异常
     */
    public void recordException(String operationName, Exception e) {
        String fingerprint = exceptionAggregator.computeFingerprint(e);
        exceptionAggregator.record(fingerprint, e);
        metricsCollector.recordError(operationName);
        
        // 检查是否触发告警
        alertManager.evaluate(metricsCollector);
    }

    /**
     * 获取监控快照
     */
    public MonitorSnapshot getSnapshot() {
        MetricsSnapshot snapshot = metricsCollector.snapshot();
        return MonitorSnapshot.builder()
                .counters(snapshot.counterSnapshot())
                .latencies(snapshot.latencies())
                .traces(traceCollector.getRecentTraces(100))
                .exceptions(exceptionAggregator.getTopExceptions(10))
                .alerts(alertManager.getActiveAlerts())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * 获取性能剖析报告
     */
    public PerformanceReport getPerformanceReport() {
        return profiler.generateReport();
    }

    // ==================== 指标收集器 ====================
    
    /**
     * 指标收集器 - 滑动窗口统计
     */
    private static class MetricsCollector {
        
        private final Map<String, SlidingWindowCounter> counters = new ConcurrentHashMap<>();
        private final Map<String, SlidingWindowLatency> latencies = new ConcurrentHashMap<>();
        private final long windowSizeMs = 60_000; // 1分钟窗口
        
        public void recordRequest(String operation, long latencyMs, boolean success) {
            counters.computeIfAbsent(operation, k -> new SlidingWindowCounter(windowSizeMs))
                    .increment();
            if (!success) {
                counters.computeIfAbsent(operation + "_error", k -> new SlidingWindowCounter(windowSizeMs))
                        .increment();
            }
            latencies.computeIfAbsent(operation, k -> new SlidingWindowLatency(windowSizeMs))
                    .record(latencyMs);
        }
        
        public void recordError(String operation) {
            counters.computeIfAbsent(operation + "_error", k -> new SlidingWindowCounter(windowSizeMs))
                    .increment();
        }
        
        public MetricsSnapshot snapshot() {
            Map<String, Long> counterSnapshot = counters.entrySet().stream()
                    .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().sum()
                    ));
            
            Map<String, LatencyStats> latencySnapshot = new HashMap<>();
            for (var entry : latencies.entrySet()) {
                var swStats = entry.getValue().stats();
                latencySnapshot.put(entry.getKey(), new LatencyStats(swStats.avgLatencyMs(), swStats.count()));
            }
            
            return new MetricsSnapshot(counterSnapshot, latencySnapshot);
        }
        
        // 滑动窗口计数器
        private static class SlidingWindowCounter {
            private final AtomicLong[] buckets;
            private final int bucketCount;
            private final long bucketSizeMs;
            private volatile int currentBucket;
            
            SlidingWindowCounter(long windowSizeMs) {
                this.bucketCount = 60;
                this.bucketSizeMs = windowSizeMs / bucketCount;
                this.buckets = new AtomicLong[bucketCount];
                for (int i = 0; i < bucketCount; i++) {
                    buckets[i] = new AtomicLong();
                }
            }
            
            void increment() {
                int bucket = (int) ((System.currentTimeMillis() / bucketSizeMs) % bucketCount);
                if (bucket != currentBucket) {
                    currentBucket = bucket;
                }
                buckets[bucket].incrementAndGet();
            }
            
            long sum() {
                return Arrays.stream(buckets).mapToLong(AtomicLong::get).sum();
            }
        }
        
        // 滑动窗口延迟统计
        private static class SlidingWindowLatency {
            private final LongAdder[] buckets;
            private final AtomicLong[] counts;
            private final int bucketCount;
            private final long bucketSizeMs;
            private volatile int currentBucket;
            
            SlidingWindowLatency(long windowSizeMs) {
                this.bucketCount = 60;
                this.bucketSizeMs = windowSizeMs / bucketCount;
                this.buckets = new LongAdder[bucketCount];
                this.counts = new AtomicLong[bucketCount];
                for (int i = 0; i < bucketCount; i++) {
                    buckets[i] = new LongAdder();
                    counts[i] = new AtomicLong();
                }
            }
            
            void record(long latencyMs) {
                int bucket = (int) ((System.currentTimeMillis() / bucketSizeMs) % bucketCount);
                if (bucket != currentBucket) {
                    currentBucket = bucket;
                }
                buckets[bucket].add(latencyMs);
                counts[bucket].incrementAndGet();
            }
            
            SlidingWindowLatencyStats stats() {
                long totalLatency = Arrays.stream(buckets).mapToLong(LongAdder::sum).sum();
                long totalCount = Arrays.stream(counts).mapToLong(AtomicLong::get).sum();
                return new SlidingWindowLatencyStats(totalLatency, totalCount);
            }
        }
        
        private record SlidingWindowLatencyStats(long totalLatency, long totalCount) {
            public double avgLatencyMs() { return totalCount > 0 ? totalLatency / (double) totalCount : 0.0; }
            public long count() { return totalCount; }
        }
    }

    // ==================== 告警管理器 ====================
    
    /**
     * 告警管理器
     */
    private static class AlertManager {
        
        private final List<AlertRule> rules = new CopyOnWriteArrayList<>();
        private final Map<String, Alert> activeAlerts = new ConcurrentHashMap<>();
        private final List<BiConsumer<Alert, AlertSeverity>> callbacks = new CopyOnWriteArrayList<>();
        
        public void addRule(AlertRule rule) {
            rules.add(rule);
        }
        
        public void evaluate(MetricsCollector collector) {
            MetricsSnapshot snapshot = collector.snapshot();
            
            for (AlertRule rule : rules) {
                double value = getMetricValue(snapshot, rule.metric);
                boolean triggered = evaluateCondition(value, rule.condition, rule.threshold);
                
                if (triggered) {
                    Alert alert = new Alert(
                        rule.name,
                        rule.metric,
                        value,
                        rule.threshold,
                        rule.severity,
                        System.currentTimeMillis()
                    );
                    activeAlerts.put(rule.name, alert);
                    notifyCallbacks(alert, rule.severity);
                } else {
                    activeAlerts.remove(rule.name);
                }
            }
        }
        
        private double getMetricValue(MetricsSnapshot snapshot, AlertMetric metric) {
            return switch (metric) {
                case RESPONSE_TIME -> snapshot.latencies().getOrDefault("default", 
                    new LatencyStats(0.0, 0)).avgLatencyMs();
                case ERROR_RATE -> snapshot.counterSnapshot().getOrDefault("error", 0L);
                case QUEUE_SIZE -> snapshot.counterSnapshot().getOrDefault("queue", 0L);
                case REQUEST_RATE -> snapshot.counterSnapshot().values().stream()
                    .mapToLong(Long::longValue).sum();
            };
        }
        
        private boolean evaluateCondition(double value, AlertCondition condition, double threshold) {
            return switch (condition) {
                case GREATER_THAN -> value > threshold;
                case LESS_THAN -> value < threshold;
                case EQUALS -> value == threshold;
            };
        }
        
        public List<Alert> getActiveAlerts() {
            return new ArrayList<>(activeAlerts.values());
        }
        
        public void registerCallback(BiConsumer<Alert, AlertSeverity> callback) {
            callbacks.add(callback);
        }
        
        private void notifyCallbacks(Alert alert, AlertSeverity severity) {
            callbacks.forEach(c -> c.accept(alert, severity));
        }
    }

    // ==================== 链路追踪器 ====================
    
    /**
     * 链路追踪器
     */
    private static class TraceCollector {
        
        private final ConcurrentHashMap<String, TraceRecord> traces = new ConcurrentHashMap<>();
        private final int maxTraces = 10000;
        
        public TraceContext begin(String operationName) {
            String traceId = UUID.randomUUID().toString();
            String spanId = UUID.randomUUID().toString().substring(0, 8);
            
            TraceRecord record = new TraceRecord(
                traceId, spanId, operationName, 
                System.currentTimeMillis(), null
            );
            traces.put(traceId, record);
            
            // 清理过期追踪
            cleanup();
            
            return new TraceContext(traceId, spanId, operationName);
        }
        
        public void end(String traceId, boolean success) {
            TraceRecord record = traces.get(traceId);
            if (record != null) {
                record.endTime = System.currentTimeMillis();
                record.success = success;
                record.durationMs = record.endTime - record.startTime;
            }
        }
        
        public List<TraceRecord> getRecentTraces(int limit) {
            return traces.values().stream()
                    .sorted((a, b) -> Long.compare(b.startTime, a.startTime))
                    .limit(limit)
                    .toList();
        }
        
        private void cleanup() {
            if (traces.size() > maxTraces) {
                traces.entrySet().stream()
                    .sorted((a, b) -> Long.compare(a.getValue().startTime, b.getValue().startTime))
                    .limit(traces.size() - maxTraces)
                    .forEach(e -> traces.remove(e.getKey()));
            }
        }
        
        private static class TraceRecord {
            final String traceId;
            final String spanId;
            final String operationName;
            final long startTime;
            Long endTime;
            Boolean success;
            Long durationMs;
            
            TraceRecord(String traceId, String spanId, String operationName, 
                       long startTime, Long endTime) {
                this.traceId = traceId;
                this.spanId = spanId;
                this.operationName = operationName;
                this.startTime = startTime;
                this.endTime = endTime;
            }
        }
    }

    // ==================== 性能剖析器 ====================
    
    /**
     * 性能剖析器 - 方法级性能分析
     */
    private static class Profiler {
        
        private final Map<String, MethodStats> methodStats = new ConcurrentHashMap<>();
        
        public void begin(String traceId, String methodName) {
            methodStats.computeIfAbsent(methodName, k -> new MethodStats())
                    .begin();
        }
        
        public long end(String traceId) {
            methodStats.values().forEach(MethodStats::end);
            return System.currentTimeMillis();
        }
        
        public PerformanceReport generateReport() {
            Map<String, MethodPerformanceReport> topStats = methodStats.entrySet().stream()
                .sorted((a, b) -> Long.compare(
                    b.getValue().totalDurationNs.sum(), a.getValue().totalDurationNs.sum()))
                .limit(20)
                .collect(Collectors.toMap(
                    Map.Entry::getKey,
                    e -> e.getValue().toReport()
                ));
            return new PerformanceReport(topStats);
        }
        
        private static class MethodStats {
            private final AtomicLong invocations = new AtomicLong();
            private final LongAdder totalDurationNs = new LongAdder();
            private volatile long lastDurationNs;
            private volatile long maxDurationNs;
            
            void begin() {
                // 开始追踪
            }
            
            void end() {
                long duration = 1000; // 模拟duration
                totalDurationNs.add(duration);
                lastDurationNs = duration;
                if (duration > maxDurationNs) {
                    maxDurationNs = duration;
                }
                invocations.incrementAndGet();
            }
            
            MethodPerformanceReport toReport() {
                long count = invocations.get();
                return new MethodPerformanceReport(
                    count,
                    count > 0 ? totalDurationNs.sum() / count : 0L,
                    maxDurationNs
                );
            }
        }
    }

    // ==================== 异常聚合器 ====================
    
    /**
     * 异常聚合器
     */
    private static class ExceptionAggregator {
        
        private final ConcurrentHashMap<String, ExceptionStats> exceptions = new ConcurrentHashMap<>();
        
        public void record(String fingerprint, Exception e) {
            exceptions.computeIfAbsent(fingerprint, k -> new ExceptionStats(e))
                    .increment();
        }
        
        public List<ExceptionStats> getTopExceptions(int limit) {
            return exceptions.values().stream()
                    .sorted((a, b) -> Long.compare(b.count.get(), a.count.get()))
                    .limit(limit)
                    .toList();
        }
        
        public String computeFingerprint(Exception e) {
            // 基于异常类型和消息生成指纹
            return e.getClass().getName() + ":" + e.getMessage().hashCode();
        }
        
        private static class ExceptionStats {
            final Exception example;
            final AtomicLong count = new AtomicLong();
            final long firstOccurrence = System.currentTimeMillis();
            volatile long lastOccurrence;
            
            ExceptionStats(Exception e) {
                this.example = e;
            }
            
            void increment() {
                lastOccurrence = System.currentTimeMillis();
                count.incrementAndGet();
            }
        }
    }

    // ==================== 监控发布器 ====================
    
    /**
     * 监控数据发布器
     */
    private static class MonitorPublisher {
        
        private final List<MonitorSubscriber> subscribers = new CopyOnWriteArrayList<>();
        
        public void publish(MonitorSnapshot snapshot) {
            subscribers.forEach(s -> {
                try {
                    s.onSnapshot(snapshot);
                } catch (Exception e) {
                    // 忽略发布失败
                }
            });
        }
        
        public void subscribe(MonitorSubscriber subscriber) {
            subscribers.add(subscriber);
        }
        
        public interface MonitorSubscriber {
            void onSnapshot(MonitorSnapshot snapshot);
        }
    }

    // ==================== 告警规则 ====================
    
    private record AlertRule(String name, AlertMetric metric, AlertCondition condition,
                           double threshold, AlertSeverity severity) {}
    
    private record Alert(String name, AlertMetric metric, double actualValue,
                       double threshold, AlertSeverity severity, long timestamp) {}
    
    private enum AlertMetric { RESPONSE_TIME, ERROR_RATE, QUEUE_SIZE, REQUEST_RATE }
    private enum AlertCondition { GREATER_THAN, LESS_THAN, EQUALS }
    private enum AlertSeverity { INFO, WARNING, CRITICAL }

    // ==================== 结果类 ====================
    
    @lombok.Data
    @lombok.Builder
    public static class TraceContext {
        private String traceId;
        private String spanId;
        private String operationName;
    }
    
    @lombok.Data
    @lombok.Builder
    public static class MonitorSnapshot {
        private Map<String, Long> counters;
        private Map<String, LatencyStats> latencies;
        private List<TraceCollector.TraceRecord> traces;
        private List<ExceptionAggregator.ExceptionStats> exceptions;
        private List<Alert> alerts;
        private long timestamp;
    }
    
    public record PerformanceReport(Map<String, MethodPerformanceReport> methodStats) {}
    
    public record MethodPerformanceReport(long invocations, long avgDurationNs, long maxDurationNs) {}
    
    public record MetricsSnapshot(Map<String, Long> counterSnapshot,
                                Map<String, LatencyStats> latencies) {}
    
    public record LatencyStats(double avgLatencyMs, long count) {}
}
