package org.flowengine.common.monitor.slow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;

import jakarta.annotation.PreDestroy;
import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 慢日志异步落库器。
 *
 * <p>20261117-chenweihua：<b>写日志绝不能拖慢业务、更不能死在业务线程里</b>——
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

    private final JdbcTemplate jdbcTemplate;
    private final SlowLogProperties properties;
    private final ThreadPoolExecutor executor;
    private final AtomicLong dropped = new AtomicLong();
    private volatile long lastCleanupAt = System.currentTimeMillis();

    public SlowLogWriter(DataSource dataSource, SlowLogProperties properties) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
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
            cleanupIfDue();
        } catch (Exception e) {
            log.warn("[慢日志] 落库失败（不影响业务）: {}", e.getMessage());
        }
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
