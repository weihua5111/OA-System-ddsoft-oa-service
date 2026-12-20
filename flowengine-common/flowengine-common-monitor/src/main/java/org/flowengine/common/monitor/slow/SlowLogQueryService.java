package org.flowengine.common.monitor.slow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 慢日志查询服务（JdbcTemplate 直查）。
 *
 * <p>：这里刻意不走 MyBatis —— 监控表查询若经过 ORM，
 * 会被慢 SQL 拦截器再次采集，形成"查日志的请求也写日志"的自我放大。
 * JdbcTemplate 天然绕开 MyBatis 插件链，语义也更贴近"管控台旁路读"。
 *
 * <p>排序固定为 {@code total_ms DESC, create_time DESC}：默认即"最慢的在最上面"，
 * 前端不需要额外传排序参数。
 */
@Slf4j
public class SlowLogQueryService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final int EXPORT_LIMIT = 5000;
    /** 20261219-chenweihua：按接口聚合默认条数与上限（查询必须有上限，规范 §3.1） */
    private static final int DEFAULT_TOP_LIMIT = 10;
    private static final int MAX_TOP_LIMIT = 50;

    private static final String COLUMNS = """
            id, log_type, trace_id, uri, http_method, status_code, user_id, username, client_ip, handler,
            total_ms, sql_ms, other_ms, sql_count, slowest_sql_ms, slowest_mapper, slowest_sql,
            root_cause, sql_detail, create_time
            """;

    private final JdbcTemplate jdbcTemplate;

    public SlowLogQueryService(DataSource dataSource) {
        this(new JdbcTemplate(dataSource));
    }

    /** 20261219-chenweihua：测试用构造，注入 JdbcTemplate 便于脱离真实数据库验证 SQL 拼装与映射 */
    SlowLogQueryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 汇总（全表、无时间窗）：保留原语义，等价于 summary(null) */
    public java.util.Map<String, Object> summary() {
        return summary(null);
    }

    /**
     * 20261219-chenweihua：带查询条件的汇总：总条数、最慢耗时、接口/SQL 条数、零 SQL 的慢接口数。
     *
     * <p>query 为 null 或不带条件时与无参 summary() 完全一致（全表）；
     * 传 beginTime/endTime 即按时间窗统计。
     */
    public java.util.Map<String, Object> summary(SlowLogQuery query) {
        java.util.Map<String, Object> result = emptySummary();
        List<Object> args = new ArrayList<>();
        String where = query == null ? "" : buildWhere(query, args);
        try {
            // 用 ResultSetExtractor 取单行：用 queryForMap 的变参重载需要元数据映射列名，
            // 这里按别名显式取值，输出字段与旧版一一对应。
            java.util.Map<String, Object> row = jdbcTemplate.query("""
                    SELECT COUNT(*) AS total,
                           COALESCE(MAX(total_ms), 0) AS max_ms,
                           COALESCE(SUM(CASE WHEN log_type = 'REQUEST' THEN 1 ELSE 0 END), 0) AS request_count,
                           COALESCE(SUM(CASE WHEN log_type = 'SQL' THEN 1 ELSE 0 END), 0) AS sql_only_count,
                           COALESCE(SUM(CASE WHEN log_type = 'REQUEST' AND sql_count = 0 THEN 1 ELSE 0 END), 0)
                               AS nosql_request_count,
                           COALESCE(SUM(CASE WHEN log_type = 'CLIENT_TIMEOUT' THEN 1 ELSE 0 END), 0)
                               AS client_timeout_count
                    FROM sys_slow_log""" + where, rs -> {
                java.util.Map<String, Object> data = emptySummary();
                if (rs.next()) {
                    data.put("total", rs.getLong("total"));
                    data.put("maxMs", rs.getLong("max_ms"));
                    data.put("requestCount", rs.getLong("request_count"));
                    data.put("sqlCount", rs.getLong("sql_only_count"));
                    data.put("noSqlRequestCount", rs.getLong("nosql_request_count"));
                    data.put("clientTimeoutCount", rs.getLong("client_timeout_count"));
                }
                return data;
            }, args.toArray());
            if (row != null) {
                result = row;
            }
        } catch (Exception e) {
            log.warn("[慢日志] 汇总统计失败: {}", e.getMessage());
        }
        return result;
    }

    private java.util.Map<String, Object> emptySummary() {
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("total", 0L);
        result.put("maxMs", 0L);
        result.put("requestCount", 0L);
        result.put("sqlCount", 0L);
        result.put("noSqlRequestCount", 0L);
        result.put("clientTimeoutCount", 0L);
        return result;
    }

    /**
     * 20261219-chenweihua：按接口（uri）聚合的慢接口排行，只统计 log_type='REQUEST'。
     *
     * <p>排序固定 {@code COUNT(*) DESC, MAX(total_ms) DESC}；limit 默认 10、上限 50。
     * 返回字段：uri / handler / count / maxMs / avgMs / avgSqlMs / noSqlCount / lastTime。
     * 支持与 /list 相同的过滤条件（含 beginTime/endTime 时间窗），但忽略 query.logType
     * （本方法口径固定为 REQUEST）。
     */
    public List<java.util.Map<String, Object>> topEndpoints(SlowLogQuery query, int limit) {
        SlowLogQuery effective = query == null ? new SlowLogQuery() : query;
        int effectiveLimit = normalizeTopLimit(limit);
        List<Object> args = new ArrayList<>();
        String where = buildWhere(effective, args, false)
                + " AND log_type = 'REQUEST' AND uri IS NOT NULL";
        try {
            return jdbcTemplate.query(
                    "SELECT uri, MAX(handler) AS handler, COUNT(*) AS slow_count, "
                            + "COALESCE(MAX(total_ms), 0) AS max_ms, "
                            + "AVG(total_ms) AS avg_ms, AVG(sql_ms) AS avg_sql_ms, "
                            + "COALESCE(SUM(CASE WHEN sql_count = 0 THEN 1 ELSE 0 END), 0) AS nosql_count, "
                            + "MAX(create_time) AS last_time "
                            + "FROM sys_slow_log" + where
                            + " GROUP BY uri ORDER BY slow_count DESC, max_ms DESC LIMIT ?",
                    (rs, rowNum) -> {
                        java.util.Map<String, Object> item = new java.util.LinkedHashMap<>();
                        item.put("uri", rs.getString("uri"));
                        item.put("handler", rs.getString("handler"));
                        item.put("count", rs.getLong("slow_count"));
                        item.put("maxMs", rs.getLong("max_ms"));
                        item.put("avgMs", Math.round(rs.getDouble("avg_ms")));
                        item.put("avgSqlMs", Math.round(rs.getDouble("avg_sql_ms")));
                        item.put("noSqlCount", rs.getLong("nosql_count"));
                        Timestamp lastTime = rs.getTimestamp("last_time");
                        item.put("lastTime", lastTime == null ? null : lastTime.toLocalDateTime());
                        return item;
                    },
                    appendArgs(args, effectiveLimit).toArray());
        } catch (Exception e) {
            log.warn("[慢日志] 接口聚合统计失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 20261219-chenweihua：limit 规范化：≤0 用默认 10，超过 50 夹到 50 */
    static int normalizeTopLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_TOP_LIMIT;
        }
        return Math.min(limit, MAX_TOP_LIMIT);
    }

    /** 分页查询（默认按耗时倒序） */
    public SlowLogQuery.Page page(SlowLogQuery query) {
        SlowLogQuery effective = query == null ? new SlowLogQuery() : query;
        int pageNum = effective.getPageNum() <= 0 ? 1 : effective.getPageNum();
        int pageSize = effective.getPageSize() <= 0 ? 10 : Math.min(effective.getPageSize(), MAX_PAGE_SIZE);

        List<Object> args = new ArrayList<>();
        String where = buildWhere(effective, args);

        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_slow_log" + where, Long.class, args.toArray());
        List<SlowLogRecord> rows = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM sys_slow_log" + where
                        + " ORDER BY total_ms DESC, create_time DESC LIMIT ? OFFSET ?",
                (rs, rowNum) -> mapRow(rs, false),
                appendArgs(args, pageSize, (long) (pageNum - 1) * pageSize).toArray());

        SlowLogQuery.Page page = new SlowLogQuery.Page();
        page.setRows(rows);
        page.setTotal(total == null ? 0 : total);
        page.setPageNum(pageNum);
        page.setPageSize(pageSize);
        return page;
    }

    /** 详情：附带解析好的 SQL 明细（列表不解析，避免大分页响应膨胀） */
    public SlowLogRecord detail(Long id) {
        if (id == null) {
            return null;
        }
        List<SlowLogRecord> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM sys_slow_log WHERE id = ?",
                (rs, rowNum) -> mapRow(rs, true),
                id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 导出用：不分页，最多 {@value #EXPORT_LIMIT} 行，避免一次导出把内存打爆 */
    public List<SlowLogRecord> exportList(SlowLogQuery query) {
        SlowLogQuery effective = query == null ? new SlowLogQuery() : query;
        List<Object> args = new ArrayList<>();
        String where = buildWhere(effective, args);
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM sys_slow_log" + where
                        + " ORDER BY total_ms DESC, create_time DESC LIMIT ?",
                (rs, rowNum) -> mapRow(rs, false),
                appendArgs(args, EXPORT_LIMIT).toArray());
    }

    private String buildWhere(SlowLogQuery query, List<Object> args) {
        return buildWhere(query, args, true);
    }

    /** 20261219-chenweihua：withLogType=false 时忽略 query.logType（供口径固定为 REQUEST 的 topEndpoints 使用） */
    private String buildWhere(SlowLogQuery query, List<Object> args, boolean withLogType) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (withLogType && query.getLogType() != null && !query.getLogType().isBlank()) {
            where.append(" AND log_type = ?");
            args.add(query.getLogType().trim().toUpperCase());
        }
        if (query.getMinMs() != null && query.getMinMs() > 0) {
            where.append(" AND total_ms >= ?");
            args.add(query.getMinMs());
        }
        if (query.getSqlCount() != null && query.getSqlCount() >= 0) {
            where.append(" AND sql_count = ?");
            args.add(query.getSqlCount());
        }
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            where.append(" AND (uri ILIKE ? OR handler ILIKE ?)");
            String like = "%" + query.getKeyword().trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (query.getUsername() != null && !query.getUsername().isBlank()) {
            where.append(" AND username ILIKE ?");
            args.add("%" + query.getUsername().trim() + "%");
        }
        if (query.getTraceId() != null && !query.getTraceId().isBlank()) {
            where.append(" AND trace_id = ?");
            args.add(query.getTraceId().trim());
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

    private SlowLogRecord mapRow(ResultSet rs, boolean withDetail) throws SQLException {
        SlowLogRecord record = new SlowLogRecord()
                .setId(rs.getLong("id"))
                .setLogType(rs.getString("log_type"))
                .setTraceId(rs.getString("trace_id"))
                .setUri(rs.getString("uri"))
                .setHttpMethod(rs.getString("http_method"))
                .setStatusCode(rs.getObject("status_code") == null ? null : rs.getInt("status_code"))
                .setUserId(rs.getObject("user_id") == null ? null : rs.getLong("user_id"))
                .setUsername(rs.getString("username"))
                .setClientIp(rs.getString("client_ip"))
                .setHandler(rs.getString("handler"))
                .setTotalMs(rs.getLong("total_ms"))
                .setSqlMs(rs.getLong("sql_ms"))
                .setOtherMs(rs.getLong("other_ms"))
                .setSqlCount(rs.getInt("sql_count"))
                .setSlowestSqlMs(rs.getLong("slowest_sql_ms"))
                .setSlowestMapper(rs.getString("slowest_mapper"))
                .setSlowestSql(rs.getString("slowest_sql"))
                .setRootCause(rs.getString("root_cause"))
                .setCreateTime(rs.getTimestamp("create_time") == null ? null : rs.getTimestamp("create_time").toLocalDateTime());
        if (withDetail) {
            record.setSqlDetail(rs.getString("sql_detail"));
            record.setDetails(parseDetails(record.getSqlDetail()));
        }
        return record;
    }

    /** 明细文本 → 结构化（"耗时ms\t行数\tmapper\tSQL"） */
    private List<SlowLogRecord.SlowSqlDetail> parseDetails(String text) {
        List<SlowLogRecord.SlowSqlDetail> details = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return details;
        }
        for (String line : text.split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.split("\t", 4);
            SlowLogRecord.SlowSqlDetail detail = new SlowLogRecord.SlowSqlDetail();
            try {
                detail.setDurationMs(parts.length > 0 ? Long.parseLong(parts[0].trim()) : 0L);
            } catch (NumberFormatException e) {
                detail.setDurationMs(0L);
            }
            try {
                detail.setRows(parts.length > 1 ? Long.parseLong(parts[1].trim()) : -1L);
            } catch (NumberFormatException e) {
                detail.setRows(-1L);
            }
            String mapper = parts.length > 2 ? parts[2] : "";
            detail.setFailed(mapper.startsWith("[ERROR]"));
            detail.setMapper(mapper.replace("[ERROR]", ""));
            detail.setSql(parts.length > 3 ? parts[3] : "");
            details.add(detail);
        }
        return details;
    }
}
