package org.flowengine.common.monitor.slow.jvm;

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
 * JVM GC 停顿异步落库器。
 *
 * <p>20261219-chenweihua：形态与慢日志落库器一致，但队列、线程、清理状态完全独立：
 * <ul>
 *   <li>有界队列 + 单 daemon 消费线程，写库失败不影响 GC 通知线程；</li>
 *   <li>队列满即丢弃并计数，绝不阻塞或外抛异常；</li>
 *   <li>写库异常只打日志，不重试；</li>
 *   <li>顺带承担保留期清理（每小时最多一次），避免监控表无限增长。</li>
 * </ul>
 */
@Slf4j
public class JvmPauseWriter {

    private static final String INSERT_SQL = """
            INSERT INTO sys_jvm_pause
            (gc_name, gc_cause, pause_ms, heap_before_mb, heap_after_mb, create_time)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;
    private final JvmPauseProperties properties;
    private final ThreadPoolExecutor executor;
    private final AtomicLong dropped = new AtomicLong();
    private volatile long lastCleanupAt = System.currentTimeMillis();

    public JvmPauseWriter(DataSource dataSource, JvmPauseProperties properties) {
        this(new JdbcTemplate(dataSource), properties);
    }

    /** 供单测注入 mock JdbcTemplate，避免依赖真实数据源 */
    JvmPauseWriter(JdbcTemplate jdbcTemplate, JvmPauseProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
        int capacity = Math.max(1, properties.getQueueCapacity());
        this.executor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(capacity),
                runnable -> {
                    Thread thread = new Thread(runnable, "jvm-pause-writer");
                    thread.setDaemon(true);
                    return thread;
                },
                (runnable, pool) -> {
                    long total = dropped.incrementAndGet();
                    if (total <= 10 || total % 100 == 0) {
                        log.warn("[JVM停顿] 队列已满，丢弃记录（累计 {} 条）", total);
                    }
                });
    }

    /** 异步入队；任何异常都不向调用方抛出 */
    public void enqueue(JvmPauseRecord record) {
        if (record == null || !properties.isEnabled()) {
            return;
        }
        try {
            executor.execute(() -> persist(record));
        } catch (Exception e) {
            log.debug("[JVM停顿] 入队失败: {}", e.getMessage());
        }
    }

    private void persist(JvmPauseRecord record) {
        try {
            jdbcTemplate.update(INSERT_SQL,
                    truncate(record.getGcName(), 128),
                    truncate(record.getGcCause(), 128),
                    record.getPauseMs(),
                    record.getHeapBeforeMb(),
                    record.getHeapAfterMb(),
                    Timestamp.valueOf(record.getCreateTime() == null ? LocalDateTime.now() : record.getCreateTime()));
            cleanupIfDue();
        } catch (Exception e) {
            log.warn("[JVM停顿] 落库失败（不影响业务）: {}", e.getMessage());
        }
    }

    /** 保留期清理：每小时最多执行一次，放在消费线程里，不额外占用调度线程 */
    private void cleanupIfDue() {
        long now = System.currentTimeMillis();
        if (now - lastCleanupAt < TimeUnit.HOURS.toMillis(1)) {
            return;
        }
        lastCleanupAt = now;
        int days = Math.max(1, properties.getRetentionDays());
        try {
            int deleted = jdbcTemplate.update(
                    "DELETE FROM sys_jvm_pause WHERE create_time < ?",
                    Timestamp.valueOf(LocalDateTime.now().minusDays(days)));
            if (deleted > 0) {
                log.info("[JVM停顿] 清理 {} 天前的记录 {} 条", days, deleted);
            }
        } catch (Exception e) {
            log.warn("[JVM停顿] 保留期清理失败: {}", e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    /** 因队列满被丢弃的累计条数（排查/测试观测用） */
    public long getDroppedCount() {
        return dropped.get();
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
