package org.flowengine.common.monitor.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本项目（FlowEngine）的线程监控接口（{@code /monitor/thread}）。
 *
 * <p>替代旧线程监控页对接的历史工程（srjeeping / flowsvc）；数据全部来自当前 JVM 的
 * {@link ThreadMXBean}，实时只读，不引入任何外部依赖。
 *
 * <p>与 {@code /monitor/system} 同属运维旁路接口：只用 {@code @SaCheckLogin} 声明登录要求，
 * 不加 {@code @SaCheckPermission}（无权限种子环境会直接 403）。
 */
@Slf4j
@SaCheckLogin
@RestController
@RequestMapping("/monitor/thread")
public class ThreadMetricController {

    private static final ThreadMXBean THREAD_MX = ManagementFactory.getThreadMXBean();
    private static final RuntimeMXBean RUNTIME_MX = ManagementFactory.getRuntimeMXBean();

    private static final String[] STATE_ORDER = {"RUNNABLE", "BLOCKED", "WAITING", "TIMED_WAITING", "NEW", "TERMINATED"};

    /** 线程分析概览 */
    @GetMapping("/overview")
    public R<Map<String, Object>> overview() {
        ThreadInfo[] infos = THREAD_MX.dumpAllThreads(false, false);
        Map<String, Integer> counts = new HashMap<>();
        for (ThreadInfo info : infos) {
            if (info != null) {
                counts.merge(info.getThreadState().name(), 1, Integer::sum);
            }
        }
        int total = infos.length;

        List<Map<String, Object>> stateStats = new ArrayList<>();
        for (String state : STATE_ORDER) {
            int count = counts.getOrDefault(state, 0);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("state", state);
            item.put("count", count);
            item.put("percent", total > 0 ? Math.round(count * 1000.0 / total) / 10.0 : 0.0);
            stateStats.add(item);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("totalThreads", total);
        body.put("activeThreads", counts.getOrDefault("RUNNABLE", 0));
        body.put("daemonThreads", THREAD_MX.getDaemonThreadCount());
        body.put("peakThreads", THREAD_MX.getPeakThreadCount());
        body.put("stateStats", stateStats);
        body.put("startTime", RUNTIME_MX.getStartTime());
        body.put("uptimeMs", RUNTIME_MX.getUptime());
        body.put("currentTime", System.currentTimeMillis());
        return R.ok(body);
    }

    /** 线程列表（可按状态 / 关键字过滤） */
    @GetMapping("/list")
    public R<List<Map<String, Object>>> list(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String keyword) {
        ThreadInfo[] infos = THREAD_MX.dumpAllThreads(false, false);
        String kw = keyword == null ? null : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (ThreadInfo info : infos) {
            if (info == null) {
                continue;
            }
            if (state != null && !state.isBlank() && !info.getThreadState().name().equalsIgnoreCase(state.trim())) {
                continue;
            }
            if (kw != null && !kw.isEmpty() && !info.getThreadName().toLowerCase().contains(kw)) {
                continue;
            }
            result.add(toThreadMap(info, false, false));
        }
        return R.ok(result);
    }

    /** 线程详情 */
    @GetMapping("/detail/{threadId}")
    public R<Map<String, Object>> detail(@PathVariable long threadId) {
        ThreadInfo info = findThread(threadId, true, true);
        if (info == null) {
            return R.fail("线程不存在或已终止");
        }
        Map<String, Object> body = toThreadMap(info, true, true);
        body.put("lockName", safe(info.getLockName()));
        body.put("lockOwnerName", safe(info.getLockOwnerName()));
        body.put("lockOwnerId", info.getLockOwnerId());
        body.put("stackTrace", stackLines(info));
        body.put("lockedMonitors", monitorInfos(info.getLockedMonitors()));
        body.put("lockedSynchronizers", lockInfos(info.getLockedSynchronizers()));
        return R.ok(body);
    }

    /** 单个线程堆栈 */
    @GetMapping("/stack/{threadId}")
    public R<List<Map<String, Object>>> stackByThread(@PathVariable long threadId) {
        ThreadInfo info = findThread(threadId, false, false);
        if (info == null) {
            return R.ok(new ArrayList<>());
        }
        return R.ok(List.of(toStackInfo(info)));
    }

    /** 全部线程堆栈 */
    @GetMapping("/stack")
    public R<List<Map<String, Object>>> stackAll() {
        ThreadInfo[] infos = THREAD_MX.dumpAllThreads(false, false);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ThreadInfo info : infos) {
            if (info != null) {
                result.add(toStackInfo(info));
            }
        }
        return R.ok(result);
    }

