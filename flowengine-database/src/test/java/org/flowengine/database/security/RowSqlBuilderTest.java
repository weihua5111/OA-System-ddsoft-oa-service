package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link RowSqlBuilder} 契约测试（B2 / F3.2）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>核心验收项A8</b>：「预览的 SQL 与实际执行的 SQL 完全一致」。
 * 本测试从结构上验证这一点：预览与执行调用的是<b>同一个静态方法</b>，
 * 所以只要这个方法是纯函数（无隐藏状态、无随机、无时间依赖），
 * 两次调用必然产出同样的字符串。测试通过多次调用与参数顺序扰动来锁定这个性质。</p>
 */
@Tag("dev")
class RowSqlBuilderTest {

    @Nested
    @DisplayName("UPDATE 语句构建")
    class UpdateCases {

        @Test
        @DisplayName("🔴 值一律是 ? 占位符，绝不出现在 SQL 文本里")
        void valuesAreAlwaysPlaceholders() {
            String sql = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"sys_config\"",
                    List.of("config_value"),
                    List.of("注入'; DROP TABLE x; --"),
                    List.of("config_id"),
                    List.of(123));

            assertTrue(sql.contains("\"config_value\" = ?"), sql);
            assertFalse(sql.contains("DROP TABLE"),
                    "🔴 值被拼进了 SQL 文本 —— 这是直接的注入口: " + sql);
            assertFalse(sql.contains("注入"), "值原文出现在 SQL 里: " + sql);
        }

