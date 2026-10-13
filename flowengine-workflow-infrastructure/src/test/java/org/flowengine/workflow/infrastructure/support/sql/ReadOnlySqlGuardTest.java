package org.flowengine.workflow.infrastructure.support.sql;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ReadOnlySqlGuard 单元测试。
 * <p>
 * 20261013-本测试只断言「该拒绝的抛 IllegalArgumentException / 该放行的通过」这一对外行为，
 * 不断言 scan()/identifiers() 等内部方法被调用与否，避免把实现细节钉死在测试里。
 */
@Tag("dev")
class ReadOnlySqlGuardTest {

    // ---------- 非空校验 ----------

    @Test
    @DisplayName("null / 空串 / 全空白 一律拒绝")
    void rejectsBlankInput() {
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(null));
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(""));
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate("   "));
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate("\t\r\n "));
    }

    // ---------- 语句类型白名单 ----------

    @ParameterizedTest(name = "放行: {0}")
    @ValueSource(strings = {
            "SELECT 1",
            "select id from ledger where amount > 0",
            "WITH a AS (SELECT 1) SELECT * FROM a",
            "with a as (select 1 as x) select x from a",
            "SELECT * FROM t WHERE memo = '-- not a comment'",
            "SELECT 'a;b' AS tricky FROM t"
    })
    @DisplayName("只读查询放行")
    void allowsReadOnlySql(String sql) {
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate(sql));
        assertTrue(ReadOnlySqlGuard.check(sql).isEmpty());
    }

    @ParameterizedTest(name = "拒绝: {0}")
    @ValueSource(strings = {
            "INSERT INTO t VALUES (1)",
            "UPDATE t SET a = 1",
            "DELETE FROM t",
            "DROP TABLE t",
            "TRUNCATE TABLE t",
            "CREATE TABLE t (a int)",
            "CALL some_proc()",
            "EXPLAIN SELECT 1"
    })
    @DisplayName("非 SELECT/WITH 开头一律拒绝")
    void rejectsNonReadOnlyStatements(String sql) {
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(sql));
        assertTrue(ReadOnlySqlGuard.check(sql).isPresent());
    }

    // ---------- 单语句（分号） ----------

    @Test
    @DisplayName("多语句注入必须被拒绝")
    void rejectsMultipleStatements() {
        String attack = "SELECT 1; DROP TABLE x";
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(attack));
        assertTrue(ReadOnlySqlGuard.check(attack).get().contains("分号"));
    }

    @ParameterizedTest(name = "拒绝分号: {0}")
    @ValueSource(strings = {
            "SELECT 1;",                                   // 尾部空语句同样拒绝
            "SELECT 1 ; DROP TABLE x",
            "SELECT 1;SELECT 2",
            "SELECT 1 /* ; */; DROP TABLE x"
    })
    @DisplayName("任何残留分号都拒绝，含结尾分号")
    void rejectsAnySemicolon(String sql) {
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(sql));
    }

    // ---------- 注释绕过 ----------

    @ParameterizedTest(name = "拒绝注释: {0}")
    @ValueSource(strings = {
            "SELECT/*c*/1",                 // 注释藏在关键字之间
            "SELECT 1 -- ok",               // 行注释
            "SELECT 1 -- ok\n; DROP TABLE x",
            "SELECT 1 /* ok */",
            "SELECT 1 /*! UNION */ UNION SELECT 2",
            "SELECT 1 # mysql style comment",
            "SELECT 1 # c\nFROM t"
    })
    @DisplayName("三种注释注释掉逃逸一律拒绝")
    void rejectsComments(String sql) {
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(sql));
        assertTrue(ReadOnlySqlGuard.check(sql).isPresent());
    }

    @Test
    @DisplayName("字面量里的注释符与分号不算注释/多语句")
    void literalsAreNotTreatedAsCommentsOrSemicolons() {
        String sql = "SELECT * FROM t WHERE memo = '-- note; not a comment' AND tag = '#1'";
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate(sql));
    }

    @Test
    @DisplayName("未闭合引号 fail-closed")
    void rejectsUnterminatedQuote() {
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate("SELECT * FROM t WHERE a = 'oops"));
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate("SELECT 1 /* oops"));
    }

    // ---------- 危险关键字（词边界） ----------

    @ParameterizedTest(name = "拒绝关键字: {0}")
    @ValueSource(strings = {
            "SELECT * FROM t INTO backup_t",
            "select * from t into x",
            "SELECT 1; SET ROLE admin",
            "SELECT (SELECT 1 FROM t) UNION ALL DELETE FROM u",
            "SELECT * FROM t FOR UPDATE",
            "SELECT * FROM t WHERE id IN (SELECT id FROM t) GROUP BY a HAVING count(*) > 0 /* DROP TABLE x */"
    })
    @DisplayName("危险关键字（写语义/事务控制）必须被拦")
    void rejectsDangerousKeywords(String sql) {
        assertThrows(IllegalArgumentException.class, () -> ReadOnlySqlGuard.validate(sql));
    }

    @Test
    @DisplayName("危险关键字按词边界匹配，OFFSET / 下划线标识符不误杀")
    void doesNotMatchDangerousKeywordsAsSubstrings() {
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate("SELECT * FROM t LIMIT 10 OFFSET 5"));
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate("SELECT offset_set, insert_time FROM t"));
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate("SELECT dropped_flag FROM t WHERE into_count > 0"));
    }

    @Test
    @DisplayName("字面量里的危险关键字不算关键字")
    void dangerousKeywordInsideLiteralIsAllowed() {
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate("SELECT * FROM t WHERE note = 'please DROP TABLE'"));
    }

    // ---------- 顶层 LIMIT 判定 ----------

    @Test
    @DisplayName("缺少顶层 LIMIT 时需要包裹")
    void requiresWrapWithoutTopLevelLimit() {
        assertTrue(ReadOnlySqlGuard.requiresRowLimitWrap("SELECT * FROM t"));
        assertTrue(ReadOnlySqlGuard.requiresRowLimitWrap("SELECT * FROM t WHERE a = 1"));
        // 内层子查询的 LIMIT 约束不到外层结果集，同样算需要包裹
        assertTrue(ReadOnlySqlGuard.requiresRowLimitWrap("SELECT * FROM (SELECT * FROM t LIMIT 1) x"));
        assertTrue(ReadOnlySqlGuard.requiresRowLimitWrap(null));
        assertTrue(ReadOnlySqlGuard.requiresRowLimitWrap("  "));
    }

    @Test
    @DisplayName("存在顶层 LIMIT 时不需要包裹")
    void doesNotRequireWrapWithTopLevelLimit() {
        assertFalse(ReadOnlySqlGuard.requiresRowLimitWrap("SELECT * FROM t LIMIT 100"));
        assertFalse(ReadOnlySqlGuard.requiresRowLimitWrap("select * from t limit 10, 20"));
        assertFalse(ReadOnlySqlGuard.requiresRowLimitWrap("WITH a AS (SELECT 1) SELECT * FROM a LIMIT 5"));
        assertFalse(ReadOnlySqlGuard.requiresRowLimitWrap("SELECT * FROM t LIMIT 10 OFFSET 5"));
    }

    // ---------- check / validate 契约 ----------

    @Test
    @DisplayName("validate 抛出的异常信息即 check 返回的拒绝原因")
    void validateExceptionMessageMatchesCheckReason() {
        String sql = "SELECT 1; DROP TABLE x";
        String reason = ReadOnlySqlGuard.check(sql).orElseThrow();
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ReadOnlySqlGuard.validate(sql));
        assertEquals(reason, ex.getMessage());
    }

    @Test
    @DisplayName("放行时 check 返回空 Optional 且不抛异常")
    void checkReturnsEmptyForAllowedSql() {
        assertTrue(ReadOnlySqlGuard.check("SELECT 1").isEmpty());
        assertDoesNotThrow(() -> ReadOnlySqlGuard.validate("SELECT 1"));
    }
}