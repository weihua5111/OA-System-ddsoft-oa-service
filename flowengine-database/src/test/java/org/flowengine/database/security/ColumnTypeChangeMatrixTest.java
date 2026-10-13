package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ColumnTypeChangeMatrix} 与字面量校验的契约测试（F2.6 + 注入防护）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p>类型名全部用 {@code information_schema} 里PG 的<b>真实</b>写法
 * （{@code character varying}、{@code timestamp without time zone}），
 * 而不是想当然的 {@code varchar} —— 归一化逻辑的 bug 恰恰出现在这两种写法不一致的地方。</p>
 */
@Tag("dev")
class ColumnTypeChangeMatrixTest {

    @Nested
    @DisplayName("类型归一化 —— PG 真实类型名")
    class NormalizeType {

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({
                // ⚠️ 含逗号的值必须用单引号包起来：@CsvSource 默认以逗号分隔，
                //    不加引号时 numeric(18,4) 会被切成两列，参数错位且难以察觉。
                "'character varying(64)', 'varchar(64)'",
                "'VARCHAR(255)',             'varchar(255)'",
                "'character varying',        'text'",
                "'varchar',                  'text'",
                "'varchar(20)',              'varchar(20)'",
                "'text',                     'text'",
                "'character',                'char'",
                "'numeric(18,4)',            'numeric(18,4)'",
                "'numeric(10)',              'numeric(10)'",
                "'timestamp without time zone', 'timestamp'",
                "'timestamp with time zone',    'timestamptz'",
                "'bigint',                   'bigint'",
                "'jsonb',                    'jsonb'",
                "'double precision',         'double precision'"
        })
        @DisplayName("PG 类型名归一化正确")
        void normalizedCorrectly(String raw, String expected) {
            assertEquals(expected, ColumnTypeChangeMatrix.normalizeType(raw));
        }

        @Test
        @DisplayName("🔴 关键：character varying(64) 与 varchar(64) 必须归一为同一个键")
        void informationSchemaForm_matchesShortForm() {
            // information_schema 返回的是 character varying(64)，
            // 前端/表单引擎给的却是 VARCHAR(64)。若两者归一结果不同，
            // 长度比较就会失效，varchar(100)→varchar(10) 的截断检查会被跳过。
            assertEquals(ColumnTypeChangeMatrix.normalizeType("character varying(100)"),
                    ColumnTypeChangeMatrix.normalizeType("VARCHAR(100)"));
        }

        @Test
        @DisplayName("空类型被拒")
        void blankRejected() {
            assertThrows(ServiceException.class, () -> ColumnTypeChangeMatrix.normalizeType(null));
            assertThrows(ServiceException.class, () -> ColumnTypeChangeMatrix.normalizeType("  "));
        }

        @Test
        @DisplayName("varcharLength 能从归一化类型取长度")
        void varcharLengthExtracted() {
            assertEquals(64, ColumnTypeChangeMatrix.varcharLength("varchar(64)"));
            assertEquals(-1, ColumnTypeChangeMatrix.varcharLength("text"));
            assertEquals(-1, ColumnTypeChangeMatrix.varcharLength("bigint"));
        }
    }

    @Nested
    @DisplayName("安全矩阵 —— 硬禁止组合")
    class ForbiddenCombinations {

