package org.flowengine.common.monitor.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.sun.management.OperatingSystemMXBean;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 本项目（FlowEngine）的运行态监控接口（{@code /monitor/system}）。
 *
 * <p>：替代旧的 {@code temp/migrate/performance} 页里那套
 * "flowsvc(HikariCP) + srjeeping(Druid)" 监控 —— 那两个都是历史工程，
 * 数据还是前端 Math.random 造的，接口本身又 401，纯干扰。
 *
 * <p>本接口的价值是把"前端说慢、后端却看不出"这类问题的一手证据补齐：
 * <ul>
 *   <li>{@code pool}：HikariCP 实时连接池（active/idle/total/max/pending），
 *       pending 一直大于 0 就是连接不够用，是"慢"最常见的物理原因；</li>
 *   <li>{@code db}：当前库的 PostgreSQL 会话分布（总/活跃/空闲），
 *       用来判断是应用侧占满还是库侧被别的客户端占满；</li>
 *   <li>{@code jvm}/{@code threads}/{@code gc}：堆、线程、GC，用来判断是计算型还是阻塞型；</li>
 *   <li>{@code os}：CPU 负载与机器内存。</li>
 * </ul>
 *
 * <p>与 {@code /monitor/slow} 同属运维旁路数据：只用 {@code @SaCheckLogin} 显式声明登录要求，
 * 不加 {@code @SaCheckPermission}（无权限种子环境会直接 403）；返回体不含业务敏感字段。
 * 单次采集只读 JMX 与一次 {@code pg_stat_activity} 查询，开销可忽略，可被前端 5s 轮询。
 */
@Slf4j
@SaCheckLogin
@RestController
@RequiredArgsConstructor
@RequestMapping("/monitor/system")
public class SystemMetricController {

    /** 20261219-chenweihua：整页快照缓存 TTL，多标签/多用户 5s 轮询折叠为每 2s 最多采集一次 */
    private static final long SNAPSHOT_TTL_MS = 2000;
    /** 20261219-chenweihua：死锁检测要触发 VM 全线程扫描，单独限频 10s，避免高频轮询拖慢业务线程 */
    private static final long DEADLOCK_CHECK_MS = 10_000;

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;
    private volatile Map<String, Object> snapshot;
    private volatile long snapshotAt;
    private volatile long deadlockAt;
    private volatile int deadlockedThreads;

    /** 一次取全：前端一个请求画满整页，避免 N 个接口各自超时。 */
    @GetMapping("/summary")
    public R<Map<String, Object>> summary() {
        long now = System.currentTimeMillis();
        Map<String, Object> cached = snapshot;
        if (cached != null && now - snapshotAt < SNAPSHOT_TTL_MS) {
            return R.ok(cached);
        }
        synchronized (this) {
            now = System.currentTimeMillis();
            cached = snapshot;
            if (cached != null && now - snapshotAt < SNAPSHOT_TTL_MS) {
                return R.ok(cached);
            }
            Map<String, Object> body = new LinkedHashMap<>(12);
            body.put("app", "FlowEngine");
            body.put("timestamp", now);
            body.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
            body.put("javaVersion", System.getProperty("java.version"));
            // 分区兜底：单个 JMX/池/库指标异常只降级该分区，不拖垮整页接口
            body.put("pool", safe(this::pool));
            body.put("db", safe(this::database));
            body.put("jvm", safe(this::jvm));
            body.put("threads", safe(this::threads));
            body.put("gc", safe(this::gc));
            body.put("os", safe(this::os));
            snapshot = body;
            // 必须按采集完成时刻计 TTL：JVM 首次初始化 JMX 可能耗时 >2s，按开始时刻记会导致缓存入库即过期
            snapshotAt = System.currentTimeMillis();
            return R.ok(body);
        }
    }

    private Map<String, Object> safe(Supplier<Map<String, Object>> supplier) {
        try {
            return supplier.get();
        } catch (Exception e) {
            log.warn("[monitor] 采集运行态分区失败：{}", e.toString());
            return new LinkedHashMap<>();
        }
    }

    /** HikariCP 连接池实时指标；数据源非 Hikari 时返回 {@code type=unknown} 而不是抛错。 */
    private Map<String, Object> pool() {
        Map<String, Object> m = new LinkedHashMap<>(10);
        HikariDataSource hikari = hikari();
        if (hikari == null) {
            m.put("type", "unknown");
            return m;
        }
        m.put("type", "hikari");
        m.put("poolName", hikari.getPoolName());
        HikariPoolMXBean pool = hikari.getHikariPoolMXBean();
        // 池未启动/已关闭时 MXBean 为 null，直接返回 unknown 让前端走「未接入」告警
        if (pool == null) {
            m.put("type", "unknown");
            return m;
        }
        int active = pool.getActiveConnections();
        int idle = pool.getIdleConnections();
        int total = pool.getTotalConnections();
        int waiting = pool.getThreadsAwaitingConnection();
        int max = hikari.getMaximumPoolSize();
        m.put("active", active);
        m.put("idle", idle);
        m.put("total", total);
        m.put("max", max);
        m.put("min", hikari.getMinimumIdle());
        m.put("pending", waiting);
        m.put("usagePercent", max > 0 ? Math.round(active * 1000.0 / max) / 10.0 : 0);
        return m;
    }

