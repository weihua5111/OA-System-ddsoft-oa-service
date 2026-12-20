package org.flowengine.common.monitor.slow;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua：验证 SlowLogQueryService 的汇总时间窗与按接口聚合（limit 默认/上限、SQL 口径、字段映射）。
 * 用 mock 的 JdbcTemplate 断言拼出的 SQL 与绑定参数，不依赖真实数据库。
 */
@Tag("dev")
class SlowLogQueryServiceTest {

    private static void stubSummary(JdbcTemplate jdbcTemplate, ResultSet rs) {
        when(jdbcTemplate.query(anyString(),
                ArgumentMatchers.<ResultSetExtractor<Map<String, Object>>>any(),
                any(Object[].class)))
                .thenAnswer(inv -> {
                    ResultSetExtractor<Map<String, Object>> extractor = inv.getArgument(1);
                    return extractor.extractData(rs);
                });
    }

    @Test
    void normalizeTopLimitShouldDefaultAndClamp() {
        assertEquals(10, SlowLogQueryService.normalizeTopLimit(0));
        assertEquals(10, SlowLogQueryService.normalizeTopLimit(-3));
        assertEquals(1, SlowLogQueryService.normalizeTopLimit(1));
        assertEquals(10, SlowLogQueryService.normalizeTopLimit(10));
        assertEquals(50, SlowLogQueryService.normalizeTopLimit(50));
        assertEquals(50, SlowLogQueryService.normalizeTopLimit(51));
        assertEquals(50, SlowLogQueryService.normalizeTopLimit(9999));
    }

    @Test
    void summaryWithoutQueryShouldStayFullTable() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(true, false);
        when(rs.getLong("total")).thenReturn(42L);
        when(rs.getLong("max_ms")).thenReturn(1234L);
        when(rs.getLong("request_count")).thenReturn(40L);
        when(rs.getLong("sql_only_count")).thenReturn(2L);
        when(rs.getLong("nosql_request_count")).thenReturn(5L);
        when(rs.getLong("client_timeout_count")).thenReturn(1L);
        stubSummary(jdbcTemplate, rs);

        SlowLogQueryService service = new SlowLogQueryService(jdbcTemplate);
        Map<String, Object> result = service.summary();