        @Test
        @DisplayName("带 RETURNING *（一次往返拿到改后整行）")
        void hasReturningClause() {
            String sql = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"t\"", List.of("a"), List.of(1),
                    List.of("id"), List.of(9));
            assertTrue(sql.endsWith("RETURNING *"), sql);
        }

        @Test
        @DisplayName("多列更新的列序与值序严格对应")
        void multiColumnOrderPreserved() {
            String sql = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"t\"",
                    List.of("col_a", "col_b", "col_c"),
                    List.of(1, 2, 3),
                    List.of("id"), List.of(99));
            assertEquals("UPDATE \"public\".\"t\" SET \"col_a\" = ?, \"col_b\" = ?, \"col_c\" = ? "
                    + "WHERE \"id\" = ? RETURNING *", sql);
        }

        @Test
        @DisplayName("🔴 复合主键用 AND 连接")
        void compositePrimaryKey() {
            String sql = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"t\"", List.of("v"), List.of("x"),
                    List.of("k1", "k2"), List.of(1, 2));
            assertTrue(sql.contains("WHERE \"k1\" = ? AND \"k2\" = ?"), sql);
        }

        @Test
        @DisplayName("🔴 无更新列 / 无主键 / 列值数不匹配 都拒绝")
        void invalidInputsRejected() {
            assertThrows(ServiceException.class, () -> RowSqlBuilder.buildUpdateSql(
                    "\"t\"", List.of(), List.of(), List.of("id"), List.of(1)),
                    "没有更新列却生成 UPDATE，会产生一条空操作或语法错误的 SQL");
            assertThrows(ServiceException.class, () -> RowSqlBuilder.buildUpdateSql(
                    "\"t\"", List.of("a"), List.of(1), List.of(), List.of()),
                    "没有 WHERE 的 UPDATE 会更新全表 —— 必须拒绝");
            assertThrows(ServiceException.class, () -> RowSqlBuilder.buildUpdateSql(
                    "\"t\"", List.of("a", "b"), List.of(1), List.of("id"), List.of(1)),
                    "列数与值数不一致会静默写错列");
            assertThrows(ServiceException.class, () -> RowSqlBuilder.buildUpdateSql(
                    "\"t\"", List.of("a"), List.of(1), List.of("id", "k2"), List.of(1)));
        }
    }

    @Nested
    @DisplayName("DELETE 语句构建")
    class DeleteCases {

        @Test
        @DisplayName("🔴 永远带 WHERE —— 无条件 DELETE 是灾难性操作")
        void alwaysHasWhere() {
            assertThrows(ServiceException.class, () -> RowSqlBuilder.buildDeleteSql(
                    "\"public\".\"t\"", List.of(), List.of()),
                    "缺少主键条件却生成了 DELETE —— 等价于 DELETE FROM t");
            String sql = RowSqlBuilder.buildDeleteSql("\"public\".\"t\"", List.of("id"), List.of(1));
            assertTrue(sql.contains("WHERE \"id\" = ?"), sql);
            assertFalse(sql.contains("RETURNING"), "DELETE 不需要 RETURNING: " + sql);
        }
    }

    @Nested
    @DisplayName("INSERT 语句构建")
    class InsertCases {

        @Test
        @DisplayName("列名与占位符一一对应")
        void insertShape() {
            String sql = RowSqlBuilder.buildInsertSql("\"public\".\"t\"",
                    List.of("a", "b"), List.of(1, 2));
            assertEquals("INSERT INTO \"public\".\"t\" (\"a\", \"b\") VALUES (?, ?) RETURNING *", sql);
        }

        @Test
        @DisplayName("空列被拒绝")
        void emptyColumnsRejected() {
            assertThrows(ServiceException.class,
                    () -> RowSqlBuilder.buildInsertSql("\"t\"", List.of(), List.of()));
        }
    }

    @Nested
    @DisplayName("🔴 A8：预览与执行必然一致（同一纯函数）")
    class PreviewConsistency {

        @Test
        @DisplayName("同一入参多次调用产出完全相同的 SQL")
        void deterministicOutput() {
            List<String> cols = List.of("f_title");
            List<Object> vals = List.of("新标题");
            List<String> pkCols = List.of("id");
            List<Object> pkVals = List.of(1L);

            String first = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"fe_frm_fd_1_v1\"", cols, vals, pkCols, pkVals);
            String second = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"fe_frm_fd_1_v1\"", cols, vals, pkCols, pkVals);
            String third = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"fe_frm_fd_1_v1\"", cols, vals, pkCols, pkVals);

            assertEquals(first, second);
            assertEquals(second, third);
        }

        @Test
        @DisplayName("🔴 预览不含时间戳/随机数等易变成分（否则两次预览结果不同，无法比对）")
        void noVolatileComponents() {
            String sql = RowSqlBuilder.buildUpdateSql(
                    "\"public\".\"t\"", List.of("a"), List.of(1), List.of("id"), List.of(1));
            // 纯函数不应包含任何时间或随机来源的痕迹
            assertFalse(sql.matches("(?i).*\\d{4}-\\d{2}-\\d{2}.*"), "SQL 含日期: " + sql);
            assertFalse(sql.contains("UUID"), sql);
            assertFalse(sql.contains("random"), sql);
        }

        @Test
        @DisplayName("列名顺序不同则 SQL 不同（顺序是语义的一部分，不能被悄悄归并）")
        void orderIsSignificant() {
            String a = RowSqlBuilder.buildUpdateSql("\"t\"",
                    List.of("x", "y"), List.of(1, 2), List.of("id"), List.of(1));
            String b = RowSqlBuilder.buildUpdateSql("\"t\"",
                    List.of("y", "x"), List.of(2, 1), List.of("id"), List.of(1));
            assertFalse(a.equals(b),
                    "两列顺序不同但参数同步交换后，SQL 与参数的对应关系不同，不能视为同一个结果");
        }
    }

    @Nested
    @DisplayName("Map → 列/值拆分（顺序对齐）")
    class SplitCases {

        @Test
        @DisplayName("🔴 保序：LinkedHashMap 的插入顺序即列顺序")
        void preservesInsertionOrder() {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("f_a", 1);
            row.put("f_b", 2);
            row.put("f_c", 3);

            List<String> keys = new java.util.ArrayList<>();
            List<Object> values = new java.util.ArrayList<>();
            RowSqlBuilder.split(row, keys, values);

            assertEquals(List.of("f_a", "f_b", "f_c"), keys);
            assertEquals(List.of(1, 2, 3), values,
                    "🔴 值顺序必须与键顺序严格一致，否则会把值写进错误的列");
        }
    }

    @Nested
    @DisplayName("展示用字面量渲染（仅预览，绝不用于执行）")
    class LiteralCases {

        @Test
        @DisplayName("字符串加引号并转义内部单引号")
        void stringQuoted() {
            assertEquals("'abc'", RowSqlBuilder.toLiteral("abc"));
            assertEquals("'it''s'", RowSqlBuilder.toLiteral("it's"),
                    "内部单引号必须翻倍，否则展示的 SQL 本身就是坏的");
        }

        @Test
        @DisplayName("null / 数字 / 布尔 的渲染")
        void scalars() {
            assertEquals("NULL", RowSqlBuilder.toLiteral(null));
            assertEquals("123", RowSqlBuilder.toLiteral(123));
            assertEquals("true", RowSqlBuilder.toLiteral(true));
        }

        @Test
        @DisplayName("行描述用于审计：a=1, b='x'")
        void describeRow() {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", 1);
            row.put("name", "张三");
            assertEquals("(id=1, name='张三')", RowSqlBuilder.describeRow(row));
            assertEquals("{}", RowSqlBuilder.describeRow(null));
        }
    }
}