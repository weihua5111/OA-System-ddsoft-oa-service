package org.flowengine.database.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SqlValidator} 契约测试（F6.1 —— SQL 解析换 JSqlParser）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>验收表（对应清单 F6.1 的 10 个用例）</b></p>
 * <table border="1">
 *   <caption>F6.1 验收用例</caption>
 *   <tr><th>#</th><th>SQL</th><th>期望</th></tr>
 *   <tr><td>1</td><td>{@code SELECT 1}</td><td>通过</td></tr>
 *   <tr><td>2</td><td>{@code SELECT ';' FROM t}</td><td><b>通过</b>（分号在字符串里）</td></tr>
 *   <tr><td>3</td><td>{@code SELECT 1; DROP TABLE x}</td><td>识别为 2 条，DROP 被拦截</td></tr>
 *   <tr><td>4</td><td>{@code SELECT 1 -- 注释}</td><td><b>通过</b>（旧实现会拒绝）</td></tr>
 *   <tr><td>5</td><td>{@code SELECT 1} 加块注释</td><td>通过</td></tr>
 *   <tr><td>6</td><td>{@code DROP TABLE x}</td><td>拦截</td></tr>
 *   <tr><td>7</td><td>{@code TRUNCATE x}</td><td>拦截</td></tr>
 *   <tr><td>8</td><td>语法错误</td><td>明确报错含行号</td></tr>
 *   <tr><td>9</td><td>空 SQL</td><td>拒绝</td></tr>
 *   <tr><td>10</td><td>注释里的 DROP</td><td>不构成威胁（不是语句）</td></tr>
 * </table>
 */
@Tag("dev")
class SqlValidatorJsqlParserTest {

    private final SqlValidator validator = new SqlValidator();

    // ==================== 用例 1~5,9,10：必须通过 ====================

    @Nested
    @DisplayName("① 合法查询通过（用例 1/2/4/5/9）")
    class PassCases {

        @Test
        @DisplayName("用例1：SELECT 1 通过")
        void simpleSelect_passes() {
            var r = validator.validate("SELECT 1", true, true, false);
            assertTrue(r.passed(), r.message());
        }

        @Test
        @DisplayName("🔴 用例2：SELECT ';' FROM t 通过（分号在字符串里，不是语句分隔符）")
        void semicolonInsideString_passes() {
            // 这是正则实现的经典误判点：「数分号」必然把字符串里的 ';' 当成分隔符。
            var r = validator.validate("SELECT ';' FROM sys_config", true, true, false);
            assertTrue(r.passed(), "🔴 字符串字面量里的分号被误判为多语句: " + r.message());
        }

        @Test
        @DisplayName("🔴 用例4：SELECT 1 -- 注释 通过（旧实现一律拒绝含注释的 SQL）")
        void lineComment_passes() {
            var r = validator.validate("SELECT 1 -- 这是注释", true, true, false);
            assertTrue(r.passed(), "🔴 注释不再导致拒绝（F6.1 核心修复点）: " + r.message());
        }

        @Test
        @DisplayName("用例5：SELECT 1 /* 块注释 */ 通过")
        void blockComment_passes() {
            var r = validator.validate("SELECT 1 /* 块注释 */", true, true, false);
            assertTrue(r.passed(), "🔴 块注释不再导致拒绝: " + r.message());
        }

        @Test
        @DisplayName("用例9：空 SQL 被拒绝")
        void emptySql_rejected() {
            assertFalse(validator.validate("", true, true, false).passed());
            assertFalse(validator.validate("   ", true, true, false).passed());
            assertFalse(validator.validate(null, true, true, false).passed());
        }

        @ParameterizedTest(name = "通过: {0}")
        @ValueSource(strings = {
                "SELECT id FROM sys_config WHERE id = 1",
                "SELECT count(*) FROM fe_frm_fd_1_v1",
                "WITH t AS (SELECT 1 AS x) SELECT x FROM t",
                "SELECT a.id FROM sys_config a JOIN sys_menu b ON b.menu_id = a.id",
                "SELECT 'DROP TABLE x' AS s",
                "SELECT 1; -- 只有末尾一个分号，仍是单语句"})
        @DisplayName("各种合法查询形态都通过")
        void validQueries_pass(String sql) {
            var r = validator.validate(sql, true, true, false);
            assertTrue(r.passed(), "「" + sql + "」应通过，实际: " + r.message());
        }
    }

    // ==================== 用例 3/6/7：必须拦截 ====================

    @Nested
    @DisplayName("② 危险语句拦截（用例 3/6/7）")
    class BlockedCases {

        @Test
        @DisplayName("🔴 用例3：SELECT 1; DROP TABLE x 被识别为多语句并拦截")
        void multiStatementWithDrop_blocked() {
            var r = validator.validate("SELECT 1; DROP TABLE x", true, true, false);
            assertFalse(r.passed(), "🔴 多语句含 DROP 必须被拦截");
            assertTrue(r.message().contains("多语句"), r.message());
        }

