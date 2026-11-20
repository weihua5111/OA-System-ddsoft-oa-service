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
 * 页面耗时异步落库器（20261118-chenweihua）。
 *
 * <p>与 {@link SlowLogWriter} 同构，独立一条队列与线程，理由有两点：
 * <ol>
 *   <li>页面上报来自浏览器，量级与请求级日志不同（一次页面一条），混队会互相挤占；</li>
 *   <li>页面表清理与请求表清理的保留期将来可能分开调，独立线程互不影响。</li>
 * </ol>
 * 依旧是"队列满了就丢、写库失败只留日志"——监控旁路不能反过来影响业务。
 */
@Slf4j
public class PageMetricWriter {

    private static final String INSERT_SQL = """
            INSERT INTO sys_slow_page
            (page_path, page_title, user_id, username, client_ip, total_ms, request_count,
             queue_ms, ttfb_ms, download_ms, slowest_uri, slowest_ms, slowest_breakdown,
             request_detail, device, viewport, create_time)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;
    private final SlowLogProperties properties;
    private final ThreadPoolExecutor executor;
    private final AtomicLong dropped = new AtomicLong();
    private volatile long lastCleanupAt = System.currentTimeMillis();

    public PageMetricWriter(DataSource dataSource, SlowLogProperties properties) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.properties = properties;
        this.executor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(Math.max(200, properties.getQueueCapacity())),
                runnable -> {
                    Thread thread = new Thread(runnable, "slow-page-writer");
                    thread.setDaemon(true);
                    return thread;
                },
                (runnable, pool) -> {
                    long total = dropped.incrementAndGet();
                    if (total <= 10 || total % 100 == 0) {
                        log.warn("[慢页面] 队列已满，丢弃记录（累计 {} 条）", total);
                    }
                });
    }

    /** 异步入队；任何异常都不向调用方抛出 */
    public void enqueue(PageMetricRecord record) {
        if (record == null || !properties.isEnabled() || !properties.isPageEnabled()) {
            return;
        }
        try {
            executor.execute(() -> persist(record));
        } catch (Exception e) {
            log.debug("[慢页面] 入队失败: {}", e.getMessage());
        }
    }

    private void persist(PageMetricRecord record) {
        try {
            jdbcTemplate.update(INSERT_SQL,
                    truncate(record.getPagePath(), 300),
                    truncate(record.getPageTitle(), 200),
                    record.getUserId(),
                    truncate(record.getUsername(), 128),
                    truncate(record.getClientIp(), 64),
                    record.getTotalMs(),
                    record.getRequestCount(),
                    record.getQueueMs(),
                    record.getTtfbMs(),
                    record.getDownloadMs(),
                    truncate(record.getSlowestUri(), 500),
                    record.getSlowestMs(),
                    truncate(record.getSlowestBreakdown(), 300),
                    record.getRequestDetail(),
                    truncate(record.getDevice(), 32),
                    truncate(record.getViewport(), 32),
                    Timestamp.valueOf(record.getCreateTime() == null ? LocalDateTime.now() : record.getCreateTime()));
            cleanupIfDue();
        } catch (Exception e) {
            log.warn("[慢页面] 落库失败（不影响业务）: {}", e.getMessage());
        }
    }

    /** 保留期清理：每小时最多一次 */
    private void cleanupIfDue() {
        long now = System.currentTimeMillis();
        if (now - lastCleanupAt < TimeUnit.HOURS.toMillis(1)) {
            return;
        }
        lastCleanupAt = now;
        int days = Math.max(1, properties.getRetentionDays());
        try {
            int deleted = jdbcTemplate.update(
                    "DELETE FROM sys_slow_page WHERE create_time < ?",
                    Timestamp.valueOf(LocalDateTime.now().minusDays(days)));
            if (deleted > 0) {
                log.info("[慢页面] 清理 {} 天前的记录 {} 条", days, deleted);
            }
        } catch (Exception e) {
            log.warn("[慢页面] 保留期清理失败: {}", e.getMessage());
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
