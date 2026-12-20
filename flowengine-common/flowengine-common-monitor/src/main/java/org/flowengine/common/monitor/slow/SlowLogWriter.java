package org.flowengine.common.monitor.slow;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.monitor.AlertNotification;
import org.flowengine.common.monitor.AlertNotifier;
import org.flowengine.common.monitor.SlowQueryAspect;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import jakarta.annotation.PreDestroy;
import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 慢日志异步落库器。
 *
 * <p>：<b>写日志绝不能拖慢业务、更不能死在业务线程里</b>——
 * 一条慢 SQL 的成因很可能就是数据库已经打满，此时同步 INSERT 只会把故障放大成雪崩。
 * 因此这里用有界队列 + 单线程消费者：
 * <ul>
 *   <li>队列满即丢弃并计数告警（丢日志比堵线程安全得多）；</li>
 *   <li>消费线程 daemon，应用退出不阻塞；</li>
 *   <li>写库异常只打日志，不重试、不抛回业务。</li>
 * </ul>
 *
 * <p>顺带承担保留期清理（每小时最多一次），避免监控表无限增长把业务库撑爆。
 */
@Slf4j
public class SlowLogWriter {

    private static final String INSERT_SQL = """
            INSERT INTO sys_slow_log
            (log_type, trace_id, uri, http_method, status_code, user_id, username, client_ip, handler,
             total_ms, sql_ms, other_ms, sql_count, slowest_sql_ms, slowest_mapper, slowest_sql,
             root_cause, sql_detail, create_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    /** 20261219-chenweihua：告警去重表条目上限，超过后先清过期项，避免故障期无限增长 */
    private static final int ALERT_DEDUPE_MAX_ENTRIES = 5000;

    private final JdbcTemplate jdbcTemplate;
    private final SlowLogProperties properties;
    private final ThreadPoolExecutor executor;
    private final AtomicLong dropped = new AtomicLong();
    private volatile long lastCleanupAt = System.currentTimeMillis();

    /**
     * 20261219-chenweihua：告警通知器提供者。
     *
     * <p>SlowLogConfiguration 的 @Bean 方法用 2 参构造创建本对象且不允许改动，
     * 因此生产装配走 {@link #setAlertNotifierProvider} 的 setter 注入（Spring 对 @Bean
     * 返回的实例同样执行 @Autowired 方法注入）；测试可直接调用 setter 或传 null。
     * 没有 AlertNotifier Bean 时 {@code getIfAvailable()} 返回 null，不影响启动与落库。
     */
    private ObjectProvider<AlertNotifier> alertNotifierProvider;

    /** 20261219-chenweihua：告警去重表，key = uri，value = 上次实际发送告警的时间戳（毫秒） */
    private final ConcurrentHashMap<String, Long> alertSeen = new ConcurrentHashMap<>();

    public SlowLogWriter(DataSource dataSource, SlowLogProperties properties) {
        this(new JdbcTemplate(dataSource), properties);
    }

    /** 20261219-chenweihua：测试用构造，注入 JdbcTemplate 便于脱离真实数据源验证落库与告警联动 */
    SlowLogWriter(JdbcTemplate jdbcTemplate, SlowLogProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
        this.executor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(Math.max(200, properties.getQueueCapacity())),
                runnable -> {
                    Thread thread = new Thread(runnable, "slow-log-writer");
                    thread.setDaemon(true);
                    return thread;
                },
                (runnable, pool) -> {
                    long total = dropped.incrementAndGet();
                    if (total <= 10 || total % 100 == 0) {
                        log.warn("[慢日志] 队列已满，丢弃记录（累计 {} 条）", total);
                    }
                });
    }

    /** 20261219-chenweihua：注入告警通知器提供者（无 AlertNotifier Bean 时 getIfAvailable() 为 null，不报错） */
    @Autowired(required = false)
    public void setAlertNotifierProvider(ObjectProvider<AlertNotifier> alertNotifierProvider) {
        this.alertNotifierProvider = alertNotifierProvider;
    }

    /** 20261219-chenweihua：累计丢弃条数（有界队列满时自增），暴露给 /self-check 观测 */
    public long getDroppedCount() {
        return dropped.get();
    }

    /** 异步入队；任何异常都不向调用方抛出 */
    public void enqueue(SlowLogRecord record) {
        if (record == null || !properties.isEnabled()) {
            return;
        }
        try {
            executor.execute(() -> persist(record));
        } catch (Exception e) {
            log.debug("[慢日志] 入队失败: {}", e.getMessage());
        }
    }

    private void persist(SlowLogRecord record) {
        try {
            jdbcTemplate.update(INSERT_SQL,
                    record.getLogType(),
                    record.getTraceId(),
                    truncate(record.getUri(), 500),
                    record.getHttpMethod(),
                    record.getStatusCode(),
                    record.getUserId(),
                    truncate(record.getUsername(), 128),
                    truncate(record.getClientIp(), 64),
                    truncate(record.getHandler(), 300),
                    record.getTotalMs(),
                    record.getSqlMs(),
                    record.getOtherMs(),
                    record.getSqlCount(),
                    record.getSlowestSqlMs(),
                    truncate(record.getSlowestMapper(), 300),
                    record.getSlowestSql(),
                    record.getRootCause(),
                    record.getSqlDetail(),
                    Timestamp.valueOf(record.getCreateTime() == null ? LocalDateTime.now() : record.getCreateTime()));
            // 20261219-chenweihua：落库成功后触发告警。
            // 选在 persist 而不是 enqueue：enqueue 运行在业务请求线程上，通知器可能做网络 IO，
            // 会拖慢业务；persist 在独立写库线程上，且只对真正落库成功的记录告警。
            alertIfNeeded(record);
            cleanupIfDue();
        } catch (Exception e) {
            log.warn("[慢日志] 落库失败（不影响业务）: {}", e.getMessage());
        }
    }

    /**
     * 20261219-chenweihua：按阈值触发慢接口告警（仅 log_type=REQUEST 且 total_ms ≥ alertThresholdMs）。
     *
     * <p>级别：≥ 3 倍阈值为 EXTREME，≥ 阈值为 CRITICAL。
     * 同一 uri 在 alertDedupeWindowMs 窗口内只实际发送一次。
     * 任何失败只打日志，绝不影响落库与业务。
     */
    void alertIfNeeded(SlowLogRecord record) {
        try {
            if (record == null || !properties.isAlertEnabled()) {
                return;
            }
            if (!SlowLogRecord.TYPE_REQUEST.equals(record.getLogType())) {
                return;
            }
            long threshold = properties.getAlertThresholdMs();
            if (record.getTotalMs() < threshold) {
                return;
            }
            AlertNotifier notifier = alertNotifierProvider == null
                    ? null : alertNotifierProvider.getIfAvailable();
            if (notifier == null) {
                log.debug("[慢日志] 无 AlertNotifier 实现，跳过慢接口告警 uri={}", record.getUri());
                return;
            }
            if (isDuplicateAlert(record.getUri())) {
                log.debug("[慢日志] 同接口告警已限频（{}ms 窗口内只发一次）uri={}",
                        properties.getAlertDedupeWindowMs(), record.getUri());
                return;
            }
            SlowQueryAspect.AlertLevel level = resolveAlertLevel(record.getTotalMs(), threshold);
            String handler = record.getHandler();
            String className = null;
            String methodName = null;
            if (handler != null && !handler.isBlank()) {
                int dot = handler.lastIndexOf('.');
                if (dot > 0 && dot < handler.length() - 1) {
                    className = handler.substring(0, dot);
                    methodName = handler.substring(dot + 1);
                } else {
                    className = handler;
                }
            }
            notifier.sendAlert(AlertNotification.builder()
                    .className(className)
                    .methodName(methodName)
                    .executionTimeMs(record.getTotalMs())
                    .thresholdMs(threshold)
                    .level(level)
                    .description(record.getRootCause())
                    .occurTime(record.getCreateTime() == null ? LocalDateTime.now() : record.getCreateTime())
                    .build());
            log.info("[慢日志] 已触发慢接口告警 level={} uri={} 耗时={}ms 阈值={}ms 通知器={}",
                    level, record.getUri(), record.getTotalMs(), threshold, notifier.getName());
        } catch (Exception e) {
            log.warn("[慢日志] 触发告警失败（不影响落库）: {}", e.getMessage());
        }
    }

    /** 20261219-chenweihua：≥ 3 倍阈值升 EXTREME，其余达到阈值的为 CRITICAL */
    static SlowQueryAspect.AlertLevel resolveAlertLevel(long totalMs, long thresholdMs) {
        return totalMs >= thresholdMs * 3 ? SlowQueryAspect.AlertLevel.EXTREME
                : SlowQueryAspect.AlertLevel.CRITICAL;
    }

    /**
     * 20261219-chenweihua：同 uri 告警去重判定。
     *
     * <p>只在真正发送时刷新时间戳（固定窗口），保证「窗口内最多一次、窗口过后仍能再次提醒」；
     * 条目超过上限时顺手清理过期项，避免故障期无限增长。
     */
    private boolean isDuplicateAlert(String uri) {
        long now = System.currentTimeMillis();
        long window = Math.max(0L, properties.getAlertDedupeWindowMs());
        String key = uri == null ? "" : uri;
        if (alertSeen.size() > ALERT_DEDUPE_MAX_ENTRIES) {
            alertSeen.entrySet().removeIf(entry -> now - entry.getValue() > window);
        }
        Long last = alertSeen.get(key);
        if (last != null && now - last < window) {
            return true;
        }
        alertSeen.put(key, now);
        return false;
    }

    /**
     * 保留期清理：每小时最多执行一次。
     *
     * <p>放在消费线程里做而不是 @Scheduled，是为了不额外占用调度线程池，
     * 也避免应用未启用 @EnableScheduling 时清理逻辑直接失效。
     */
    private void cleanupIfDue() {
        long now = System.currentTimeMillis();
        if (now - lastCleanupAt < TimeUnit.HOURS.toMillis(1)) {
            return;
        }
        lastCleanupAt = now;
        int days = Math.max(1, properties.getRetentionDays());
        try {
            int deleted = jdbcTemplate.update(
                    "DELETE FROM sys_slow_log WHERE create_time < ?",
                    Timestamp.valueOf(LocalDateTime.now().minusDays(days)));
            if (deleted > 0) {
                log.info("[慢日志] 清理 {} 天前的记录 {} 条", days, deleted);
            }
        } catch (Exception e) {
            log.warn("[慢日志] 保留期清理失败: {}", e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
        try {
            executor.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