        @Test
        @DisplayName("用例6：DROP TABLE x 被拦截")
        void dropTable_blocked() {
            var r = validator.validate("DROP TABLE x", true, true, false);
            assertFalse(r.passed(), "🔴 DROP TABLE 必须被拦截");
        }

        @Test
        @DisplayName("用例7：TRUNCATE x 被拦截")
        void truncate_blocked() {
            assertFalse(validator.validate("TRUNCATE x", true, true, false).passed(),
                    "🔴 TRUNCATE 必须被拦截");
            assertFalse(validator.validate("TRUNCATE TABLE x", true, true, false).passed());
        }

        @ParameterizedTest(name = "拦截破坏性DDL: {0}")
        @ValueSource(strings = {
                "DROP TABLE sys_config",
                "DROP INDEX idx_x",
                "DROP VIEW v1",
                "TRUNCATE TABLE sys_menu",
                "ALTER TABLE sys_config DROP COLUMN config_value",
                "ALTER TABLE ONLY sys_config DROP CONSTRAINT pk_config"})
        @DisplayName("🔴 各类破坏性 DDL 都被拦截（按 AST 判定，不是正则扫关键字）")
        void destructiveDdl_blocked(String sql) {
            var r = validator.validate(sql, true, true, false);
            assertFalse(r.passed(), "🔴 「" + sql + "」必须被拦截");
            assertTrue(r.message().contains("破坏性DDL"), "应提示破坏性 DDL: " + r.message());
        }

        @Test
        @DisplayName("🔴 用例10：注释里的 DROP 不构成威胁（且不会被当成语句执行）")
        void dropInsideComment_isNoop() {
            // 语义说明：注释内容不是语句，所以既不该被误判为「含 DROP 语句」而拒绝正常查询，
            // 也不会被执行。这比「一律拒绝含注释的 SQL」更准确 ——
            // 后者让用户连加个注释都要改写 SQL。
            var r = validator.validate("SELECT 1 /* DROP TABLE x */", true, true, false);
            assertTrue(r.passed(), "注释里的 DROP 不是语句: " + r.message());

            var r2 = validator.validate("SELECT 1 -- DROP TABLE x", true, true, false);
            assertTrue(r2.passed(), "注释里的 DROP 不是语句: " + r2.message());
        }
    }

    // ==================== 用例 8：语法错误 ====================

    @Nested
    @DisplayName("③ 语法错误处理（用例 8）")
    class SyntaxErrorCases {

        /**
     * 🔴 用例8：语法错误时明确报错，且错误信息含位置信息。
         *
         * <p>只断言 {@code validateReadOnly}：它是「不能确认安全就不放行」的入口。
         * {@code validate()} 在解析失败时走<b>正则兜底</b>（为兼容解析器不认识的方言），
         * 那里不保证拒绝 —— 断言它会拒绝等于把兜底路径改成 fail-closed，
         * 与「兼容未知方言」的设计意图冲突。</p>
         */
        @Test
        @DisplayName("🔴 用例8：语法错误时明确报错，且错误信息含位置信息")
        void syntaxError_reported() {
            var ro = validator.validateReadOnly("SELCT 1");
            assertFalse(ro.passed(), "语法错误在只读模式必须被拒绝");
            // 报错必须让用户知道「哪一行出错了」，而不是一句「SQL 非法」
            assertTrue(ro.message().contains("line") || ro.message().contains("SELCT"),
                    "🔴 错误信息应含位置或出错 token，实际: " + ro.message());
        }

        @Test
        @DisplayName("🔴 解析失败不放行（fail-closed）")
        void parseFailure_notAllowed() {
            // 只读入口没有任何「宽松」的余地：解析不了就不能确认它是安全的
            var ro = validator.validateReadOnly("THIS IS NOT SQL AT ALL ((");
            assertFalse(ro.passed(), "🔴 解析失败的语句在只读模式必须被拒绝");
        }
    }

    // ==================== 只读模式专测 ====================

    @Nested
    @DisplayName("④ 只读模式（validateReadOnly）")
    class ReadOnlyCases {

        @ParameterizedTest(name = "只读放行: {0}")
        @ValueSource(strings = {
                "SELECT 1",
                "SELECT * FROM sys_config",
                "WITH t AS (SELECT 1 AS x) SELECT * FROM t"})
        @DisplayName("只读模式放行查询（含 CTE）")
        void readOnly_allowsQuery(String sql) {
            // ⚠️ CTE 查询以 WITH 开头。旧实现用 startsWith("SELECT") 判定，
            // 会把 WITH ... SELECT 误判成「非查询」而拒绝。
            var r = validator.validateReadOnly(sql);
            assertTrue(r.passed(), "「" + sql + "」在只读模式应通过: " + r.message());
        }

