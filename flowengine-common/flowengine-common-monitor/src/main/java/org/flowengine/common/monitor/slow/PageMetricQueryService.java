package org.flowengine.common.monitor.slow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面耗时查询服务（20261118-chenweihua）。
 *
 * <p>同样走 JdbcTemplate 直查：监控表读取不能经过 MyBatis 插件链，
 * 否则"打开看板的请求"会被自己再采集一次。
 */
@Slf4j
public class PageMetricQueryService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final int EXPORT_LIMIT = 5000;

    private static final String COLUMNS = """
            id, page_path, page_title, user_id, username, client_ip, total_ms, request_count,
            queue_ms, ttfb_ms, download_ms, slowest_uri, slowest_ms, slowest_breakdown,
            request_detail, device, viewport, create_time
            """;

    private final JdbcTemplate jdbcTemplate;

    public PageMetricQueryService(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /** 汇总：页面次数、最慢页面、平均页面耗时、被排队拖慢的页面数（排队 ≥ 总时长 40%） */
    public Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", 0L);
        result.put("maxMs", 0L);
        result.put("avgMs", 0L);
        result.put("queueHeavyCount", 0L);
        try {
            Map<String, Object> row = jdbcTemplate.queryForMap("""
                    SELECT COUNT(*) AS total,
                           COALESCE(MAX(total_ms), 0) AS max_ms,
                           COALESCE(ROUND(AVG(total_ms)), 0) AS avg_ms,
                           COALESCE(SUM(CASE WHEN total_ms > 0 AND queue_ms * 1.0 / total_ms >= 0.4
                                             THEN 1 ELSE 0 END), 0) AS queue_heavy
                    FROM sys_slow_page
                    """);
            result.put("total", toLong(row.get("total")));
            result.put("maxMs", toLong(row.get("max_ms")));
            result.put("avgMs", toLong(row.get("avg_ms")));
            result.put("queueHeavyCount", toLong(row.get("queue_heavy")));
        } catch (Exception e) {
            log.warn("[慢页面] 汇总统计失败: {}", e.getMessage());
        }
        return result;
    }

    /** 分页查询（按页面总耗时倒序） */
    public PageMetricQuery.Page page(PageMetricQuery query) {
        PageMetricQuery effective = query == null ? new PageMetricQuery() : query;
        int pageNum = effective.getPageNum() <= 0 ? 1 : effective.getPageNum();
        int pageSize = effective.getPageSize() <= 0 ? 10 : Math.min(effective.getPageSize(), MAX_PAGE_SIZE);

        List<Object> args = new ArrayList<>();
        String where = buildWhere(effective, args);

        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_slow_page" + where, Long.class, args.toArray());
        List<PageMetricRecord> rows = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM sys_slow_page" + where
                        + " ORDER BY total_ms DESC, create_time DESC LIMIT ? OFFSET ?",
                (rs, rowNum) -> mapRow(rs),
                appendArgs(args, pageSize, (long) (pageNum - 1) * pageSize).toArray());

        PageMetricQuery.Page page = new PageMetricQuery.Page();
        page.setRows(rows);
        page.setTotal(total == null ? 0 : total);
        page.setPageNum(pageNum);
        page.setPageSize(pageSize);
        return page;
    }

    /** 导出用：不分页，最多 {@value #EXPORT_LIMIT} 行 */
    public List<PageMetricRecord> exportList(PageMetricQuery query) {
        PageMetricQuery effective = query == null ? new PageMetricQuery() : query;
        List<Object> args = new ArrayList<>();
        String where = buildWhere(effective, args);
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM sys_slow_page" + where
                        + " ORDER BY total_ms DESC, create_time DESC LIMIT ?",
                (rs, rowNum) -> mapRow(rs),
                appendArgs(args, EXPORT_LIMIT).toArray());
    }

    private String buildWhere(PageMetricQuery query, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            where.append(" AND (page_path ILIKE ? OR page_title ILIKE ?)");
            String like = "%" + query.getKeyword().trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (query.getUsername() != null && !query.getUsername().isBlank()) {
            where.append(" AND username ILIKE ?");
            args.add("%" + query.getUsername().trim() + "%");
        }
        if (query.getMinMs() != null && query.getMinMs() > 0) {
            where.append(" AND total_ms >= ?");
            args.add(query.getMinMs());
        }
        LocalDateTime begin = query.getBeginTime();
        if (begin != null) {
            where.append(" AND create_time >= ?");
            args.add(Timestamp.valueOf(begin));
        }
        LocalDateTime end = query.getEndTime();
        if (end != null) {
            where.append(" AND create_time <= ?");
            args.add(Timestamp.valueOf(end));
        }
        return where.toString();
    }

    private List<Object> appendArgs(List<Object> args, Object... tail) {
        List<Object> result = new ArrayList<>(args);
        for (Object item : tail) {
            result.add(item);
        }
        return result;
    }

    private PageMetricRecord mapRow(ResultSet rs) throws SQLException {
        return new PageMetricRecord()
                .setId(rs.getLong("id"))
                .setPagePath(rs.getString("page_path"))
                .setPageTitle(rs.getString("page_title"))
                .setUserId(rs.getObject("user_id") == null ? null : rs.getLong("user_id"))
                .setUsername(rs.getString("username"))
                .setClientIp(rs.getString("client_ip"))
                .setTotalMs(rs.getLong("total_ms"))
                .setRequestCount(rs.getInt("request_count"))
                .setQueueMs(rs.getLong("queue_ms"))
                .setTtfbMs(rs.getLong("ttfb_ms"))
                .setDownloadMs(rs.getLong("download_ms"))
                .setSlowestUri(rs.getString("slowest_uri"))
                .setSlowestMs(rs.getLong("slowest_ms"))
                .setSlowestBreakdown(rs.getString("slowest_breakdown"))
                .setRequestDetail(rs.getString("request_detail"))
                .setDevice(rs.getString("device"))
                .setViewport(rs.getString("viewport"))
                .setCreateTime(rs.getTimestamp("create_time") == null
                        ? null : rs.getTimestamp("create_time").toLocalDateTime());
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
