package org.flowengine.workai.infrastructure.capability.handlers;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** OaCapabilitySupport 全分支单测（D-11 覆盖率：整类行覆盖 >=85%）。 */
@Tag("dev")
@Tag("local")
class OaCapabilitySupportTest {

    private static CapabilityContext ctx(String tenant, Long userId, boolean admin) {
        return new CapabilityContext(tenant, userId, 7L, admin, "127.0.0.1", 11L, 12L, 13L);
    }

    @Test
    void strParsesTrimsAndValidates() {
        assertEquals("", OaCapabilitySupport.str(null, "k", false, 10));
        assertEquals("", OaCapabilitySupport.str(Map.of(), "k", false, 10));
        assertEquals("abc", OaCapabilitySupport.str(Map.of("k", "  abc  "), "k", true, 10));
        IllegalArgumentException req = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.str(Map.of("k", "   "), "k", true, 10));
        assertTrue(req.getMessage().contains("不能为空"));
        IllegalArgumentException len = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.str(Map.of("k", "123456"), "k", false, 5));
        assertTrue(len.getMessage().contains("长度不能超过 5"));
        assertEquals("5", OaCapabilitySupport.str(Map.of("k", 5), "k", false, 5));
    }

    @Test
    void longArgHandlesEmptyNumericAndInvalid() {
        assertNull(OaCapabilitySupport.longArg(null, "id", false));
        assertNull(OaCapabilitySupport.longArg(Map.of(), "id", false));
        assertEquals(42L, OaCapabilitySupport.longArg(Map.of("id", " 42 "), "id", true));
        assertEquals(99L, OaCapabilitySupport.longArg(Map.of("id", 99), "id", true));
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.longArg(Map.of("id", "-1"), "id", false));
        assertTrue(bad.getMessage().contains("必须是数字 ID"));
        assertThrows(IllegalArgumentException.class, () -> OaCapabilitySupport.longArg(Map.of(), "id", true));
    }

    @Test
    void intArgAndLimitClampValues() {
        assertEquals(5, OaCapabilitySupport.intArg(null, "n", 5, 1, 10));
        assertEquals(7, OaCapabilitySupport.intArg(Map.of("n", 7), "n", 5, 1, 10));
        assertEquals(8, OaCapabilitySupport.intArg(Map.of("n", " 8 "), "n", 5, 1, 10));
        assertEquals(5, OaCapabilitySupport.intArg(Map.of("n", "abc"), "n", 5, 1, 10));
        assertEquals(1, OaCapabilitySupport.intArg(Map.of("n", 0), "n", 5, 1, 10));
        assertEquals(10, OaCapabilitySupport.intArg(Map.of("n", 100), "n", 5, 1, 10));
        assertEquals(5, OaCapabilitySupport.intArg(Map.of("n", "bad"), "n", 5, 1, 10));
        assertEquals(20, OaCapabilitySupport.limit(null, 20));
        assertEquals(30, OaCapabilitySupport.limit(Map.of("limit", 100), 20));
        assertEquals(1, OaCapabilitySupport.limit(Map.of("limit", 0), 20));
    }

    @Test
    void numArgParsesAndValidatesRange() {
        assertEquals(1.5d, OaCapabilitySupport.numArg(null, "n", 1.5d));
        assertEquals(2.5d, OaCapabilitySupport.numArg(Map.of("n", "   "), "n", 2.5d));
        assertEquals(3.5d, OaCapabilitySupport.numArg(Map.of("n", 3.5d), "n", 0d));
        assertEquals(4.5d, OaCapabilitySupport.numArg(Map.of("n", "4.5"), "n", 0d));
        IllegalArgumentException notNum = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.numArg(Map.of("n", "abc"), "n", 0d));
        assertTrue(notNum.getMessage().contains("必须是数字"));
        IllegalArgumentException neg = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.numArg(Map.of("n", -1), "n", 0d));
        assertTrue(neg.getMessage().contains("超出合理范围"));
        IllegalArgumentException big = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.numArg(Map.of("n", 1_000_000_000_001d), "n", 0d));
        assertTrue(big.getMessage().contains("超出合理范围"));
    }

    @Test
    void cutHandlesNullShortAndLong() {
        assertNull(OaCapabilitySupport.cut(null, 5));
        assertEquals("abc", OaCapabilitySupport.cut("abc", 5));
        assertEquals("abcde", OaCapabilitySupport.cut("abcde", 5));
        assertEquals("abcde…", OaCapabilitySupport.cut("abcdef", 5));
    }

    @Test
    void dateTimeDateAndTimeParseAllSupportedFormats() {
        assertNull(OaCapabilitySupport.dateTime(null, "t", false));
        assertEquals(LocalDateTime.of(2026, 1, 2, 3, 4, 5),
                OaCapabilitySupport.dateTime(Map.of("t", "2026-01-02T03:04:05"), "t", true));
        assertEquals(LocalDateTime.of(2026, 1, 2, 3, 4, 5),
                OaCapabilitySupport.dateTime(Map.of("t", "2026-01-02 03:04:05"), "t", false));
        assertEquals(LocalDateTime.of(2026, 1, 2, 3, 4),
                OaCapabilitySupport.dateTime(Map.of("t", "2026-01-02 03:04"), "t", false));
        IllegalArgumentException badDt = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.dateTime(Map.of("t", "2026/01/02 03:04"), "t", false));
        assertTrue(badDt.getMessage().contains("时间格式应为"));

        assertNull(OaCapabilitySupport.date(null, "d", false));
        assertEquals(LocalDate.of(2026, 1, 2), OaCapabilitySupport.date(Map.of("d", "2026-01-02"), "d", true));
        IllegalArgumentException badDate = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.date(Map.of("d", "2026/01/02"), "d", false));
        assertTrue(badDate.getMessage().contains("日期格式应为"));

        assertNull(OaCapabilitySupport.time(null, "tm", false));
        assertEquals(LocalTime.of(3, 4), OaCapabilitySupport.time(Map.of("tm", "03:04"), "tm", false));
        assertEquals(LocalTime.of(3, 4, 5), OaCapabilitySupport.time(Map.of("tm", "03:04:05"), "tm", true));
        IllegalArgumentException badTime = assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.time(Map.of("tm", "25:00"), "tm", false));
        assertTrue(badTime.getMessage().contains("时间格式应为"));
    }

    @Test
    void fmtAndFmtTimestampFormatValues() {
        assertNull(OaCapabilitySupport.fmt(null));
        assertEquals("2026-01-02 03:04", OaCapabilitySupport.fmt(LocalDateTime.of(2026, 1, 2, 3, 4, 5)));
        assertNull(OaCapabilitySupport.fmtTimestamp(null));
        assertEquals("2026-01-02 03:04",
                OaCapabilitySupport.fmtTimestamp(LocalDateTime.of(2026, 1, 2, 3, 4)));
        assertEquals("2026-01-02 03:04", OaCapabilitySupport.fmtTimestamp(
                java.sql.Timestamp.valueOf(LocalDateTime.of(2026, 1, 2, 3, 4))));
        assertEquals("raw", OaCapabilitySupport.fmtTimestamp("raw"));
        assertEquals("123", OaCapabilitySupport.fmtTimestamp(123));
    }

    @Test
    void resultSourceRefAndQueryResultShape() {
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(new LinkedHashMap<>(Map.of("id", 1)));
        Map<String, Object> r = OaCapabilitySupport.result("list", items);
        assertEquals(1, r.get("count"));
        assertEquals(items, r.get("list"));

        Map<String, Object> ref = OaCapabilitySupport.sourceRef("task", "1", "标题", "/route", "metric.a");
        assertEquals("task", ref.get("type"));
        assertEquals("1", ref.get("id"));
        assertEquals("标题", ref.get("title"));
        assertEquals("/route", ref.get("route"));
        assertEquals("metric.a", ref.get("metricKey"));

        Map<String, Object> minimal = OaCapabilitySupport.sourceRef("task", "2", "  ", null, "");
        assertFalse(minimal.containsKey("title"));
        assertFalse(minimal.containsKey("route"));
        assertFalse(minimal.containsKey("metricKey"));

        Map<String, Object> nonEmpty = OaCapabilitySupport.queryResult("rows", items, "无数据", minimal);
        assertEquals(Boolean.TRUE, nonEmpty.get("dataReady"));
        assertFalse(nonEmpty.containsKey("notice"));
        assertEquals(List.of(minimal), nonEmpty.get("sourceRefs"));

        Map<String, Object> empty = OaCapabilitySupport.queryResult("rows", List.of(), "暂无待办", minimal);
        assertEquals(Boolean.FALSE, empty.get("dataReady"));
        assertEquals("暂无待办", empty.get("notice"));
        assertEquals(0, empty.get("count"));
    }

    @Test
    void requireTenantUserIdAndContextParams() {
        assertEquals("000000", OaCapabilitySupport.requireTenant(ctx("000000", 101L, true)));
        assertThrows(IllegalArgumentException.class, () -> OaCapabilitySupport.requireTenant(null));
        assertThrows(IllegalArgumentException.class, () -> OaCapabilitySupport.requireTenant(ctx("  ", 101L, false)));

        assertEquals("101", OaCapabilitySupport.userId(ctx("000000", 101L, false)));
        assertThrows(IllegalArgumentException.class, () -> OaCapabilitySupport.userId(ctx("000000", null, false)));

        CapabilityContext c = ctx("000000", 101L, true);
        MapSqlParameterSource p = OaCapabilitySupport.params(c);
        assertEquals("000000", p.getValue("t"));
        assertEquals(101L, p.getValue("uid"));
        assertEquals("101", p.getValue("uidText"));
        assertEquals(Boolean.TRUE, p.getValue("admin"));
        MapSqlParameterSource nullUser = OaCapabilitySupport.params(ctx("000000", null, false));
        assertNull(nullUser.getValue("uidText"));
        assertNull(nullUser.getValue("uid"));
    }

    @Test
    void mapOfAndObjStrHelpers() {
        Map<String, Object> m = OaCapabilitySupport.mapOf("a", 1, "b", 2, "odd");
        assertEquals(2, m.size());
        assertEquals(1, m.get("a"));
        assertEquals(2, m.get("b"));
        assertTrue(OaCapabilitySupport.mapOf().isEmpty());
        assertNull(OaCapabilitySupport.objStr(null));
        assertEquals("42", OaCapabilitySupport.objStr(42));
    }

    @Test
    void taskStatusNameMapsAllCodesAndInvalidInputs() {
        assertNull(OaCapabilitySupport.taskStatusName(null));
        assertEquals("草稿", OaCapabilitySupport.taskStatusName(1));
        assertEquals("待开始", OaCapabilitySupport.taskStatusName(2L));
        assertEquals("进行中", OaCapabilitySupport.taskStatusName("3"));
        assertEquals("待提交", OaCapabilitySupport.taskStatusName(4));
        assertEquals("待验收", OaCapabilitySupport.taskStatusName(5));
        assertEquals("已完成", OaCapabilitySupport.taskStatusName(6));
        assertEquals("已暂停", OaCapabilitySupport.taskStatusName(7));
        assertEquals("已取消", OaCapabilitySupport.taskStatusName(8));
        assertEquals("已结束", OaCapabilitySupport.taskStatusName(9));
        assertEquals("未知", OaCapabilitySupport.taskStatusName(0));
        assertEquals("未知", OaCapabilitySupport.taskStatusName(99));
        assertNull(OaCapabilitySupport.taskStatusName("not-number"));
        assertNull(OaCapabilitySupport.taskStatusName(" "));
    }

    @Test
    void tenantIdNumericHandlesNullNonNumericAndNumeric() {
        assertEquals(-1L, OaCapabilitySupport.tenantIdNumeric(null));
        assertEquals(-1L, OaCapabilitySupport.tenantIdNumeric(ctx(null, 1L, false)));
        assertEquals(-1L, OaCapabilitySupport.tenantIdNumeric(ctx("T-ABC", 1L, false)));
        assertEquals(0L, OaCapabilitySupport.tenantIdNumeric(ctx("000000", 1L, false)));
        assertEquals(12L, OaCapabilitySupport.tenantIdNumeric(ctx("12", 1L, false)));
        assertEquals(-1L, OaCapabilitySupport.tenantIdNumeric(ctx("1234567890123456789", 1L, false)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void userNameQueriesUserTableAndFallsBackToUserId() {
        List<String>[] rows = new List[] { List.of("张三") };
        NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(new DriverManagerDataSource()) {
            @Override
            public <T> List<T> query(String sql, SqlParameterSource paramSource, RowMapper<T> rowMapper) {
                return (List<T>) rows[0];
            }
        };
        assertEquals("张三", OaCapabilitySupport.userName(jdbc, ctx("000000", 101L, false)));

        rows[0] = List.of();
        assertEquals("101", OaCapabilitySupport.userName(jdbc, ctx("000000", 101L, false)));
        assertThrows(IllegalArgumentException.class,
                () -> OaCapabilitySupport.userName(jdbc, ctx("000000", null, false)));
    }
}