    /** 死锁检测 */
    @GetMapping("/deadlock")
    public R<Map<String, Object>> deadlock() {
        long[] deadlocked = THREAD_MX.findDeadlockedThreads();
        Map<String, Object> body = new LinkedHashMap<>();
        boolean hasDeadlock = deadlocked != null && deadlocked.length > 0;
        body.put("hasDeadLock", hasDeadlock);
        body.put("deadlockCount", hasDeadlock ? deadlocked.length : 0);
        List<Map<String, Object>> threads = new ArrayList<>();
        if (hasDeadlock) {
            ThreadInfo[] infos = THREAD_MX.getThreadInfo(deadlocked, true, true);
            for (ThreadInfo info : infos) {
                if (info == null) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("threadId", String.valueOf(info.getThreadId()));
                item.put("threadName", info.getThreadName());
                item.put("threadState", info.getThreadState().name());
                item.put("waitingOnLock", safe(info.getLockName()));
                item.put("waitingOnLockLocation", waitingLocation(info));
                item.put("lockOwnerId", info.getLockOwnerId());
                item.put("lockOwnerName", safe(info.getLockOwnerName()));
                item.put("lockedMonitors", monitorInfos(info.getLockedMonitors()));
                item.put("lockedSynchronizers", lockInfos(info.getLockedSynchronizers()));
                item.put("stackTrace", stackLines(info));
                threads.add(item);
            }
        }
        body.put("deadLockThreads", threads);
        body.put("timestamp", System.currentTimeMillis());
        return R.ok(body);
    }

