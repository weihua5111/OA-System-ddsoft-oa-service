package org.flowengine.common.monitor.slow.jvm;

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
 * JVM GC 停顿查询服务（JdbcTemplate 直查）。
 *
 * <p>20261219-chenweihua：与慢日志查询一致，刻意不走 MyBatis——
 * 监控表查询若经过 ORM 会被慢 SQL 拦截器再次采集；JdbcTemplate 天然绕开插件链。
 */
@Slf4j
public class JvmPauseQueryService {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;

    private static final String COLUMNS = """
            id, gc_name, gc_cause, pause_ms, heap_before_mb, heap_after_mb, create_time
            """;

    private final JdbcTemplate jdbcTemplate;

    public JvmPauseQueryService(DataSource dataSource) {
        this(new JdbcTemplate(dataSource));
    }

    JvmPauseQueryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 列表：默认 50 条、上限 200 条，可按时间区间过滤，按发生时刻倒序 */
    public List<JvmPauseRecord> list(Integer limit, LocalDateTime beginTime, LocalDateTime endTime) {
        int effectiveLimit = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        List<Object> args = new ArrayList<>();
        String where = buildWhere(beginTime, endTime, args);
        args.add(effectiveLimit);
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM sys_jvm_pause" + where
                        + " ORDER BY create_time DESC, id DESC LIMIT ?",
                (rs, rowNum) -> mapRow(rs),
                args.toArray());
    }

    /**
     * 汇总：总条数、最大停顿、平均停顿。
     *
     * <p>20261219-chenweihua：加可选时间窗，与 list 同口径（前端页面用同一个时间范围拉两处）。
     * 两个参数都为 null 时等价于全表汇总。
     */
    public Map<String, Object> summary(LocalDateTime beginTime, LocalDateTime endTime) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", 0L);
        result.put("maxMs", 0L);
        result.put("avgMs", 0L);
        try {
            List<Object> args = new ArrayList<>();
            String where = buildWhere(beginTime, endTime, args);
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT COUNT(*) AS total,"
                            + " COALESCE(MAX(pause_ms), 0) AS max_ms,"
                            + " COALESCE(ROUND(AVG(pause_ms)), 0) AS avg_ms"
                            + " FROM sys_jvm_pause" + where,
                    args.toArray());
            result.put("total", toLong(row.get("total")));
            result.put("maxMs", toLong(row.get("max_ms")));
            result.put("avgMs", toLong(row.get("avg_ms")));
        } catch (Exception e) {
            log.warn("[JVM停顿] 汇总统计失败: {}", e.getMessage());
        }
        return result;
    }

    private String buildWhere(LocalDateTime beginTime, LocalDateTime endTime, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (beginTime != null) {
            where.append(" AND create_time >= ?");
            args.add(Timestamp.valueOf(beginTime));
        }
        if (endTime != null) {
            where.append(" AND create_time <= ?");
            args.add(Timestamp.valueOf(endTime));
        }
        return where.toString();
    }

    private JvmPauseRecord mapRow(ResultSet rs) throws SQLException {
        JvmPauseRecord record = new JvmPauseRecord()
                .setId(rs.getLong("id"))
                .setGcName(rs.getString("gc_name"))
                .setGcCause(rs.getString("gc_cause"))
                .setPauseMs(rs.getLong("pause_ms"))
                .setHeapBeforeMb(rs.getLong("heap_before_mb"))
                .setHeapAfterMb(rs.getLong("heap_after_mb"));
        Timestamp createTime = rs.getTimestamp("create_time");
        record.setCreateTime(createTime == null ? null : createTime.toLocalDateTime());
        return record;
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
