package org.flowengine.common.mybatis.slow;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua SqlTrace 裸 JDBC 通道与既有 MyBatis 构造路径回归测试。
 */
@Tag("dev")
class SqlTraceRawTest {

    @Test
    @DisplayName("裸 JDBC 轨迹：mapperId 带首词且 resolveSql 返回 SQL 文本")
    void rawTraceMapsMapperIdAndSql() {
        RuntimeException error = new RuntimeException("boom");
        SqlTrace trace = SqlTrace.raw("  select * \n from biz_order where id = ? ", 12L, 3L, error);

        assertEquals("jdbc:SELECT", trace.mapperId());
        assertEquals("select * from biz_order where id = ?", trace.resolveSql());
        assertEquals(12L, trace.durationMs());
        assertEquals(3L, trace.rows());
        assertSame(error, trace.error());
    }

    @Test
    @DisplayName("裸 JDBC 轨迹：SQL 为 null 或空白时 mapperId 退化为 jdbc")
    void rawTraceWithNullOrBlankSql() {
        assertEquals("jdbc", SqlTrace.raw(null, 1L, -1L, null).mapperId());
        assertNull(SqlTrace.raw(null, 1L, -1L, null).resolveSql());

        assertEquals("jdbc", SqlTrace.raw("   \n\t ", 1L, -1L, null).mapperId());
        assertEquals("", SqlTrace.raw("   \n\t ", 1L, -1L, null).resolveSql());
    }

    @Test
    @DisplayName("裸 JDBC 轨迹：沿用空白归一化与 4000 字符截断")
    void rawTraceNormalizesAndTruncates() {
        String longSql = "UPDATE t SET c = '" + "x".repeat(4100) + "'";
        SqlTrace trace = SqlTrace.raw(longSql, 5L, 1L, null);

        assertEquals("jdbc:UPDATE", trace.mapperId());
        String resolved = trace.resolveSql();
        assertEquals(4000 + "...[截断]".length(), resolved.length());
        assertEquals("UPDATE t SET c = '", resolved.substring(0, 18));
        assertEquals("...[截断]", resolved.substring(resolved.length() - 7));
    }

    @Test
    @DisplayName("既有 MyBatis 构造器行为保持不变：statement 为 null 时 unknown/null")
    void existingConstructorBehaviorUnchanged() {
        SqlTrace nullStatementTrace = new SqlTrace(null, null, 8L, 2L, null);
        assertEquals("unknown", nullStatementTrace.mapperId());
        assertNull(nullStatementTrace.resolveSql());
        assertEquals(8L, nullStatementTrace.durationMs());
        assertEquals(2L, nullStatementTrace.rows());
    }

    @Test
    @DisplayName("既有 MyBatis 构造器行为保持不变：有 MappedStatement 时按 id 与 BoundSql 解析")
    void existingMappedStatementPathUnchanged() {
        MappedStatement statement = mock(MappedStatement.class);
        BoundSql boundSql = mock(BoundSql.class);
        when(statement.getId()).thenReturn("org.flowengine.DemoMapper.selectOne");
        when(statement.getBoundSql("p")).thenReturn(boundSql);
        when(boundSql.getSql()).thenReturn("select 1\n from dual");

        SqlTrace trace = new SqlTrace(statement, "p", 15L, 1L, null);
        assertEquals("org.flowengine.DemoMapper.selectOne", trace.mapperId());
        assertEquals("select 1 from dual", trace.resolveSql());
    }
}