    /** 当前库的会话分布。查询失败（权限/连接异常）只降级为 {@code available=false}。 */
    private Map<String, Object> database() {
        Map<String, Object> m = new LinkedHashMap<>(6);
        JdbcTemplate jdbc = jdbcTemplateProvider.getIfAvailable();
        if (jdbc == null) {
            m.put("available", false);
            m.put("reason", "JdbcTemplate 未装配");
            return m;
        }
        try {
            Map<String, Object> row = jdbc.queryForMap(
                    "SELECT count(*) AS total,"
                            + " count(*) FILTER (WHERE state = 'active') AS active,"
                            + " count(*) FILTER (WHERE state = 'idle') AS idle,"
                            + " count(*) FILTER (WHERE wait_event_type = 'Lock') AS waiting"
                            + " FROM pg_stat_activity WHERE datname = current_database()");
            m.put("available", true);
            m.put("total", toLong(row.get("total")));
            m.put("active", toLong(row.get("active")));
            m.put("idle", toLong(row.get("idle")));
            m.put("waiting", toLong(row.get("waiting")));
        } catch (Exception e) {
            m.put("available", false);
            m.put("reason", e.getClass().getSimpleName());
        }
        return m;
    }

    private Map<String, Object> jvm() {
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memory.getHeapMemoryUsage();
        MemoryUsage nonHeap = memory.getNonHeapMemoryUsage();
        Map<String, Object> m = new LinkedHashMap<>(8);
        m.put("heapUsedMb", mb(heap.getUsed()));
        m.put("heapCommittedMb", mb(heap.getCommitted()));
        m.put("heapMaxMb", mb(heap.getMax()));
        m.put("nonHeapUsedMb", mb(nonHeap.getUsed()));
        m.put("heapUsagePercent", heap.getMax() > 0
                ? Math.round(heap.getUsed() * 1000.0 / heap.getMax()) / 10.0 : 0);
        m.put("pendingFinalization", memory.getObjectPendingFinalizationCount());
        return m;
    }

    private Map<String, Object> threads() {
        ThreadMXBean thread = ManagementFactory.getThreadMXBean();
        Map<String, Object> m = new LinkedHashMap<>(6);
        m.put("live", thread.getThreadCount());
        m.put("peak", thread.getPeakThreadCount());
        m.put("daemon", thread.getDaemonThreadCount());
        m.put("deadlocked", deadlockCount(thread));
        return m;
    }

    /** 20261219-chenweihua：死锁检测限频到 10s，JVM 不支持时返回 -1 让前端显示 '-'。 */
    private int deadlockCount(ThreadMXBean thread) {
        long now = System.currentTimeMillis();
        if (deadlockAt > 0 && now - deadlockAt < DEADLOCK_CHECK_MS) {
            return deadlockedThreads;
        }
        synchronized (this) {
            if (deadlockAt > 0 && now - deadlockAt < DEADLOCK_CHECK_MS) {
                return deadlockedThreads;
            }
            try {
                long[] ids = thread.findDeadlockedThreads();
                deadlockedThreads = ids == null ? 0 : ids.length;
            } catch (RuntimeException e) {
                log.debug("[monitor] 死锁检测不可用：{}", e.toString());
                deadlockedThreads = -1;
            }
            deadlockAt = now;
            return deadlockedThreads;
        }
    }

    private Map<String, Object> gc() {
        long count = 0;
        long timeMs = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            count += Math.max(bean.getCollectionCount(), 0);
            timeMs += Math.max(bean.getCollectionTime(), 0);
        }
        Map<String, Object> m = new LinkedHashMap<>(4);
        m.put("count", count);
        m.put("timeMs", timeMs);
        m.put("names", ManagementFactory.getGarbageCollectorMXBeans().stream()
                .map(GarbageCollectorMXBean::getName).toList());
        return m;
    }

    private Map<String, Object> os() {
        Map<String, Object> m = new LinkedHashMap<>(6);
        java.lang.management.OperatingSystemMXBean base = ManagementFactory.getOperatingSystemMXBean();
        m.put("processors", base.getAvailableProcessors());
        double loadAverage = base.getSystemLoadAverage();
        // Windows 上 getSystemLoadAverage 恒为 -1（不支持），返回 null 让前端显示 '-' 而不是 -1
        m.put("loadAverage", loadAverage < 0 ? null : Math.round(loadAverage * 100) / 100.0);
        if (base instanceof OperatingSystemMXBean ext) {
            double cpu = ext.getCpuLoad();
            m.put("cpuLoadPercent", cpu < 0 ? -1 : Math.round(cpu * 1000) / 10.0);
            m.put("memoryTotalMb", mb(ext.getTotalMemorySize()));
            m.put("memoryFreeMb", mb(ext.getFreeMemorySize()));
        }
        return m;
    }

    /** 顺着 DataSource 找 Hikari：项目的 DataSource 可能被动态数据源/代理包了一层。 */
    private HikariDataSource hikari() {
        DataSource ds = dataSourceProvider.getIfAvailable();
        if (ds == null) {
            return null;
        }
        if (ds instanceof HikariDataSource hikari) {
            return hikari;
        }
        try {
            return ds.unwrap(HikariDataSource.class);
        } catch (Exception e) {
            log.debug("[monitor] 数据源不是 Hikari：{}", ds.getClass().getName());
            return null;
        }
    }

    private static long toLong(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static long mb(long bytes) {
        return bytes <= 0 ? 0 : bytes / 1024 / 1024;
    }
}
