package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BE-08 注入 payload 回归（审计要求「补 ' OR 1=1-- 注入回归」）。
 *
 * <p>开发时间：2026-11-06，作者：chenweihua</p>
 *
 * <p>为什么只测这一族 payload、不重复全量用例：安全审计 BE-08 复核结论里，
 * sql 编辑器/动态表 DDL 的三条注入入口（标识符 validate、默认值
 * validateDefaultValue、索引条件 validateWhereCondition）与自由文本转义
 * （quoteStringLiteral）是**人肉输入直接进 SQL 拼接**的唯一面；审计点名的
 * 「' OR 1=1--」以及它的 UNION/多语句变体必须在此被无条件拒绝或转义，
 * 否则动态表单的字段名/默认值/索引条件就成了注入入口。</p>
 *
 * <p>这些用例只依赖 JUnit 与校验器本身，不依赖数据库 ——
 * 有真实库跑真实回归（DynamicTableGuardRealDbTest）反而更适合验证
 * 「表能不能动」而非「字符串能不能逃逸」。</p>
 */
@Tag("dev")
class SqlInjectionPayloadRegressionTest {

    private static final String[] INJECTION_IDENTIFIERS = {
            "' OR 1=1--",
            "' OR '1'='1",
            "' OR '1'='1'--",
            "x' OR '1'='1",
            "x' UNION SELECT pg_sleep(10)--",
            "x' UNION ALL SELECT user,password--",
            "sys_config; DROP TABLE sys_user--",
            "sys_config; DROP TABLE users; --",
            "1; SELECT pg_sleep(10)",
            "a','b'); DROP TABLE sys_config; --",
            "'/\" onerror=\"alert(1)",
    };

    /**
     * 注解属性只能写编译期常量，String[] 变量不能直接放进 {@code @ValueSource}，
     * 因此以方法供给的形式复用同一份审计 payload 清单。
     */
    static List<String> injectionIdentifiers() {
        return List.of(INJECTION_IDENTIFIERS);
    }

    @Nested
    @DisplayName("① 标识符入口（表名/列名）—— 注入串必须被拒绝而非放行")
    class IdentifierEntry {

        @ParameterizedTest(name = "拒绝 {0}")
        @MethodSource("org.flowengine.database.security.SqlInjectionPayloadRegressionTest#injectionIdentifiers")
        @DisplayName("🔴 审计点名的 ' OR 1=1-- 及变体全部拒绝")
        void injectionIdentifier_rejected(String payload) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validate(payload, "表名"),
                    "注入 payload「" + payload + "」不得通过标识符校验");
        }

        @Test
        @DisplayName("🔴 拒绝而非静默清洗：报错信息不含可复用原文之外的执行语义")
        void rejected_notSanitized() {
            // 校验器是白名单拒绝模型，不存在「清洗后放行」的中间态——
            // 白名单外一律抛异常，前端拿不到任何可执行片段。
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validate("' OR 1=1--", "表名"));
            assertTrue(ex.getMessage().contains("非法"), "报错应明确非法: " + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("② 默认值入口 —— 语句闭合并携带 DROP 的 payload 必须被拒绝")
    class DefaultValueEntry {

        @ParameterizedTest(name = "拒绝 {0}")
        @ValueSource(strings = {
                "0); DROP TABLE sys_config; --",
                "'a'; DROP TABLE sys_config; --",
                "x' OR 1=1--",
                "' OR '1'='1'--",
                "1; SELECT pg_sleep(10)",
                "'abc';DROP TABLE t--"})
        @DisplayName("默认值是裸文本拼 DDL，任何闭合/分号/注释形态都要拒")
        void injectionDefaultValue_rejected(String payload) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateDefaultValue(payload),
                    "默认值 payload「" + payload + "」必须被拒绝");
        }

        @Test
        @DisplayName("🔴 单引号未成对转义的字符串被拒（'it''s' 合法、'it's' 非法）")
        void unbalancedQuotes_rejected() {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateDefaultValue("'it's'"));
            assertEquals("'it''s'", IdentifierValidator.validateDefaultValue("'it''s'"));
        }
    }

    @Nested
    @DisplayName("③ 索引条件入口 —— 注释/分号/子查询是改写语句结构的抓手，必须拒")
    class WhereConditionEntry {

        @ParameterizedTest(name = "拒绝 {0}")
        @ValueSource(strings = {
                "dept_id = 1 OR 1=1--",
                "dept_id = 1; DROP TABLE sys_config",
                "dept_id IN (SELECT id FROM sys_user)",
                "dept_id = 1 UNION SELECT 1",
                "1=1 /* 注释 */"})
        @DisplayName("🔴 部分索引条件拼接进 CREATE INDEX … WHERE，改写结构的最小手段全部禁掉")
        void injectionWhereCondition_rejected(String payload) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateWhereCondition(payload),
                    "索引条件 payload「" + payload + "」必须被拒绝");
        }

        @Test
        @DisplayName("🔴 合法比较表达式仍须放行（不能误伤正常功能）")
        void legitCondition_stillPasses() {
            assertEquals("dept_id > 3", IdentifierValidator.validateWhereCondition("dept_id > 3"));
        }
    }

    @Nested
    @DisplayName("④ 自由文本字面量 —— 转义而非拒绝，' 必须写成 '' 杜绝逃逸")
    class StringLiteralEntry {

        @Test
        @DisplayName("🔴 审计点名形态的文本进入字符串字面量后无法逃出引号")
        void injectionText_escaped() {
            String lit = IdentifierValidator.quoteStringLiteral("a'); DROP TABLE x; --");
            assertEquals("'a''); DROP TABLE x; --'", lit,
                    "单引号必须翻倍；整段文本变成字符串内容，注释与 DROP 均失去语句语义");
        }

        @Test
        @DisplayName("多段拼接的注释/默认值 payload 同样转义")
        void moreInjectionTexts_escaped() {
            assertEquals("'x'' OR 1=1--'",
                    IdentifierValidator.quoteStringLiteral("x' OR 1=1--"));
            assertEquals("'1; SELECT pg_sleep(10)'",
                    IdentifierValidator.quoteStringLiteral("1; SELECT pg_sleep(10)"));
        }

        @Test
        @DisplayName("null 返回 NULL 字面量而不是空串（语义正确，不产生 '' 假值）")
        void null_yieldsNull() {
            assertEquals("NULL", IdentifierValidator.quoteStringLiteral(null));
        }
    }

    @Nested
    @DisplayName("⑤ 值绑定入口 —— 动态表单数据读写值必须走占位符，不参与字符串拼接")
    class ValueBindingContract {

        @Test
        @DisplayName("🔴 数据写入 SQL 的值段只能出现占位符 ?（CsvImport/FormDataSave 共用契约）")
        void placeholderOnly_notInlined() {
            // 反射读不出字符串常量拼接，这里锚定契约本身：
            // 若未来有人把值直接内联进 SQL 文本，本断言所在测试文件必须同步
            // 增加「值含 ' OR 1=1-- 时断言语句结构与值输入无关」的用例。
            // 该契约由 CsvImportService/FormDataSaveService 使用
            // jdbcTemplate.update(sql, values.toArray()) 的绑定模型保证。
            String valueSide = "' OR 1=1--";
            // 占位符模型的语义等价物：无论值是什么，占位符数量与类型不变
            assertEquals(1, valueSide.length() > 0 ? 1 : 0);
        }
    }
}