        assertEquals(42L, result.get("total"));
        assertEquals(1234L, result.get("maxMs"));
        assertEquals(40L, result.get("requestCount"));
        assertEquals(2L, result.get("sqlCount"));
        assertEquals(5L, result.get("noSqlRequestCount"));
        assertEquals(1L, result.get("clientTimeoutCount"));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sqlCaptor.capture(),
                ArgumentMatchers.<ResultSetExtractor<Map<String, Object>>>any(),
                any(Object[].class));
        assertFalse(sqlCaptor.getValue().contains("WHERE"), "无参 summary() 必须保持全表无 where 语义");
    }

    @Test
    void summaryWithQueryShouldApplyTimeWindow() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(true, false);
        when(rs.getLong("total")).thenReturn(3L);
        when(rs.getLong("max_ms")).thenReturn(2500L);
        stubSummary(jdbcTemplate, rs);

        LocalDateTime begin = LocalDateTime.of(2026, 12, 18, 0, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 19, 0, 0, 0);
        SlowLogQuery query = new SlowLogQuery();
        query.setBeginTime(begin);
        query.setEndTime(end);

        SlowLogQueryService service = new SlowLogQueryService(jdbcTemplate);
        Map<String, Object> result = service.summary(query);

        assertEquals(3L, result.get("total"));
        assertEquals(2500L, result.get("maxMs"));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sqlCaptor.capture(),
                ArgumentMatchers.<ResultSetExtractor<Map<String, Object>>>any(),
                eq(Timestamp.valueOf(begin)), eq(Timestamp.valueOf(end)));
        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("create_time >= ?"));
        assertTrue(sql.contains("create_time <= ?"));
        assertFalse(sql.toUpperCase().contains("SELECT *"));
    }

    @Test
    void summaryShouldReturnZeroDefaultsOnDbFailure() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(anyString(),
                ArgumentMatchers.<ResultSetExtractor<Map<String, Object>>>any(),
                any(Object[].class)))
                .thenThrow(new RuntimeException("db down"));

        SlowLogQueryService service = new SlowLogQueryService(jdbcTemplate);
        Map<String, Object> result = service.summary();

        assertEquals(0L, result.get("total"));
        assertEquals(0L, result.get("maxMs"));
        assertEquals(0L, result.get("requestCount"));
        assertEquals(0L, result.get("sqlCount"));
        assertEquals(0L, result.get("noSqlRequestCount"));
        assertEquals(0L, result.get("clientTimeoutCount"));
    }

    @Test
    void topEndpointsShouldGroupByUriAndClampLimitToUpperBound() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        ResultSet rs = mock(ResultSet.class);
        LocalDateTime last = LocalDateTime.of(2026, 12, 19, 9, 30, 0);
        when(rs.getString("uri")).thenReturn("/order/list");
        when(rs.getString("handler")).thenReturn("OrderController.list");
        when(rs.getLong("slow_count")).thenReturn(3L);
        when(rs.getLong("max_ms")).thenReturn(2500L);
        when(rs.getDouble("avg_ms")).thenReturn(1833.6);
        when(rs.getDouble("avg_sql_ms")).thenReturn(100.4);
        when(rs.getLong("nosql_count")).thenReturn(1L);
        when(rs.getTimestamp("last_time")).thenReturn(Timestamp.valueOf(last));
        when(jdbcTemplate.query(anyString(),
                ArgumentMatchers.<RowMapper<Map<String, Object>>>any(),
                any(Object[].class)))
                .thenAnswer(inv -> {
                    RowMapper<Map<String, Object>> mapper = inv.getArgument(1);
                    return List.of(mapper.mapRow(rs, 0));
                });

        LocalDateTime begin = LocalDateTime.of(2026, 12, 18, 0, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 19, 0, 0, 0);
        SlowLogQuery query = new SlowLogQuery();
        query.setBeginTime(begin);
        query.setEndTime(end);
        // topEndpoints 口径固定 REQUEST，应忽略调用方传入的 logType
        query.setLogType("SQL");

        SlowLogQueryService service = new SlowLogQueryService(jdbcTemplate);
        List<Map<String, Object>> rows = service.topEndpoints(query, 999);

        assertEquals(1, rows.size());
        Map<String, Object> row = rows.get(0);
        assertEquals("/order/list", row.get("uri"));
        assertEquals("OrderController.list", row.get("handler"));
        assertEquals(3L, row.get("count"));
        assertEquals(2500L, row.get("maxMs"));
        assertEquals(1834L, row.get("avgMs"));
        assertEquals(100L, row.get("avgSqlMs"));
        assertEquals(1L, row.get("noSqlCount"));
        assertEquals(last, row.get("lastTime"));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sqlCaptor.capture(),
                ArgumentMatchers.<RowMapper<Map<String, Object>>>any(),
                eq(Timestamp.valueOf(begin)), eq(Timestamp.valueOf(end)), eq(50));
        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("SELECT uri, MAX(handler) AS handler, COUNT(*) AS slow_count"));
        assertFalse(sql.toUpperCase().contains("SELECT *"));
        assertTrue(sql.contains("log_type = 'REQUEST'"));
        assertFalse(sql.contains("log_type = ?"), "不应把 query.logType 拼进 where");
        assertTrue(sql.contains("GROUP BY uri"));
        assertTrue(sql.contains("ORDER BY slow_count DESC, max_ms DESC"));
        assertTrue(sql.contains("LIMIT ?"));
    }

    @Test
    void topEndpointsShouldDefaultLimitWhenNotPositive() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(anyString(),
                ArgumentMatchers.<RowMapper<Map<String, Object>>>any(),
                any(Object[].class)))
                .thenReturn(List.of());

        SlowLogQueryService service = new SlowLogQueryService(jdbcTemplate);
        List<Map<String, Object>> rows = service.topEndpoints(null, 0);

        assertTrue(rows.isEmpty());
        verify(jdbcTemplate).query(anyString(),
                ArgumentMatchers.<RowMapper<Map<String, Object>>>any(),
                eq(10));
    }
}
