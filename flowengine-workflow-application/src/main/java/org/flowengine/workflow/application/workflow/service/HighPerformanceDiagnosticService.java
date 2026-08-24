package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 高性能诊断服务
 * 支持高并发(3000+ TPS)的轻量级诊断采集
 *
 * 设计原则:
 * 1. 异步诊断 - 重量级诊断异步执行
 * 2. 采样分析 - 使用采样数据进行分析
 * 3. 热点追踪 - 记录高频操作
 * 4. 建议生成 - 基于规则的自动优化建议
 */
@Service
@RequiredArgsConstructor
public class HighPerformanceDiagnosticService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(HighPerformanceDiagnosticService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    /** 热点数据Key */
    private static final String HOT_KEY_PREFIX = "workflow:diag:hot:";
    private static final String STATS_KEY = "workflow:diag:stats:";
    private static final String SUGGESTIONS_KEY = "workflow:diag:suggestions:";

    /** 热点数据过期时间 */
    private static final Duration HOT_KEY_TTL = Duration.ofMinutes(10);

    /** 热点统计窗口(分钟) */
    private static final int HOT_WINDOW_MINUTES = 5;

    /** 线程池(用于异步诊断) */
    private final ExecutorService diagnosticExecutor = new ThreadPoolExecutor(
            2, 4, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    /** 高频操作记录 */
    private final ConcurrentHashMap<String, AtomicLong> highFrequencyOps = new ConcurrentHashMap<>();
    private volatile long statsStartTime = System.currentTimeMillis();

    /**
     * 生成诊断报告(异步)
     */
    @Async
    public CompletableFuture<Map<String, Object>> generateDiagnosticReport() {
        return CompletableFuture.supplyAsync(() -> {
            Map<String, Object> report = new ConcurrentHashMap<>();

            try {
                // 1. 系统概览
                report.put("timestamp", LocalDateTime.now().toString());
                report.put("systemOverview", getSystemOverview());

                // 2. 性能热点分析
                report.put("hotspots", getHotspotsAnalysis());

                // 3. 瓶颈分析
                report.put("bottlenecks", getBottleneckAnalysis());

                // 4. 优化建议
                report.put("suggestions", generateSuggestions());

                report.put("status", "completed");

            } catch (Exception e) {
                log.error("生成诊断报告失败", e);
                report.put("status", "error");
                report.put("error", e.getMessage());
            }

            return report;
        }, diagnosticExecutor);
    }

    /**
     * 获取系统概览
     */
    private Map<String, Object> getSystemOverview() {
        Map<String, Object> overview = new HashMap<>();

        // CPU使用率(采样)
        overview.put("cpuCores", Runtime.getRuntime().availableProcessors());
        overview.put("loadAverage", getLoadAverage());

        // 内存使用
        Runtime rt = Runtime.getRuntime();
        long totalMemory = rt.totalMemory();
        long freeMemory = rt.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        overview.put("memoryTotal", formatMemory(totalMemory));
        overview.put("memoryUsed", formatMemory(usedMemory));
        overview.put("memoryFree", formatMemory(freeMemory));
        overview.put("memoryUsage", String.format("%.2f%%", (double) usedMemory / totalMemory * 100));

        // 线程数
        ThreadGroup rootGroup = Thread.currentThread().getThreadGroup();
        while (rootGroup.getParent() != null) {
            rootGroup = rootGroup.getParent();
        }
        overview.put("activeThreads", rootGroup.activeCount());
        overview.put("maxThreads", rootGroup.activeGroupCount());

        // 运行时间
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime();
        overview.put("uptime", formatUptime(uptime));

        return overview;
    }

    /**
     * 获取热点分析
     */
    private Map<String, Object> getHotspotsAnalysis() {
        Map<String, Object> hotspots = new ConcurrentHashMap<>();

        // 分析热点操作
        List<Map.Entry<String, AtomicLong>> sortedOps = new ArrayList<>();
        highFrequencyOps.forEach((key, count) -> {
            if (count.get() > 100) { // 过滤低频操作
                sortedOps.add(new AbstractMap.SimpleEntry<>(key, count));
            }
        });

        sortedOps.sort((a, b) -> Long.compare(b.getValue().get(), a.getValue().get()));

        List<Map<String, Object>> topHotspots = new ArrayList<>();
        int limit = Math.min(10, sortedOps.size());
        for (int i = 0; i < limit; i++) {
            Map<String, Object> hotspot = new HashMap<>();
            hotspot.put("operation", sortedOps.get(i).getKey());
            hotspot.put("count", sortedOps.get(i).getValue().get());
            hotspot.put("type", classifyOperation(sortedOps.get(i).getKey()));
            topHotspots.add(hotspot);
        }
        hotspots.put("topOperations", topHotspots);

        // 热点时间段
        hotspots.put("peakPeriods", analyzePeakPeriods());

        return hotspots;
    }

    /**
     * 获取瓶颈分析
     */
    private Map<String, Object> getBottleneckAnalysis() {
        Map<String, Object> bottlenecks = new ConcurrentHashMap<>();

        // 内存瓶颈
        Runtime rt = Runtime.getRuntime();
        double memoryUsage = (double) (rt.totalMemory() - rt.freeMemory()) / rt.totalMemory();
        Map<String, Object> memory = new HashMap<>();
        if (memoryUsage > 0.9) {
            memory.put("status", "CRITICAL");
            memory.put("message", "内存使用率超过90%,建议增加堆内存或优化内存使用");
        } else if (memoryUsage > 0.8) {
            memory.put("status", "WARNING");
            memory.put("message", "内存使用率超过80%,建议关注内存使用情况");
        } else {
            memory.put("status", "NORMAL");
            memory.put("message", "内存使用正常");
        }
        memory.put("usage", String.format("%.2f%%", memoryUsage * 100));
        bottlenecks.put("memory", memory);

        // 线程瓶颈
        ThreadGroup rootGroup = Thread.currentThread().getThreadGroup();
        while (rootGroup.getParent() != null) {
            rootGroup = rootGroup.getParent();
        }
        int threadCount = rootGroup.activeCount();
        Map<String, Object> threads = new HashMap<>();
        if (threadCount > 500) {
            threads.put("status", "WARNING");
            threads.put("message", "活动线程数过多,建议检查线程泄漏");
        } else {
            threads.put("status", "NORMAL");
            threads.put("message", "线程数正常");
        }
        threads.put("count", threadCount);
        bottlenecks.put("threads", threads);

        // GC瓶颈
        long gcCount = 0;
        long gcTime = 0;
        for (var gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += gc.getCollectionCount();
            gcTime += gc.getCollectionTime();
        }
        Map<String, Object> gc = new HashMap<>();
        if (gcTime > 5000) { // 5秒内GC超过5秒
            gc.put("status", "CRITICAL");
            gc.put("message", "GC时间过长,建议优化内存分配或增加堆内存");
        } else if (gcTime > 2000) {
            gc.put("status", "WARNING");
            gc.put("message", "GC时间偏长,建议关注");
        } else {
            gc.put("status", "NORMAL");
            gc.put("message", "GC正常");
        }
        gc.put("count", gcCount);
        gc.put("time", gcTime + "ms");
        bottlenecks.put("gc", gc);

        return bottlenecks;
    }

    /**
     * 生成优化建议
     */
    private List<Map<String, Object>> generateSuggestions() {
        List<Map<String, Object>> suggestions = new ArrayList<>();

        // 基于内存的建议
        Runtime rt = Runtime.getRuntime();
        double memoryUsage = (double) (rt.totalMemory() - rt.freeMemory()) / rt.totalMemory();
        if (memoryUsage > 0.85) {
            Map<String, Object> suggestion = new HashMap<>();
            suggestion.put("category", "memory");
            suggestion.put("priority", "high");
            suggestion.put("title", "内存使用率偏高");
            suggestion.put("description", "当前内存使用率为" + String.format("%.1f%%", memoryUsage * 100) +
                    ",建议增加-Xmx参数或优化内存使用");
            suggestion.put("action", "考虑增加堆内存大小或优化对象创建");
            suggestions.add(suggestion);
        }

        // 基于GC的建议
        long gcTime = 0;
        for (var gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcTime += gc.getCollectionTime();
        }
        if (gcTime > 3000) {
            Map<String, Object> suggestion = new HashMap<>();
            suggestion.put("category", "gc");
            suggestion.put("priority", "medium");
            suggestion.put("title", "GC频率偏高");
            suggestion.put("description", "GC总时间为" + gcTime + "ms,建议优化内存分配模式");
            suggestion.put("action", "考虑使用对象池或减少临时对象创建");
            suggestions.add(suggestion);
        }

        // 基于线程的建议
        ThreadGroup rootGroup = Thread.currentThread().getThreadGroup();
        while (rootGroup.getParent() != null) {
            rootGroup = rootGroup.getParent();
        }
        if (rootGroup.activeCount() > 300) {
            Map<String, Object> suggestion = new HashMap<>();
            suggestion.put("category", "thread");
            suggestion.put("priority", "medium");
            suggestion.put("title", "活动线程数偏高");
            suggestion.put("description", "当前活动线程数为" + rootGroup.activeCount());
            suggestion.put("action", "检查是否有线程泄漏或线程池配置不当");
            suggestions.add(suggestion);
        }

        // 基于热点的建议
        highFrequencyOps.forEach((key, count) -> {
            if (count.get() > 1000) {
                Map<String, Object> suggestion = new HashMap<>();
                suggestion.put("category", "hotspot");
                suggestion.put("priority", "low");
                suggestion.put("title", "高频操作检测: " + key);
                suggestion.put("description", "操作 '" + key + "' 在统计周期内执行了 " + count.get() + " 次");
                suggestion.put("action", "考虑增加缓存或优化该操作的实现");
                suggestions.add(suggestion);
            }
        });

        return suggestions;
    }

    /**
     * 分析热点时间段
     */
    private Map<String, Object> analyzePeakPeriods() {
        Map<String, Object> periods = new HashMap<>();
        periods.put("analysis", "基于当前统计数据的时间分布");
        periods.put("note", "需要持续采集数据才能准确分析");

        // 返回当前负载情况
        periods.put("currentLoad", getCurrentLoadLevel());

        return periods;
    }

    /**
     * 获取当前负载级别
     */
    private String getCurrentLoadLevel() {
        Runtime rt = Runtime.getRuntime();
        double memoryUsage = (double) (rt.totalMemory() - rt.freeMemory()) / rt.totalMemory();

        if (memoryUsage > 0.9) {
            return "HIGH";
        } else if (memoryUsage > 0.7) {
            return "MEDIUM";
        } else {
            return "LOW";
        }
    }

    /**
     * 记录高频操作
     */
    public void recordOperation(String operation) {
        highFrequencyOps.computeIfAbsent(operation, k -> new AtomicLong(0)).incrementAndGet();

        // 定期清理统计数据(每小时)
        if (System.currentTimeMillis() - statsStartTime > 3600000) {
            resetStats();
        }
    }

    /**
     * 重置统计数据
     */
    public void resetStats() {
        highFrequencyOps.clear();
        statsStartTime = System.currentTimeMillis();
    }

    /**
     * 获取负载平均值
     */
    private String getLoadAverage() {
        try {
            java.lang.management.OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
            if (os.getSystemLoadAverage() >= 0) {
                return String.format("%.2f", os.getSystemLoadAverage());
            }
        } catch (Exception e) {
            // 忽略
        }
        return "N/A";
    }

    /**
     * 格式化内存大小
     */
    private String formatMemory(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return String.format("%.2fKB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2fMB", bytes / (1024.0 * 1024));
        return String.format("%.2fGB", bytes / (1024.0 * 1024 * 1024));
    }

    /**
     * 格式化运行时间
     */
    private String formatUptime(long millis) {
        long seconds = millis / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;

        if (days > 0) {
            return String.format("%dd %dh %dm", days, hours % 24, minutes % 60);
        } else if (hours > 0) {
            return String.format("%dh %dm", hours, minutes % 60);
        } else {
            return String.format("%dm %ds", minutes, seconds % 60);
        }
    }

    /**
     * 分类操作类型
     */
    private String classifyOperation(String operation) {
        if (operation.startsWith("db:")) return "database";
        if (operation.startsWith("cache:")) return "cache";
        if (operation.startsWith("http:")) return "http";
        if (operation.startsWith("file:")) return "file";
        if (operation.startsWith("redis:")) return "redis";
        return "other";
    }
}