    /** 热点线程（按 CPU 累计耗时倒序） */
    @GetMapping("/hot")
    public R<List<Map<String, Object>>> hot(@RequestParam(required = false, defaultValue = "10") int limit) {
        boolean cpuSupported = THREAD_MX.isThreadCpuTimeSupported();
        if (cpuSupported && !THREAD_MX.isThreadCpuTimeEnabled()) {
            try {
                THREAD_MX.setThreadCpuTimeEnabled(true);
            } catch (Exception ignored) {
                cpuSupported = false;
            }
        }
        ThreadInfo[] infos = THREAD_MX.dumpAllThreads(false, false);
        long totalCpu = 0;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ThreadInfo info : infos) {
            if (info == null) {
                continue;
            }
            long cpuNanos = cpuSupported ? Math.max(THREAD_MX.getThreadCpuTime(info.getThreadId()), 0) : 0L;
            totalCpu += cpuNanos;
            Map<String, Object> row = toThreadMap(info, false, false);
            row.put("cpuTimeNanos", cpuNanos);
            row.put("cpuTimeMs", cpuNanos / 1_000_000);
            row.put("_cpuNanos", cpuNanos);
            rows.add(row);
        }
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? 10 : limit, 200));
        rows.sort((a, b) -> Long.compare((Long) b.get("_cpuNanos"), (Long) a.get("_cpuNanos")));
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < Math.min(safeLimit, rows.size()); i++) {
            Map<String, Object> row = rows.get(i);
            long cpuNanos = (Long) row.remove("_cpuNanos");
            row.put("cpuUsage", totalCpu > 0 ? Math.round(cpuNanos * 1000.0 / totalCpu) / 10.0 : 0.0);
            result.add(row);
        }
        return R.ok(result);
    }

    /** 线程 Dump（纯文本） */
    @GetMapping(value = "/dump", produces = "text/plain;charset=UTF-8")
    public String dump() {
        ThreadInfo[] infos = THREAD_MX.dumpAllThreads(true, true);
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("Thread Dump generated at ")
                .append(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                .append(", JVM: ").append(System.getProperty("java.version"))
                .append(", threads: ").append(infos.length)
                .append("\n\n");
        for (ThreadInfo info : infos) {
            if (info == null) {
                continue;
            }
            sb.append('"').append(info.getThreadName()).append("\" #").append(info.getThreadId())
                    .append(" prio=").append(info.getPriority())
                    .append(" daemon=").append(info.isDaemon())
                    .append(" state=").append(info.getThreadState());
            if (info.getLockName() != null) {
                sb.append(" on ").append(info.getLockName());
            }
            if (info.getLockOwnerName() != null) {
                sb.append(" owned by \"").append(info.getLockOwnerName()).append("\" #").append(info.getLockOwnerId());
            }
            sb.append('\n');
            if (info.isSuspended()) {
                sb.append("    (suspended)\n");
            }
            if (info.isInNative()) {
                sb.append("    (in native)\n");
            }
            StackTraceElement[] stack = info.getStackTrace();
            for (int i = 0; i < stack.length; i++) {
                sb.append("        at ").append(stack[i]).append('\n');
                if (i == 0 && info.getLockInfo() != null) {
                    String lockClazz = info.getLockInfo().getClassName();
                    if (info.getLockOwnerName() != null) {
                        sb.append("        - waiting to lock <").append(lockClazz).append("> owned by ")
                                .append(info.getLockOwnerName()).append('\n');
                    }
                }
                if (info.getLockedMonitors() != null) {
                    for (MonitorInfo monitor : info.getLockedMonitors()) {
                        if (monitor.getLockedStackDepth() == i) {
                            sb.append("        - locked ").append(monitor).append('\n');
                        }
                    }
                }
            }
            LockInfo[] syncs = info.getLockedSynchronizers();
            if (syncs != null && syncs.length > 0) {
                sb.append("        Number of locked synchronizers = ").append(syncs.length).append('\n');
                for (LockInfo sync : syncs) {
                    sb.append("        - ").append(sync).append('\n');
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    // ==================== 内部辅助 ====================

    private ThreadInfo findThread(long threadId, boolean lockedMonitors, boolean lockedSynchronizers) {
        ThreadInfo[] infos = THREAD_MX.dumpAllThreads(lockedMonitors, lockedSynchronizers);
        for (ThreadInfo info : infos) {
            if (info != null && info.getThreadId() == threadId) {
                return info;
            }
        }
        return null;
    }

    private Map<String, Object> toThreadMap(ThreadInfo info, boolean lockedMonitors, boolean lockedSynchronizers) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("threadId", String.valueOf(info.getThreadId()));
        row.put("name", info.getThreadName());
        row.put("state", info.getThreadState().name());
        row.put("threadName", info.getThreadName());
        row.put("threadState", info.getThreadState().name());
        row.put("daemon", info.isDaemon());
        row.put("priority", info.getPriority());
        row.put("alive", info.getThreadState() != Thread.State.TERMINATED);
        row.put("blockedCount", Math.max(info.getBlockedCount(), 0));
        row.put("blockedTime", Math.max(info.getBlockedTime(), 0));
        row.put("waitedCount", Math.max(info.getWaitedCount(), 0));
        row.put("waitedTime", Math.max(info.getWaitedTime(), 0));
        row.put("lockName", safe(info.getLockName()));
        row.put("lockOwnerId", info.getLockOwnerId());
        row.put("lockOwnerName", safe(info.getLockOwnerName()));
        StackTraceElement[] stack = info.getStackTrace();
        if (stack != null && stack.length > 0) {
            row.put("className", stack[0].getClassName());
            row.put("stackTrace", stackLines(info));
        } else {
            row.put("className", "");
            row.put("stackTrace", new ArrayList<String>());
        }
        if (info.isInNative()) {
            row.put("nativeMethod", true);
        }
        // CPU 时间（支持时）
        try {
            if (THREAD_MX.isThreadCpuTimeSupported()) {
                long cpu = THREAD_MX.getThreadCpuTime(info.getThreadId());
                row.put("cpuTimeNanos", Math.max(cpu, 0));
            }
        } catch (Exception ignored) {
        }
        if (lockedMonitors) {
            row.put("lockedMonitors", monitorInfos(info.getLockedMonitors()));
        }
        if (lockedSynchronizers) {
            row.put("lockedSynchronizers", lockInfos(info.getLockedSynchronizers()));
        }
        return row;
    }

    private Map<String, Object> toStackInfo(ThreadInfo info) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("threadId", String.valueOf(info.getThreadId()));
        body.put("threadName", info.getThreadName());
        body.put("threadState", info.getThreadState().name());
        List<Map<String, Object>> frames = new ArrayList<>();
        for (StackTraceElement el : info.getStackTrace()) {
            Map<String, Object> frame = new LinkedHashMap<>();
            frame.put("className", el.getClassName());
            frame.put("methodName", el.getMethodName());
            frame.put("fileName", el.getFileName());
            frame.put("lineNumber", el.getLineNumber());
            frame.put("nativeMethod", el.isNativeMethod());
            frames.add(frame);
        }
        body.put("stackFrames", frames);
        return body;
    }

    private List<String> stackLines(ThreadInfo info) {
        List<String> lines = new ArrayList<>();
        StackTraceElement[] stack = info.getStackTrace();
        if (stack != null) {
            for (StackTraceElement el : stack) {
                lines.add(el.toString());
            }
        }
        return lines;
    }

    private List<Map<String, Object>> monitorInfos(MonitorInfo[] monitors) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (monitors != null) {
            for (MonitorInfo monitor : monitors) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("className", monitor.getClassName());
                item.put("identityHashCode", String.valueOf(monitor.getIdentityHashCode()));
                list.add(item);
            }
        }
        return list;
    }

    private List<Map<String, Object>> lockInfos(LockInfo[] locks) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (locks != null) {
            for (LockInfo lock : locks) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("className", lock.getClassName());
                item.put("identityHashCode", String.valueOf(lock.getIdentityHashCode()));
                list.add(item);
            }
        }
        return list;
    }

    private String waitingLocation(ThreadInfo info) {
        StackTraceElement[] stack = info.getStackTrace();
        if (stack == null || stack.length == 0) {
            return "";
        }
        return stack[0].toString();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}