        @Test
        @DisplayName("🔴 JSONB → varchar 被禁止")
        void jsonbToVarchar_forbidden() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> ColumnTypeChangeMatrix.assertNotForbidden("jsonb", "character varying(50)",
                            "fe_frm_fd_1_v1", "f_data"));
            assertTrue(ex.getMessage().contains("JSONB"), ex.getMessage());
            assertTrue(ex.getMessage().contains("fe_frm_fd_1_v1"), "错误信息应点名表列");
        }

        @ParameterizedTest(name = "禁止: {0} → {1}")
        @CsvSource({
                "'jsonb', 'character varying(50)'",
                "'jsonb', 'text'",
                "'jsonb', 'bigint'",
                "'text',  'jsonb'",
                "'varchar(50)', 'jsonb'",
                "'bigint', 'jsonb'",
                "'numeric(10,2)', 'jsonb'"
        })
        @DisplayName("🔴 JSONB 与非 JSONB 的所有互转都被禁止")
        void allJsonbConversions_forbidden(String from, String to) {
            assertThrows(ServiceException.class,
                    () -> ColumnTypeChangeMatrix.assertNotForbidden(from, to, "sys_config", "col"));
        }

        @ParameterizedTest(name = "允许: {0} → {1}")
        @CsvSource({
                "'text',          'character varying(100)'",
                "'varchar(100)',  'text'",
                "'numeric(18,4)', 'character varying(50)'",
                "'smallint',      'bigint'",
                "'integer',       'bigint'",
                "'jsonb',         'jsonb'",
                "'varchar(10)',   'varchar(20)'"
        })
        @DisplayName("清单里标记为安全的组合确实被放行")
        void safeCombinations_allowed(String from, String to) {
            ColumnTypeChangeMatrix.assertNotForbidden(from, to, "sys_config", "col");
        }
    }

    @Nested
    @DisplayName("风险分级")
    class RiskAssessment {

        @Test
        @DisplayName("VARCHAR → TEXT 判为安全")
        void varcharToText_safe() {
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("character varying(50)", "text"));
        }

        @Test
        @DisplayName("🔴 VARCHAR(n) → VARCHAR(m)，m<n 判为截断风险")
        void varcharShrink_truncation() {
            assertEquals(ColumnTypeChangeMatrix.Risk.TRUNCATION,
                    ColumnTypeChangeMatrix.assessRisk("character varying(100)", "varchar(10)"));
        }

        @Test
        @DisplayName("VARCHAR(n) → VARCHAR(m)，m>=n 判为安全")
        void varcharGrow_safe() {
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("varchar(10)", "character varying(100)"));
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("varchar(50)", "varchar(50)"));
        }

        @Test
        @DisplayName("数值类型加宽判为安全，收窄判为风险")
        void numericWidening() {
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("smallint", "bigint"));
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("integer", "numeric(18,4)"));
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("integer", "bigint"));
            assertEquals(ColumnTypeChangeMatrix.Risk.TRUNCATION,
                    ColumnTypeChangeMatrix.assessRisk("bigint", "smallint"));
        }

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({
                // 加宽（总精度增大）
                "'numeric(10,2)',  'numeric(18,4)', SAFE",
                "'numeric(10,2)',  'numeric(10,4)', SAFE",
                "'numeric(10,2)',  'numeric(10,2)', SAFE",
                // 收窄（总精度减小）⇒ 截断风险
                "'numeric(18,4)',  'numeric(10,2)', TRUNCATION",
                "'numeric(10,2)',  'numeric(10,1)', TRUNCATION",
                // 裸 numeric 视为最宽
                "'integer',        'numeric',       SAFE"
        })
        @DisplayName("🔴 numeric(p,s) 按精度比较，而不是按类型名相等（回归用例）")
        void numericPrecisionComparedByPrecision(String from, String to, ColumnTypeChangeMatrix.Risk expected) {
            // 曾经的 bug：isNumericType 只认裸 "numeric"，
            // 导致 integer → numeric(18,4) 掉进默认分支被误判为 TRUNCATION。
            assertEquals(expected, ColumnTypeChangeMatrix.assessRisk(from, to),
                    from + " → " + to + " 的风险等级判断错误");
        }

        @Test
        @DisplayName("JSONB 互转判为 FORBIDDEN")
        void jsonbForbidden() {
            assertEquals(ColumnTypeChangeMatrix.Risk.FORBIDDEN,
                    ColumnTypeChangeMatrix.assessRisk("jsonb", "text"));
            assertEquals(ColumnTypeChangeMatrix.Risk.FORBIDDEN,
                    ColumnTypeChangeMatrix.assessRisk("text", "jsonb"));
        }

        @Test
        @DisplayName("相同类型判为安全（空操作）")
        void sameType_safe() {
            assertEquals(ColumnTypeChangeMatrix.Risk.SAFE,
                    ColumnTypeChangeMatrix.assessRisk("varchar(10)", "character varying(10)"));
        }
    }

    @Nested
    @DisplayName("存量兼容性检查 SQL")
    class LengthCheckSql {

        @Test
        @DisplayName("🔴 检查语句用 length() 而非 char_length 以外的写法，且带 NOT NULL 排除")
        void buildsCorrectSql() {
            String sql = ColumnTypeChangeMatrix.buildLengthCheckSql(
                    "\"sys_config\"", "\"config_value\"", 10);
            assertTrue(sql.contains("count(*)"), sql);
            assertTrue(sql.contains("IS NOT NULL"), "必须排除 NULL，否则 length(NULL) 使 count 语义混乱: " + sql);
            assertTrue(sql.contains("length(\"config_value\") > 10"), sql);
        }
    }

    @Nested
    @DisplayName("默认值字面量校验 —— 防默认值注入")
    class DefaultValueCases {

        @ParameterizedTest(name = "允许: {0}")
        @ValueSource(strings = {"0", "-1", "3.14", "NULL", "null", "true", "FALSE",
                "'abc'", "now()", "current_timestamp", "'2026-01-01 00:00:00'"})
        @DisplayName("合法默认值通过")
        void validDefaults_pass(String literal) {
            org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                    () -> IdentifierValidator.validateDefaultValue(literal));
        }

        @ParameterizedTest(name = "拒绝: {0}")
        @ValueSource(strings = {
                "0); DROP TABLE sys_config; --",
                "0, (SELECT 1)",
                "abc",              // 无引号裸字符串
                "'unbalanced",      // 引号不闭合
                "'it''s ok' || (SELECT 1)", // 拼接注入
                "now(); DROP TABLE x; --"
        })
        @DisplayName("🔴 恶意默认值被拒（这是标识符之外的第二类注入面）")
        void maliciousDefaults_rejected(String literal) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateDefaultValue(literal),
                    "默认值「" + literal + "」必须被拒绝");
        }

        @Test
        @DisplayName("null/空串返回 null（表示不设默认值）")
        void nullMeansNoDefault() {
            org.junit.jupiter.api.Assertions.assertNull(IdentifierValidator.validateDefaultValue(null));
            org.junit.jupiter.api.Assertions.assertNull(IdentifierValidator.validateDefaultValue("  "));
        }

        @Test
        @DisplayName("🔴 转义正确的字符串内含单引号是合法的（'it''s'）")
        void escapedQuotesAllowed() {
            assertEquals("'it''s'", IdentifierValidator.validateDefaultValue("'it''s'"));
        }
    }

    @Nested
    @DisplayName("级联动作与索引条件")
    class ReferentialAndWhereCases {

        @Test
        @DisplayName("合法级联动作通过并归一为大写")
        void referentialActions_normalized() {
            assertEquals("CASCADE", IdentifierValidator.validateReferentialAction("cascade", "ON DELETE"));
            assertEquals("NO ACTION", IdentifierValidator.validateReferentialAction(null, "ON DELETE"));
            assertEquals("SET NULL", IdentifierValidator.validateReferentialAction("set null", "ON UPDATE"));
        }

        @Test
        @DisplayName("🔴 非法级联动作被拒（它会原样拼进 DDL）")
        void illegalReferentialAction_rejected() {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateReferentialAction("CASCADE; DROP TABLE x", "ON DELETE"));
        }

        @Test
        @DisplayName("合法索引条件通过")
        void validWhereCondition() {
            assertEquals("f_status = '1'",
                    IdentifierValidator.validateWhereCondition("f_status = '1'"));
            assertEquals("f_a IS NOT NULL AND f_b > 0",
                    IdentifierValidator.validateWhereCondition("f_a IS NOT NULL AND f_b > 0"));
        }

        @ParameterizedTest(name = "拒绝索引条件: {0}")
        @ValueSource(strings = {
                "f_a = 1; DROP TABLE sys_config",
                "f_a = 1 -- comment",
                "f_a = 1 /* block */",
                "(SELECT 1) = 1",
                "f_a IN (SELECT id FROM sys_user)"})
        @DisplayName("🔴 含分号/注释/子查询的索引条件被拒")
        void dangerousWhereCondition_rejected(String cond) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateWhereCondition(cond),
                    "索引条件「" + cond + "」必须被拒绝");
        }

        @Test
        @DisplayName("空条件返回 null（表示不建 partial index）")
        void blankWhereCondition_isNull() {
            org.junit.jupiter.api.Assertions.assertNull(
                    IdentifierValidator.validateWhereCondition("   "));
        }
    }
}