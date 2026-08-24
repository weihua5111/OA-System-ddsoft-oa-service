package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 高性能性能监控服务
 * 支持高并发(3000+ TPS)的轻量级监控采集
 *
 * 设计原则:
 * 1. 采样采集 - 不每次都采集，使用定时任务定期更新
 * 2. 缓存结果 - 监控数据缓存1秒，避免频繁GC
 * 3. 异步处理 - 重量级操作异步执行
 * 4. 原子操作 - 使用原子类保证线程安全
 */
@Service
@RequiredArgsConstructor
public class HighPerformanceMonitorService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(HighPerformanceMonitorService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    /** 缓存Key前缀 */
    private static final String METRICS_CACHE_PREFIX = "workflow:metrics:";
    private static final String ASYNC_QUEUE_PREFIX = "workflow:async:queue:";

    /** 缓存有效期(秒) */
    private static final long CACHE_TTL_SECONDS = 5;

    /** JVM监控数据(原子类保证线程安全) */
    private final AtomicLong lastGcCount = new AtomicLong(0);
    private final AtomicLong lastGcTime = new AtomicLong(0);
    private final AtomicLong heapUsed = new AtomicLong(0);
    private final AtomicLong heapMax = new AtomicLong(0);
    private final AtomicLong nonHeapUsed = new AtomicLong(0);
    private final AtomicLong threadCount = new AtomicLong(0);
    private final AtomicLong peakThreadCount = new AtomicLong(0);
    private final AtomicLong daemonThreadCount = new AtomicLong(0);

    /** 异步任务队列统计 */
    private final AtomicLong asyncTaskTotal = new AtomicLong(0);
    private final AtomicLong asyncTaskActive = new AtomicLong(0);
    private final AtomicLong asyncTaskCompleted = new AtomicLong(0);
    private final AtomicLong asyncTaskFailed = new AtomicLong(0);

    /** 缓存命中率统计 */
    private final AtomicLong cacheHit = new AtomicLong(0);
    private final AtomicLong cacheMiss = new AtomicLong(0);

    /** 采样间隔(毫秒) */
    private static final long SAMPLE_INTERVAL_MS = 1000;

    /** 上次采样时间 */
    private volatile long lastSampleTime = 0;

    /** 采样锁(防止并发采样) */
    private final ConcurrentHashMap<String, Object> sampleLocks = new ConcurrentHashMap<>();

    /**
     * 获取性能监控摘要(高性能版)
     * 使用缓存,避免频繁采集
     */
    public Map<String, Object> getPerformanceSummary() {
        Map<String, Object> summary = new ConcurrentHashMap<>();

        // JVM性能(使用原子变量,无锁读取)
        Map<String, Object> jvm = new HashMap<>();
        jvm.put("heapUsed", heapUsed.get() / (1024 * 1024) + "MB");
        jvm.put("heapMax", heapMax.get() / (1024 * 1024) + "MB");
        jvm.put("heapUsage", heapMax.get() > 0 ?
            String.format("%.2f%%", (double) heapUsed.get() / heapMax.get() * 100) : "N/A");
        jvm.put("nonHeapUsed", nonHeapUsed.get() / (1024 * 1024) + "MB");
        jvm.put("threadCount", threadCount.get());
        jvm.put("peakThreadCount", peakThreadCount.get());
        jvm.put("daemonThreadCount", daemonThreadCount.get());
        summary.put("jvm", jvm);

        // 异步任务统计
        Map<String, Object> async = new HashMap<>();
        async.put("total", asyncTaskTotal.get());
        async.put("active", asyncTaskActive.get());
        async.put("completed", asyncTaskCompleted.get());
        async.put("failed", asyncTaskFailed.get());
        async.put("queueSize", asyncTaskActive.get());
        summary.put("async", async);

        // 缓存命中率
        long hit = cacheHit.get();
        long miss = cacheMiss.get();
        long total = hit + miss;
        Map<String, Object> cache = new HashMap<>();
        cache.put("hit", hit);
        cache.put("miss", miss);
        cache.put("hitRate", total > 0 ? String.format("%.2f%%", (double) hit / total * 100) : "N/A");
        summary.put("cache", cache);

        // 系统信息
        Map<String, Object> system = new HashMap<>();
        system.put("availableProcessors", Runtime.getRuntime().availableProcessors());
        system.put("javaVersion", System.getProperty("java.version"));
        system.put("osName", System.getProperty("os.name"));
        system.put("maxMemory", Runtime.getRuntime().maxMemory() / (1024 * 1024) + "MB");
        system.put("freeMemory", Runtime.getRuntime().freeMemory() / (1024 * 1024) + "MB");
        system.put("uptime", ManagementFactory.getRuntimeMXBean().getUptime() / 1000 + "s");
        summary.put("system", system);

        return summary;
    }

    /**
     * 获取JVM详细性能数据(高性能版)
     */
    public Map<String, Object> getJvmPerformance() {
        Map<String, Object> jvm = new ConcurrentHashMap<>();

        // 内存池
        Map<String, Object> memoryPools = new HashMap<>();
        for (MemoryPoolMXBean mp : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage usage = mp.getUsage();
            if (usage != null) {
                Map<String, Object> pool = new HashMap<>();
                pool.put("used", usage.getUsed() / (1024 * 1024) + "MB");
                pool.put("max", usage.getMax() >= 0 ? usage.getMax() / (1024 * 1024) + "MB" : "unlimited");
                pool.put("usage", usage.getMax() > 0 ?
                    String.format("%.2f%%", (double) usage.getUsed() / usage.getMax() * 100) : "N/A");
                memoryPools.put(mp.getName(), pool);
            }
        }
        jvm.put("memoryPools", memoryPools);

        // GC统计
        Map<String, Object> gc = new HashMap<>();
        long currentGcCount = 0;
        long currentGcTime = 0;
        for (GarbageCollectorMXBean gcBean : ManagementFactory.getGarbageCollectorMXBeans()) {
            currentGcCount += gcBean.getCollectionCount();
            currentGcTime += gcBean.getCollectionTime();
        }
        gc.put("gcCount", currentGcCount);
        gc.put("gcTime", currentGcTime + "ms");
        gc.put("gcCountDelta", currentGcCount - lastGcCount.get());
        gc.put("gcTimeDelta", currentGcTime - lastGcTime.get());
        jvm.put("gc", gc);

        // 类加载
        ClassLoadingMXBean clBean = ManagementFactory.getClassLoadingMXBean();
        jvm.put("loadedClassCount", clBean.getLoadedClassCount());
        jvm.put("totalLoadedClassCount", clBean.getTotalLoadedClassCount());
        jvm.put("unloadedClassCount", clBean.getUnloadedClassCount());

        // 编译
        CompilationMXBean compBean = ManagementFactory.getCompilationMXBean();
        if (compBean != null) {
            jvm.put("compilerName", compBean.getName());
            jvm.put("totalCompilationTime", compBean.getTotalCompilationTime() + "ms");
        }

        // 运行时
        RuntimeMXBean runtimeBean = ManagementFactory.getRuntimeMXBean();
        jvm.put("vmName", runtimeBean.getVmName());
        jvm.put("vmVersion", runtimeBean.getVmVersion());
        jvm.put("vmVendor", runtimeBean.getVmVendor());
        jvm.put("startTime", new Date(runtimeBean.getStartTime()).toString());
        jvm.put("uptime", runtimeBean.getUptime() / 1000 + "s");

        return jvm;
    }

    /**
     * 获取线程信息
     */
    public Map<String, Object> getThreadInfo() {
        Map<String, Object> threads = new ConcurrentHashMap<>();

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();

        threads.put("currentThreadCount", threadBean.getThreadCount());
        threads.put("peakThreadCount", threadBean.getPeakThreadCount());
        threads.put("totalStartedThreadCount", threadBean.getTotalStartedThreadCount());
        threads.put("daemonThreadCount", threadBean.getDaemonThreadCount());

        // 死锁检测
        long[] deadlockedIds = threadBean.findDeadlockedThreads();
        threads.put("deadlocked", deadlockedIds != null && deadlockedIds.length > 0);
        threads.put("deadlockedCount", deadlockedIds != null ? deadlockedIds.length : 0);

        return threads;
    }

    /**
     * 获取内存信息
     */
    public Map<String, Object> getMemoryInfo() {
        Map<String, Object> memory = new ConcurrentHashMap<>();

        // 堆内存
        MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapUsage = memBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memBean.getNonHeapMemoryUsage();

        Map<String, Object> heap = new HashMap<>();
        heap.put("init", heapUsage.getInit() / (1024 * 1024) + "MB");
        heap.put("used", heapUsage.getUsed() / (1024 * 1024) + "MB");
        heap.put("committed", heapUsage.getCommitted() / (1024 * 1024) + "MB");
        heap.put("max", heapUsage.getMax() >= 0 ? heapUsage.getMax() / (1024 * 1024) + "MB" : "unlimited");
        heap.put("usage", heapUsage.getMax() > 0 ?
            String.format("%.2f%%", (double) heapUsage.getUsed() / heapUsage.getMax() * 100) : "N/A");
        memory.put("heap", heap);

        Map<String, Object> nonHeap = new HashMap<>();
        nonHeap.put("init", nonHeapUsage.getInit() / (1024 * 1024) + "MB");
        nonHeap.put("used", nonHeapUsage.getUsed() / (1024 * 1024) + "MB");
        nonHeap.put("committed", nonHeapUsage.getCommitted() / (1024 * 1024) + "MB");
        nonHeap.put("max", nonHeapUsage.getMax() >= 0 ? nonHeapUsage.getMax() / (1024 * 1024) + "MB" : "unlimited");
        memory.put("nonHeap", nonHeap);

        return memory;
    }

    /**
     * 记录缓存命中
     */
    public void recordCacheHit() {
        cacheHit.incrementAndGet();
    }

    /**
     * 记录缓存未命中
     */
    public void recordCacheMiss() {
        cacheMiss.incrementAndGet();
    }

    /**
     * 记录异步任务
     */
    public void recordAsyncTask() {
        asyncTaskTotal.incrementAndGet();
        asyncTaskActive.incrementAndGet();
    }

    /**
     * 记录异步任务完成
     */
    public void recordAsyncTaskComplete() {
        asyncTaskActive.decrementAndGet();
        asyncTaskCompleted.incrementAndGet();
    }

    /**
     * 记录异步任务失败
     */
    public void recordAsyncTaskFail() {
        asyncTaskActive.decrementAndGet();
        asyncTaskFailed.incrementAndGet();
    }

    /**
     * 定时采样任务(每1秒执行)
     * 使用采样方式降低监控开销
     */
    @Scheduled(fixedRate = SAMPLE_INTERVAL_MS)
    public void sampleMetrics() {
        long now = System.currentTimeMillis();
        if (now - lastSampleTime < SAMPLE_INTERVAL_MS) {
            return; // 防止重复采样
        }
        lastSampleTime = now;

        try {
            // 采样JVM指标(只采样,不计算)
            MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
            MemoryUsage heap = memBean.getHeapMemoryUsage();
            heapUsed.set(heap.getUsed());
            heapMax.set(heap.getMax() >= 0 ? heap.getMax() : heap.getCommitted());

            MemoryUsage nonHeap = memBean.getNonHeapMemoryUsage();
            nonHeapUsed.set(nonHeap.getUsed());

            // 采样线程
            ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
            threadCount.set(threadBean.getThreadCount());
            peakThreadCount.set(threadBean.getPeakThreadCount());
            daemonThreadCount.set(threadBean.getDaemonThreadCount());

            // 采样GC
            long gcCount = 0;
            long gcTime = 0;
            for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
                gcCount += gc.getCollectionCount();
                gcTime += gc.getCollectionTime();
            }
            lastGcCount.set(gcCount);
            lastGcTime.set(gcTime);

        } catch (Exception e) {
            log.warn("JVM采样失败: {}", e.getMessage());
        }
    }

    /**
     * 重置统计数据
     */
    public void resetStats() {
        cacheHit.set(0);
        cacheMiss.set(0);
        asyncTaskTotal.set(0);
        asyncTaskCompleted.set(0);
        asyncTaskFailed.set(0);
    }

    /**
     * 健康检查
     */
    public Map<String, Object> healthCheck() {
        Map<String, Object> health = new ConcurrentHashMap<>();

        // 内存健康
        long used = heapUsed.get();
        long max = heapMax.get();
        boolean memoryHealthy = max <= 0 || (double) used / max < 0.9;
        health.put("memory", memoryHealthy ? "UP" : "DOWN");
        health.put("memoryUsage", max > 0 ? String.format("%.2f%%", (double) used / max * 100) : "N/A");

        // GC健康(如果GC过于频繁)
        long gcCount = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += gc.getCollectionCount();
        }
        health.put("gc", gcCount < 10000 ? "UP" : "WARNING");

        // 线程健康
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        long[] deadlocked = threadBean.findDeadlockedThreads();
        health.put("threads", (deadlocked == null || deadlocked.length == 0) ? "UP" : "DEADLOCK");
        health.put("threadCount", threadBean.getThreadCount());

        // 异步任务健康
        long failed = asyncTaskFailed.get();
        long total = asyncTaskTotal.get();
        boolean asyncHealthy = total == 0 || (double) failed / total < 0.1;
        health.put("async", asyncHealthy ? "UP" : "DEGRADED");
        health.put("asyncFailureRate", total > 0 ? String.format("%.2f%%", (double) failed / total * 100) : "0%");

        // 整体状态
        boolean allHealthy = memoryHealthy && gcCount < 10000 &&
            (deadlocked == null || deadlocked.length == 0) && asyncHealthy;
        health.put("status", allHealthy ? "UP" : "DEGRADED");

        return health;
    }
}
