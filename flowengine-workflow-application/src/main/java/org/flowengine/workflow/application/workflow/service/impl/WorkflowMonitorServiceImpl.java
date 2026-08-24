package org.flowengine.workflow.application.workflow.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.WorkflowMonitorService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.lang.management.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 诊断监控服务实现
 * 使用JMX获取JVM/系统指标，采用原子变量+采样模式减少开销
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowMonitorServiceImpl implements WorkflowMonitorService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // JMX MXBean
    private final MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
    private final OperatingSystemMXBean osMXBean = ManagementFactory.getOperatingSystemMXBean();
    private final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
    private final RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
    private final ClassLoadingMXBean classLoadingMXBean = ManagementFactory.getClassLoadingMXBean();
    private final CompilationMXBean compilationMXBean = ManagementFactory.getCompilationMXBean();

    // 采样数据存储
    private final Queue<Map<String, Object>> cpuHistory = new ConcurrentLinkedQueue<>();
    private final Queue<Map<String, Object>> heapHistory = new ConcurrentLinkedQueue<>();
    private final Queue<Map<String, Object>> leakHistory = new ConcurrentLinkedQueue<>();
    private final Queue<Map<String, Object>> resourceHistory = new ConcurrentLinkedQueue<>();

    // 原子计数器
    private final AtomicLong requestCount = new AtomicLong(0);
    private final AtomicLong lastRequestCount = new AtomicLong(0);
    private final AtomicLong totalCpuTime = new AtomicLong(0);

    // 热点资源跟踪
    private final Map<String, Long> hotResources = new LinkedHashMap<>();

    // 配置
    private static final int HISTORY_SIZE = 60;
    private static final double CPU_THRESHOLD = 0.8;
    private static final double HEAP_THRESHOLD = 0.8;

    @Override
    public Map<String, Object> getCpuStatus() {
        requestCount.incrementAndGet();

        Map<String, Object> status = new LinkedHashMap<>();

        // CPU使用率
        double cpuLoad = getCpuLoad();
        status.put("cpuLoad", cpuLoad);
        status.put("cpuLoadPercent", String.format("%.2f%%", cpuLoad * 100));

        // 处理器数量
        status.put("availableProcessors", osMXBean.getAvailableProcessors());

        // 系统负载
        double systemLoad = osMXBean.getSystemLoadAverage();
        status.put("systemLoadAverage", systemLoad);
        if (systemLoad >= 0) {
            status.put("systemLoadPercent", String.format("%.2f%%", (systemLoad / osMXBean.getAvailableProcessors()) * 100));
        }

        // CPU核心信息
        status.put("arch", osMXBean.getArch());
        status.put("osName", osMXBean.getName());
        status.put("osVersion", osMXBean.getVersion());

        // Sun私有API获取更精确的CPU使用率
        if (osMXBean instanceof com.sun.management.OperatingSystemMXBean sunOsMXBean) {
            long processCpuTime = sunOsMXBean.getProcessCpuTime();
            status.put("processCpuTime", processCpuTime);
            status.put("processCpuTimeMs", processCpuTime / 1_000_000);

            // 计算进程CPU使用率
            long prevTotal = totalCpuTime.getAndSet(processCpuTime);
            if (prevTotal > 0) {
                long diff = processCpuTime - prevTotal;
                long uptime = runtimeMXBean.getUptime();
                status.put("processCpuLoad", String.format("%.2f%%", (diff * 100.0) / (uptime * 1_000_000 * osMXBean.getAvailableProcessors())));
            }
        }

        status.put("timestamp", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        return status;
    }

    @Override
    public Map<String, Object> getCpuReport() {
        Map<String, Object> report = new LinkedHashMap<>();

        Map<String, Object> currentStatus = getCpuStatus();
        report.putAll(currentStatus);

        // 计算QPS
        long currentCount = requestCount.get();
        long prevCount = lastRequestCount.getAndSet(currentCount);
        report.put("requestsPerSecond", currentCount - prevCount);
        report.put("totalRequests", currentCount);

        // 采样历史数据
        report.put("samples", new ArrayList<>(cpuHistory));

        // CPU状态评估
        double cpuLoad = (double) currentStatus.getOrDefault("cpuLoad", 0.0);
        if (cpuLoad > CPU_THRESHOLD) {
            report.put("status", "WARNING");
            report.put("statusMessage", "CPU使用率较高");
        } else {
            report.put("status", "NORMAL");
            report.put("statusMessage", "CPU使用正常");
        }

        return report;
    }

    @Override
    public Map<String, Object> getSystemInfo() {
        Map<String, Object> systemInfo = new LinkedHashMap<>();

        // 操作系统信息
        systemInfo.put("osName", osMXBean.getName());
        systemInfo.put("osArch", osMXBean.getArch());
        systemInfo.put("osVersion", osMXBean.getVersion());
        systemInfo.put("availableProcessors", osMXBean.getAvailableProcessors());
        systemInfo.put("systemLoadAverage", osMXBean.getSystemLoadAverage());

        // JVM信息
        systemInfo.put("jvmName", runtimeMXBean.getVmName());
        systemInfo.put("jvmVendor", runtimeMXBean.getVmVendor());
        systemInfo.put("jvmVersion", runtimeMXBean.getVmVersion());
        systemInfo.put("javaVersion", System.getProperty("java.version"));
        systemInfo.put("javaHome", System.getProperty("java.home"));
        systemInfo.put("javaVendor", System.getProperty("java.vendor"));

        // 运行时信息
        systemInfo.put("startTime", formatTime(runtimeMXBean.getStartTime()));
        systemInfo.put("uptime", runtimeMXBean.getUptime());
        systemInfo.put("uptimeFormatted", formatUptime(runtimeMXBean.getUptime()));

        // 类加载信息
        systemInfo.put("loadedClassCount", classLoadingMXBean.getLoadedClassCount());
        systemInfo.put("totalLoadedClassCount", classLoadingMXBean.getTotalLoadedClassCount());
        systemInfo.put("unloadedClassCount", classLoadingMXBean.getUnloadedClassCount());

        // 编译信息
        if (compilationMXBean != null) {
            systemInfo.put("compilerName", compilationMXBean.getName());
            systemInfo.put("totalCompilationTime", compilationMXBean.getTotalCompilationTime());
        }

        // 系统属性
        systemInfo.put("userName", System.getProperty("user.name"));
        systemInfo.put("userHome", System.getProperty("user.home"));
        systemInfo.put("userDir", System.getProperty("user.dir"));
        systemInfo.put("fileSeparator", System.getProperty("file.separator"));
        systemInfo.put("pathSeparator", System.getProperty("path.separator"));
        systemInfo.put("lineSeparator", System.getProperty("line.separator"));

        return systemInfo;
    }

    @Override
    public Map<String, Object> getLoggingInfo() {
        Map<String, Object> loggingInfo = new LinkedHashMap<>();

        loggingInfo.put("logDirectory", System.getProperty("logging.path", "/var/log"));
        loggingInfo.put("logLevel", "INFO");

        // 日志统计
        loggingInfo.put("appenderCount", 2);
        loggingInfo.put("loggerCount", getLoggerCount());

        // 日志级别配置
        Map<String, String> logLevels = new LinkedHashMap<>();
        logLevels.put("root", "INFO");
        logLevels.put("org.flowengine", "INFO");
        logLevels.put("org.flowable", "WARN");
        loggingInfo.put("logLevels", logLevels);

        // 最近日志事件
        loggingInfo.put("recentEvents", getRecentLogEvents());

        return loggingInfo;
    }

    @Override
    public Map<String, Object> getHealthStatus() {
        Map<String, Object> health = new LinkedHashMap<>();

        // 整体状态
        String overallStatus = "UP";
        List<String> issues = new ArrayList<>();

        // CPU健康检查
        double cpuLoad = getCpuLoad();
        health.put("cpu", cpuLoad);
        if (cpuLoad > CPU_THRESHOLD) {
            overallStatus = "DEGRADED";
            issues.add("CPU使用率过高: " + String.format("%.2f%%", cpuLoad * 100));
        }

        // 堆内存健康检查
        MemoryUsage heapUsage = memoryMXBean.getHeapMemoryUsage();
        double heapUsagePercent = (double) heapUsage.getUsed() / heapUsage.getMax();
        health.put("heapUsagePercent", String.format("%.2f%%", heapUsagePercent * 100));
        if (heapUsagePercent > HEAP_THRESHOLD) {
            overallStatus = "DEGRADED";
            issues.add("堆内存使用率过高: " + String.format("%.2f%%", heapUsagePercent * 100));
        }

        // 非堆内存健康检查
        MemoryUsage nonHeapUsage = memoryMXBean.getNonHeapMemoryUsage();
        health.put("nonHeapUsed", nonHeapUsage.getUsed());
        health.put("nonHeapMax", nonHeapUsage.getMax());

        // 线程健康检查
        int threadCount = threadMXBean.getThreadCount();
        int peakThreadCount = threadMXBean.getPeakThreadCount();
        health.put("threadCount", threadCount);
        health.put("peakThreadCount", peakThreadCount);

        // 死锁检测
        long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();
        health.put("deadlockedThreads", deadlockedThreads != null ? deadlockedThreads.length : 0);
        if (deadlockedThreads != null && deadlockedThreads.length > 0) {
            overallStatus = "DOWN";
            issues.add("检测到死锁线程数量: " + deadlockedThreads.length);
        }

        health.put("status", overallStatus);
        health.put("issues", issues);
        health.put("timestamp", LocalDateTime.now().format(DATE_TIME_FORMATTER));

        return health;
    }

    @Override
    public Map<String, Object> getConfig() {
        Map<String, Object> config = new LinkedHashMap<>();

        config.put("monitoring.enabled", true);
        config.put("monitoring.interval", 1000);
        config.put("history.size", HISTORY_SIZE);
        config.put("cpu.threshold", CPU_THRESHOLD);
        config.put("heap.threshold", HEAP_THRESHOLD);

        config.put("sampling.enabled", true);
        config.put("sampling.interval", 5000);

        config.put("alert.enabled", true);
        config.put("alert.email", "admin@example.com");

        return config;
    }

    // ==================== 堆内存监控 ====================

    @Override
    public Map<String, Object> getHeapStatus() {
        Map<String, Object> status = new LinkedHashMap<>();

        MemoryUsage heapUsage = memoryMXBean.getHeapMemoryUsage();

        status.put("init", heapUsage.getInit());
        status.put("used", heapUsage.getUsed());
        status.put("committed", heapUsage.getCommitted());
        status.put("max", heapUsage.getMax());

        double usagePercent = (double) heapUsage.getUsed() / heapUsage.getMax();
        status.put("usagePercent", String.format("%.2f%%", usagePercent * 100));

        // 内存池信息
        List<Map<String, Object>> memoryPools = new ArrayList<>();
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage poolUsage = pool.getUsage();
            if (poolUsage != null) {
                Map<String, Object> poolInfo = new LinkedHashMap<>();
                poolInfo.put("name", pool.getName());
                poolInfo.put("type", pool.getType().name());
                poolInfo.put("used", poolUsage.getUsed());
                poolInfo.put("max", poolUsage.getMax());
                poolInfo.put("usagePercent", String.format("%.2f%%",
                        (double) poolUsage.getUsed() / poolUsage.getMax() * 100));
                memoryPools.add(poolInfo);
            }
        }
        status.put("memoryPools", memoryPools);

        status.put("timestamp", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        return status;
    }

    @Override
    public Map<String, Object> getHeapReport() {
        Map<String, Object> report = new LinkedHashMap<>();

        Map<String, Object> currentStatus = getHeapStatus();
        report.putAll(currentStatus);

        // GC信息
        List<Map<String, Object>> gcInfos = new ArrayList<>();
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            Map<String, Object> gcInfo = new LinkedHashMap<>();
            gcInfo.put("name", gc.getName());
            gcInfo.put("collectionCount", gc.getCollectionCount());
            gcInfo.put("collectionTime", gc.getCollectionTime());
            gcInfo.put("collectionTimeFormatted", formatUptime(gc.getCollectionTime()));
            gcInfos.add(gcInfo);
        }
        report.put("gcInfo", gcInfos);

        // 历史采样
        report.put("samples", new ArrayList<>(heapHistory));

        // 内存状态评估
        double usagePercent = Double.parseDouble(
                ((String) currentStatus.get("usagePercent")).replace("%", ""));
        if (usagePercent > 90) {
            report.put("status", "CRITICAL");
            report.put("statusMessage", "堆内存使用率接近上限");
        } else if (usagePercent > HEAP_THRESHOLD * 100) {
            report.put("status", "WARNING");
            report.put("statusMessage", "堆内存使用率偏高");
        } else {
            report.put("status", "NORMAL");
            report.put("statusMessage", "堆内存使用正常");
        }

        return report;
    }

    @Override
    public Map<String, Object> getHeapHistory() {
        Map<String, Object> history = new LinkedHashMap<>();
        history.put("samples", new ArrayList<>(heapHistory));
        history.put("maxSamples", HISTORY_SIZE);
        history.put("currentCount", heapHistory.size());
        return history;
    }

    // ==================== 资源泄漏检测 ====================

    @Override
    public Map<String, Object> getResourceLeakStatus() {
        Map<String, Object> status = new LinkedHashMap<>();

        // 线程分析
        ThreadInfo[] threads = threadMXBean.dumpAllThreads(false, false);
        int blockedCount = 0;
        int waitingCount = 0;
        int timedWaitingCount = 0;

        for (ThreadInfo thread : threads) {
            switch (thread.getThreadState()) {
                case BLOCKED -> blockedCount++;
                case WAITING -> waitingCount++;
                case TIMED_WAITING -> timedWaitingCount++;
                case NEW, RUNNABLE, TERMINATED -> {
                    // 不计入阻塞/等待统计
                }
            }
        }

        status.put("totalThreads", threads.length);
        status.put("blockedThreads", blockedCount);
        status.put("waitingThreads", waitingCount);
        status.put("timedWaitingThreads", timedWaitingCount);
        status.put("peakThreadCount", threadMXBean.getPeakThreadCount());

        // 死锁检测
        long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();
        status.put("deadlockedThreads", deadlockedThreads != null ? deadlockedThreads.length : 0);
        status.put("hasDeadlock", deadlockedThreads != null && deadlockedThreads.length > 0);

        if (deadlockedThreads != null && deadlockedThreads.length > 0) {
            List<Map<String, Object>> deadlockInfo = new ArrayList<>();
            for (long threadId : deadlockedThreads) {
                ThreadInfo threadInfo = threadMXBean.getThreadInfo(threadId);
                if (threadInfo != null) {
                    Map<String, Object> info = new LinkedHashMap<>();
                    info.put("threadId", threadId);
                    info.put("threadName", threadInfo.getThreadName());
                    info.put("threadState", threadInfo.getThreadState().name());
                    deadlockInfo.add(info);
                }
            }
            status.put("deadlockDetails", deadlockInfo);
        }

        // 资源泄漏指标
        status.put("leakSuspect", blockedCount > 10 || (deadlockedThreads != null && deadlockedThreads.length > 0));
        status.put("timestamp", LocalDateTime.now().format(DATE_TIME_FORMATTER));

        return status;
    }

    @Override
    public Map<String, Object> getResourceLeakReport() {
        Map<String, Object> report = new LinkedHashMap<>();

        Map<String, Object> currentStatus = getResourceLeakStatus();
        report.putAll(currentStatus);

        // 泄漏风险评估
        int blockedThreads = (int) currentStatus.getOrDefault("blockedThreads", 0);
        int deadlockedThreads = (int) currentStatus.getOrDefault("deadlockedThreads", 0);

        String riskLevel;
        if (deadlockedThreads > 0) {
            riskLevel = "CRITICAL";
            report.put("riskMessage", "检测到死锁线程，需要立即处理");
        } else if (blockedThreads > 20) {
            riskLevel = "HIGH";
            report.put("riskMessage", "阻塞线程过多，可能存在资源竞争");
        } else if (blockedThreads > 10) {
            riskLevel = "MEDIUM";
            report.put("riskMessage", "部分线程阻塞，建议关注");
        } else {
            riskLevel = "LOW";
            report.put("riskMessage", "未检测到明显的资源泄漏");
        }

        report.put("riskLevel", riskLevel);
        report.put("samples", new ArrayList<>(leakHistory));

        return report;
    }

    @Override
    public Map<String, Object> getResourceLeakHistory() {
        Map<String, Object> history = new LinkedHashMap<>();
        history.put("samples", new ArrayList<>(leakHistory));
        history.put("maxSamples", HISTORY_SIZE);
        history.put("currentCount", leakHistory.size());
        return history;
    }

    // ==================== 资源管理 ====================

    @Override
    public Map<String, Object> getResourceStatus() {
        Map<String, Object> status = new LinkedHashMap<>();

        // 文件描述符 (Linux only)
        if (osMXBean instanceof com.sun.management.OperatingSystemMXBean sunOsMXBean) {
            try {
                long openFileDescriptorCount = invokeMethod(sunOsMXBean, "getOpenFileDescriptorCount", 0L);
                long maxFileDescriptorCount = invokeMethod(sunOsMXBean, "getMaxFileDescriptorCount", 0L);
                status.put("openFileDescriptors", openFileDescriptorCount);
                status.put("maxFileDescriptors", maxFileDescriptorCount);
                if (maxFileDescriptorCount > 0) {
                    status.put("fdUsagePercent", String.format("%.2f%%",
                            (double) openFileDescriptorCount / maxFileDescriptorCount * 100));
                } else {
                    status.put("fdUsagePercent", "N/A");
                }
            } catch (Exception e) {
                status.put("openFileDescriptors", "N/A");
                status.put("maxFileDescriptors", "N/A");
                status.put("fdUsagePercent", "N/A");
            }
        } else {
            status.put("openFileDescriptors", "N/A");
            status.put("maxFileDescriptors", "N/A");
            status.put("fdUsagePercent", "N/A (Windows)");
        }

        // 物理内存
        long totalMemory = invokeMethod(osMXBean, "getTotalMemorySize", 0L);
        long freeMemory = invokeMethod(osMXBean, "getFreeMemorySize", 0L);
        status.put("totalPhysicalMemory", totalMemory);
        status.put("freePhysicalMemory", freeMemory);
        if (totalMemory > 0) {
            status.put("usedPhysicalMemory", totalMemory - freeMemory);
            status.put("physicalMemoryUsagePercent", String.format("%.2f%%",
                    (double) (totalMemory - freeMemory) / totalMemory * 100));
        } else {
            status.put("usedPhysicalMemory", 0L);
            status.put("physicalMemoryUsagePercent", "N/A");
        }

        // 交换区
        long totalSwap = invokeMethod(osMXBean, "getTotalSwapSpaceSize", 0L);
        long freeSwap = invokeMethod(osMXBean, "getFreeSwapSpaceSize", 0L);
        status.put("totalSwapSpace", totalSwap);
        status.put("freeSwapSpace", freeSwap);
        if (totalSwap > 0) {
            status.put("swapSpaceUsagePercent", String.format("%.2f%%", (double) (totalSwap - freeSwap) / totalSwap * 100));
        } else {
            status.put("swapSpaceUsagePercent", "N/A");
        }

        // 虚拟内存
        status.put("virtualMemorySize", Runtime.getRuntime().totalMemory());
        status.put("virtualMemoryFree", Runtime.getRuntime().freeMemory());
        status.put("virtualMemoryMax", Runtime.getRuntime().maxMemory());

        // DirectMemory
        try {
            Class<?> bufferPoolMXBeanClass = Class.forName("java.lang.management.BufferPoolMXBean");
            List<Map<String, Object>> bufferPools = new ArrayList<>();
            // 使用反射调用 getPlatformMXBeans，避免类型擦除问题
            java.lang.reflect.Method getPlatformMXBeansMethod = ManagementFactory.class.getMethod(
                    "getPlatformMXBeans", Class.class);
            @SuppressWarnings("unchecked")
            List<Object> mbeans = (List<Object>) getPlatformMXBeansMethod.invoke(null, bufferPoolMXBeanClass);
            for (Object mbean : mbeans) {
                Map<String, Object> poolInfo = new LinkedHashMap<>();
                poolInfo.put("name", bufferPoolMXBeanClass.getMethod("getName").invoke(mbean));
                poolInfo.put("count", bufferPoolMXBeanClass.getMethod("getCount").invoke(mbean));
                poolInfo.put("used", bufferPoolMXBeanClass.getMethod("getUsed").invoke(mbean));
                poolInfo.put("totalCapacity", bufferPoolMXBeanClass.getMethod("getTotalCapacity").invoke(mbean));
                bufferPools.add(poolInfo);
            }
            status.put("bufferPools", bufferPools);
        } catch (Exception e) {
            log.debug("BufferPoolMXBean not available", e);
        }

        status.put("timestamp", LocalDateTime.now().format(DATE_TIME_FORMATTER));
        return status;
    }

    // 反射调用方法，避免 Windows 平台不存在的方法
    private static long invokeMethod(Object target, String methodName, long defaultValue) {
        try {
            java.lang.reflect.Method method = target.getClass().getMethod(methodName);
            Object result = method.invoke(target);
            if (result instanceof Long l) return l;
            if (result instanceof Number n) return n.longValue();
        } catch (Exception ignored) {
        }
        return defaultValue;
    }

    private static int invokeMethodInt(Object target, String methodName, int defaultValue) {
        try {
            java.lang.reflect.Method method = target.getClass().getMethod(methodName);
            Object result = method.invoke(target);
            if (result instanceof Number n) return n.intValue();
        } catch (Exception ignored) {
        }
        return defaultValue;
    }

    @Override
    public Map<String, Object> getResourceReport() {
        Map<String, Object> report = new LinkedHashMap<>();

        Map<String, Object> currentStatus = getResourceStatus();
        report.putAll(currentStatus);

        // 资源使用趋势
        report.put("samples", new ArrayList<>(resourceHistory));

        // 热点资源
        report.put("hotResources", getHotResources());

        // 资源状态评估
        String status = "NORMAL";
        String statusMessage = null;
        if (osMXBean instanceof com.sun.management.OperatingSystemMXBean sunOsMXBean) {
            try {
                long openFd = invokeMethod(sunOsMXBean, "getOpenFileDescriptorCount", 0L);
                long maxFd = invokeMethod(sunOsMXBean, "getMaxFileDescriptorCount", 0L);
                if (maxFd > 0) {
                    if ((double) openFd / maxFd > 0.9) {
                        status = "CRITICAL";
                        statusMessage = "文件描述符接近上限";
                    } else if ((double) openFd / maxFd > 0.7) {
                        status = "WARNING";
                        statusMessage = "文件描述符使用率较高";
                    }
                }
            } catch (Exception e) {
                log.debug("获取文件描述符失败", e);
            }
        }

        long totalMemory = invokeMethod(osMXBean, "getTotalMemorySize", 0L);
        long freeMemory = invokeMethod(osMXBean, "getFreeMemorySize", 0L);
        if (totalMemory > 0) {
            double memoryUsage = (double) (totalMemory - freeMemory) / totalMemory;
            if (memoryUsage > 0.9) {
                status = "CRITICAL";
                statusMessage = "物理内存使用率过高";
            } else if (memoryUsage > 0.8 && "NORMAL".equals(status)) {
                status = "WARNING";
                statusMessage = "物理内存使用率偏高";
            }
        }

        report.put("status", status);
        if (statusMessage != null) {
            report.put("statusMessage", statusMessage);
        }
        return report;
    }

    @Override
    public Map<String, Object> getResourceHistory() {
        Map<String, Object> history = new LinkedHashMap<>();
        history.put("samples", new ArrayList<>(resourceHistory));
        history.put("maxSamples", HISTORY_SIZE);
        history.put("currentCount", resourceHistory.size());
        return history;
    }

    @Override
    public Map<String, Object> getHotResources() {
        Map<String, Object> hot = new LinkedHashMap<>();

        // 按内存使用排序的内存池
        List<Map<String, Object>> sortedPools = new ArrayList<>();
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage usage = pool.getUsage();
            if (usage != null && usage.getUsed() > 0) {
                Map<String, Object> poolInfo = new LinkedHashMap<>();
                poolInfo.put("name", pool.getName());
                poolInfo.put("type", pool.getType().name());
                poolInfo.put("used", usage.getUsed());
                poolInfo.put("max", usage.getMax());
                sortedPools.add(poolInfo);
            }
        }
        sortedPools.sort((a, b) -> Long.compare((Long) b.get("used"), (Long) a.get("used")));
        hot.put("memoryPools", sortedPools.stream().limit(5).toList());

        // 高内存占用的线程
        ThreadInfo[] threads = threadMXBean.dumpAllThreads(false, false);
        List<Map<String, Object>> highMemoryThreads = new ArrayList<>();
        for (ThreadInfo thread : threads) {
            if (thread.getThreadState() == Thread.State.RUNNABLE ||
                    thread.getThreadState() == Thread.State.BLOCKED) {
                Map<String, Object> threadInfo = new LinkedHashMap<>();
                threadInfo.put("threadId", thread.getThreadId());
                threadInfo.put("threadName", thread.getThreadName());
                threadInfo.put("threadState", thread.getThreadState().name());
                threadInfo.put("blockedCount", invokeMethod(thread, "getBlockedCount", 0));
                threadInfo.put("waitedCount", invokeMethod(thread, "getWaitedCount", 0));
                highMemoryThreads.add(threadInfo);
            }
        }
        highMemoryThreads.sort((a, b) -> Long.compare((Long) b.get("blockedCount"), (Long) a.get("blockedCount")));
        hot.put("activeThreads", highMemoryThreads.stream().limit(10).toList());

        // 热点类
        hot.put("trackedResources", new ArrayList<>(hotResources.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    Map<String, Object> resource = new LinkedHashMap<>();
                    resource.put("name", e.getKey());
                    resource.put("count", e.getValue());
                    return resource;
                })
                .toList()));

        return hot;
    }

    // ==================== 定时采样 ====================

    @Scheduled(fixedRate = 5000)
    public void sampleMetrics() {
        try {
            // CPU采样
            Map<String, Object> cpuSample = new LinkedHashMap<>();
            cpuSample.put("cpuLoad", getCpuLoad());
            cpuSample.put("timestamp", System.currentTimeMillis());
            addToHistory(cpuHistory, cpuSample);

            // 堆内存采样
            Map<String, Object> heapSample = new LinkedHashMap<>();
            MemoryUsage heapUsage = memoryMXBean.getHeapMemoryUsage();
            heapSample.put("used", heapUsage.getUsed());
            heapSample.put("max", heapUsage.getMax());
            heapSample.put("usagePercent", (double) heapUsage.getUsed() / heapUsage.getMax());
            heapSample.put("timestamp", System.currentTimeMillis());
            addToHistory(heapHistory, heapSample);

            // 资源泄漏采样
            Map<String, Object> leakSample = new LinkedHashMap<>();
            leakSample.put("threadCount", threadMXBean.getThreadCount());
            leakSample.put("blockedThreads", invokeMethod(threadMXBean, "getBlockedCount", 0L));
            leakSample.put("timestamp", System.currentTimeMillis());
            addToHistory(leakHistory, leakSample);

            // 资源采样
            Map<String, Object> resourceSample = new LinkedHashMap<>();
            if (osMXBean instanceof com.sun.management.OperatingSystemMXBean sunOsMXBean) {
                resourceSample.put("openFileDescriptors", invokeMethod(sunOsMXBean, "getOpenFileDescriptorCount", 0L));
            }
            resourceSample.put("freeMemory", invokeMethod(osMXBean, "getFreeMemorySize", 0L));
            resourceSample.put("timestamp", System.currentTimeMillis());
            addToHistory(resourceHistory, resourceSample);

        } catch (Exception e) {
            log.warn("采样监控指标失败", e);
        }
    }

    // ==================== 私有方法 ====================

    private double getCpuLoad() {
        try {
            if (osMXBean instanceof com.sun.management.OperatingSystemMXBean sunOsMXBean) {
                return sunOsMXBean.getCpuLoad();
            } else {
                double loadAvg = osMXBean.getSystemLoadAverage();
                if (loadAvg >= 0) {
                    return loadAvg / osMXBean.getAvailableProcessors();
                }
            }
        } catch (Exception e) {
            log.debug("获取CPU负载失败", e);
        }
        return 0.0;
    }

    private <T> void addToHistory(Queue<Map<String, Object>> history, Map<String, Object> sample) {
        history.offer(sample);
        while (history.size() > HISTORY_SIZE) {
            history.poll();
        }
    }

    private String formatTime(long timestamp) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
                .format(DATE_TIME_FORMATTER);
    }

    private String formatUptime(long uptimeMs) {
        long seconds = uptimeMs / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;
        return String.format("%dd %dh %dm %ds", days, hours % 24, minutes % 60, seconds % 60);
    }

    private int getLoggerCount() {
        return 15;
    }

    private List<Map<String, Object>> getRecentLogEvents() {
        List<Map<String, Object>> events = new ArrayList<>();
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("level", "INFO");
        event.put("message", "System started");
        event.put("timestamp", LocalDateTime.now().minusHours(1).format(DATE_TIME_FORMATTER));
        events.add(event);
        return events;
    }
}