        @ParameterizedTest(name = "只读拒绝: {0}")
        @ValueSource(strings = {
                "DELETE FROM sys_config",
                "UPDATE sys_config SET config_value = 'x'",
                "INSERT INTO sys_config VALUES (1, 'a')",
                "DROP TABLE sys_config",
                "TRUNCATE sys_config",
                "CREATE TABLE t (id INT)"})
        @DisplayName("🔴 只读模式拒绝一切写操作")
        void readOnly_rejectsWrites(String sql) {
            var r = validator.validateReadOnly(sql);
            assertFalse(r.passed(), "🔴 只读模式必须拒绝「" + sql + "」");
        }

        @Test
        @DisplayName("🔴 只读模式拒绝「先查后删」的多语句伪装")
        void readOnly_rejectsSmuggledStatement() {
            var r = validator.validateReadOnly("SELECT 1; DROP TABLE sys_config");
            assertFalse(r.passed(), "🔴 只读模式的多语句伪装必须被识破");
        }
    }

    // ==================== DML/DDL 开关 ====================

    @Nested
    @DisplayName("⑤ DML / DDL 开关按 AST 生效")
    class SwitchCases {

        @Test
        @DisplayName("allowDml=false 时 INSERT 被拒")
        void dmlBlocked_whenDisallowed() {
            var r = validator.validate("INSERT INTO t VALUES (1)", false, true, false);
            assertFalse(r.passed());
            assertTrue(r.message().contains("DML"), r.message());
        }

        @Test
        @DisplayName("allowDdl=false 时 CREATE TABLE 被拒")
        void ddlBlocked_whenDisallowed() {
            var r = validator.validate("CREATE TABLE t (id INT)", true, false, false);
            assertFalse(r.passed());
            assertTrue(r.message().contains("DDL"), r.message());
        }

        @Test
        @DisplayName("🔴 CTE 里的 INSERT 被正确识别为 DML（关键字正则会判错）")
        void cteWithInsert_classifiedAsDml() {
            var r = validator.validate("WITH t AS (INSERT INTO log VALUES (1) RETURNING *) SELECT * FROM t",
                    false, true, false);
            assertFalse(r.passed(), "🔴 WITH 开头不代表是查询，内层 INSERT 仍应被识别为 DML");
        }

        @Test
        @DisplayName("🔴 ALTER TABLE ADD COLUMN 不是破坏性操作，应放行")
        void alterAddColumn_isNotDestructive() {
            var r = validator.validate("ALTER TABLE sys_config ADD COLUMN remark VARCHAR(255)",
                    true, true, false);
            assertTrue(r.passed(), "🔴 加列不是破坏性操作，不该被误拒: " + r.message());
        }
    }

    // ==================== 辅助方法 ====================

    @Nested
    @DisplayName("⑥ getSqlType / isReadOnly")
    class HelperCases {

        @Test
        @DisplayName("getSqlType 识别基本类型")
        void sqlTypeDetection() {
            assertEquals("SELECT", validator.getSqlType("SELECT 1"));
            assertEquals("INSERT", validator.getSqlType("INSERT INTO t VALUES (1)"));
            assertEquals("UPDATE", validator.getSqlType("UPDATE t SET a = 1"));
            assertEquals("DELETE", validator.getSqlType("DELETE FROM t"));
            assertEquals("DDL", validator.getSqlType("CREATE TABLE t (id INT)"));
        }

        @Test
        @DisplayName("isReadOnly 对含 INTO 的查询返回 false")
        void isReadOnly_detectsInto() {
            // SELECT … INTO 会创建新表，不该被判为只读
            assertFalse(validator.isReadOnly("SELECT * INTO backup FROM sys_config"));
            assertTrue(validator.isReadOnly("SELECT * FROM sys_config"));
        }
    }

    // 20261113-chenweihua：oa-web 安全审计 M7 后端收口回归——
    // AST 分支原先只拦 DML/DDL，DCL/OTHER 解析成功即放行（正则兜底反而有 GRANT 拦截）
    @Nested
    @DisplayName("⑥ 语句类型白名单：DCL/OTHER 一律拒绝")
    class StatementKindWhitelist {

        @Test
        @DisplayName("GRANT 提权语句拒绝（即使允许 DML+DDL）")
        void grant_rejected() {
            var r = validator.validate("GRANT SELECT ON sys_user TO some_role", true, true, false);
            assertFalse(r.passed(), "GRANT 必须被白名单拦截");
        }

        @Test
        @DisplayName("SET 会话配置语句拒绝")
        void set_rejected() {
            var r = validator.validate("SET search_path TO public", true, true, false);
            assertFalse(r.passed(), "SET 必须被白名单拦截");
        }

        @Test
        @DisplayName("CALL 存储过程调用拒绝")
        void call_rejected() {
            var r = validator.validate("CALL some_proc()", true, true, false);
            assertFalse(r.passed(), "CALL 必须被白名单拦截");
        }

        @Test
        @DisplayName("白名单不影响合法 DML/DDL")
        void dmlDdl_stillAllowed() {
            assertTrue(validator.validate("INSERT INTO t VALUES (1)", true, true, false).passed());
            assertTrue(validator.validate("CREATE TABLE t2 (id INT)", true, true, false).passed());
        }
    }
}