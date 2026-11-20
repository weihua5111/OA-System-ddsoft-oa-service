package org.flowengine.common.monitor.system;

import com.sun.management.OperatingSystemMXBean;
import com.zaxxer.hikari.HikariDataSource;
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

/**
 * 本项目（FlowEngine）的运行态监控接口（{@code /monitor/system}）。
 *
 * <p>20261119-chenweihua：替代旧的 {@code temp/migrate/performance} 页里那套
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
 * <p>与 {@code /monitor/slow} 同属运维旁路数据：不加 {@code @SaCheckPermission}
 * （无权限种子环境会直接 403），登录态由全局鉴权保证；返回体不含业务敏感字段。
 * 单次采集只读 JMX 与一次 {@code pg_stat_activity} 查询，开销可忽略，可被前端 5s 轮询。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/monitor/system")
public class SystemMetricController {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;

    /** 一次取全：前端一个请求画满整页，避免 N 个接口各自超时。 */
    @GetMapping("/summary")
    public R<Map<String, Object>> summary() {
        long now = System.currentTimeMillis();
        Map<String, Object> body = new LinkedHashMap<>(12);
        body.put("app", "FlowEngine");
        body.put("timestamp", now);
        body.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        body.put("javaVersion", System.getProperty("java.version"));
        body.put("pool", pool());
        body.put("db", database());
        body.put("jvm", jvm());
        body.put("threads", threads());
        body.put("gc", gc());
        body.put("os", os());
        return R.ok(body);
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
        int active = hikari.getHikariPoolMXBean().getActiveConnections();
        int idle = hikari.getHikariPoolMXBean().getIdleConnections();
        int total = hikari.getHikariPoolMXBean().getTotalConnections();
        int waiting = hikari.getHikariPoolMXBean().getThreadsAwaitingConnection();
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
        long[] deadlocked = thread.findDeadlockedThreads();
        m.put("deadlocked", deadlocked == null ? 0 : deadlocked.length);
        return m;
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
        m.put("loadAverage", Math.round(base.getSystemLoadAverage() * 100) / 100.0);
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
