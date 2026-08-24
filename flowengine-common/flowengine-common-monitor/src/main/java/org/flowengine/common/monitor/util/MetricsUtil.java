package org.flowengine.common.monitor.util;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.flowengine.common.monitor.constant.MonitorMetricsConstants;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Micrometer 指标工具类
 *
 * <p>提供静态方法供所有业务模块复用，记录以下维度指标：
 * <ul>
 *   <li>缓存命中/未命中（Counter）</li>
 *   <li>数据库查询耗时（Timer）</li>
 *   <li>异步任务执行时长（Timer）</li>
 * </ul>
 *
 * <p>使用示例：
 * <pre>
 * {@code
 * // 记录缓存命中
 * MetricsUtil.recordCacheHit(meterRegistry, "workflow", "instanceCache");
 *
 * // 记录数据库查询
 * MetricsUtil.recordDbQuery(meterRegistry, "workflow", "selectInstance", 45L);
 *
 * // 记录异步任务
 * MetricsUtil.recordAsyncTask(meterRegistry, "oaproject", "syncTask", 1200L);
 * }
 * </pre>
 *
 * @author 陈伟华
 * @see MonitorMetricsConstants
 */
public final class MetricsUtil {

    private MetricsUtil() {}

    // ========== Counter 缓存（避免重复创建同名 Counter）==========

    private static final ConcurrentHashMap<String, Counter> COUNTER_CACHE = new ConcurrentHashMap<>();

    private static final ConcurrentHashMap<String, Timer> TIMER_CACHE = new ConcurrentHashMap<>();

    // ========== 缓存指标 ==========

    /**
     * 记录缓存命中
     *
     * <p>指标名：{module}.cache.hit
     * <p>示例：flowengine.workflow.cache.hit{tags}
     *
     * @param registry  MeterRegistry 实例（由 Spring 注入）
     * @param module    模块名（对应 MonitorMetricsConstants.MODULE_*）
     * @param cacheName 缓存名称（如 instanceCache、userCache）
     */
    public static void recordCacheHit(MeterRegistry registry, String module, String cacheName) {
        String key = buildCounterKey(module, MonitorMetricsConstants.METRIC_CACHE_HIT, cacheName);
        Counter counter = COUNTER_CACHE.computeIfAbsent(key, k ->
                Counter.builder(MonitorMetricsConstants.METRIC_CACHE_HIT)
                        .description("缓存命中次数")
                        .tag(MonitorMetricsConstants.TAG_MODULE, module)
                        .tag(MonitorMetricsConstants.TAG_CACHE_NAME, cacheName)
                        .tag("result", "hit")
                        .register(registry)
        );
        counter.increment();
    }

    /**
     * 记录缓存未命中
     *
     * @param registry  MeterRegistry 实例
     * @param module    模块名
     * @param cacheName 缓存名称
     */
    public static void recordCacheMiss(MeterRegistry registry, String module, String cacheName) {
        String key = buildCounterKey(module, MonitorMetricsConstants.METRIC_CACHE_MISS, cacheName);
        Counter counter = COUNTER_CACHE.computeIfAbsent(key, k ->
                Counter.builder(MonitorMetricsConstants.METRIC_CACHE_MISS)
                        .description("缓存未命中次数")
                        .tag(MonitorMetricsConstants.TAG_MODULE, module)
                        .tag(MonitorMetricsConstants.TAG_CACHE_NAME, cacheName)
                        .tag("result", "miss")
                        .register(registry)
        );
        counter.increment();
    }

    // ========== 数据库指标 ==========

    /**
     * 记录数据库查询耗时
     *
     * <p>指标名：{module}.db.query.time
     * <p>Timer 自动计算均值、P50/P95/P99 分位数
     *
     * @param registry  MeterRegistry 实例
     * @param module    模块名
     * @param operation 数据库操作类型（如 selectById、selectList、insert、update）
     * @param costMs    查询耗时（毫秒）
     */
    public static void recordDbQuery(MeterRegistry registry, String module, String operation, long costMs) {
        String key = buildTimerKey(module, MonitorMetricsConstants.METRIC_DB_QUERY_TIME, operation);
        Timer timer = TIMER_CACHE.computeIfAbsent(key, k ->
                Timer.builder(MonitorMetricsConstants.METRIC_DB_QUERY_TIME)
                        .description("数据库查询耗时分布")
                        .tag(MonitorMetricsConstants.TAG_MODULE, module)
                        .tag(MonitorMetricsConstants.TAG_OPERATION, operation)
                        .publishPercentiles(0.5, 0.95, 0.99)
                        .publishPercentileHistogram(true)
                        .serviceLevelObjectives(
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(10)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(50)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(100)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(200)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(500))
                        )
                        .register(registry)
        );
        timer.record(costMs, TimeUnit.MILLISECONDS);
    }

    // ========== 异步任务指标 ==========

    /**
     * 记录异步任务执行时长
     *
     * <p>指标名：{module}.async.task
     * <p>适用于 @Async 方法、线程池任务、定时任务等
     *
     * @param registry MeterRegistry 实例
     * @param module   模块名
     * @param taskType 任务类型（如 sendNotification、syncData、generateReport）
     * @param costMs   执行耗时（毫秒）
     */
    public static void recordAsyncTask(MeterRegistry registry, String module, String taskType, long costMs) {
        String key = buildTimerKey(module, MonitorMetricsConstants.METRIC_ASYNC_TASK, taskType);
        Timer timer = TIMER_CACHE.computeIfAbsent(key, k ->
                Timer.builder(MonitorMetricsConstants.METRIC_ASYNC_TASK)
                        .description("异步任务执行时长分布")
                        .tag(MonitorMetricsConstants.TAG_MODULE, module)
                        .tag(MonitorMetricsConstants.TAG_TASK_TYPE, taskType)
                        .publishPercentiles(0.5, 0.95, 0.99)
                        .publishPercentileHistogram(true)
                        .serviceLevelObjectives(
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(100)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(500)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(1000)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(5000)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(30000))
                        )
                        .register(registry)
        );
        timer.record(costMs, TimeUnit.MILLISECONDS);
    }

    // ========== 辅助方法 ==========

    /**
     * 构建 Counter 缓存 Key
     */
    private static String buildCounterKey(String module, String metric, String tagValue) {
        return module + ":" + metric + ":" + tagValue;
    }

    /**
     * 构建 Timer 缓存 Key
     */
    private static String buildTimerKey(String module, String metric, String tagValue) {
        return module + ":" + metric + ":" + tagValue;
    }
}
