package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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
 * {@link IdentifierValidator} 契约测试。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>用例一律用真实表名</b>（{@code sys_config}、{@code fe_frm_fd_1_v1}、
 * {@code fe_frm_physical_table}），不用 {@code foo}/{@code bar} ——
 * 想当然的表名会让人误以为校验通过了，实际上真实世界的表名形态（带前缀、带下划线、
 * 带版本号）才是容易出问题的边界。</p>
 */
@Tag("dev")
class IdentifierValidatorTest {

    @Nested
    @DisplayName("validate —— 通过的合法标识符")
    class ValidCases {

        @Test
        @DisplayName("普通业务表 sys_config 通过")
        void sysConfig_passes() {
            assertEquals("sys_config", IdentifierValidator.validate("sys_config", "表名"));
        }

        @Test
        @DisplayName("下划线开头 _temp 通过（PG 合法标识符）")
        void leadingUnderscore_passes() {
            assertEquals("_temp", IdentifierValidator.validate("_temp", "表名"));
        }

        @Test
        @DisplayName("真实动态表单表 fe_frm_fd_1_v1 通过（形态本身合法，保护是另一层职责）")
        void dynamicFormTableName_isSyntacticallyValid() {
            //🔴 重要区分：IdentifierValidator 只管「语法合不合法」，
            //    不管「该不该改」——后者是 DynamicTableGuard 的职责。
            //    真实动态表名必须能通过这里，否则管理员连改名清理都做不到。
            assertEquals("fe_frm_fd_1_v1", IdentifierValidator.validate("fe_frm_fd_1_v1", "表名"));
        }

        @Test
        @DisplayName("真实元数据表 fe_frm_physical_table 通过")
        void metadataTableName_passes() {
            assertEquals("fe_frm_physical_table",
                    IdentifierValidator.validate("fe_frm_physical_table", "表名"));
        }

        @Test
        @DisplayName("63 字符（PG 硬上限）恰好通过")
        void exactly63Chars_passes() {
            String id = "a".repeat(63);
            assertEquals(id, IdentifierValidator.validate(id, "表名"));
        }

        @Test
        @DisplayName("前后空白被裁剪后通过")
        void surroundingWhitespace_trimmed() {
            assertEquals("sys_config", IdentifierValidator.validate("  sys_config  ", "表名"));
        }
    }

    @Nested
    @DisplayName("validate —— 必须拒绝的非法标识符")
    class InvalidCases {

        @ParameterizedTest(name = "拒绝保留字 {0}")
        @ValueSource(strings = {"select", "table", "order", "group", "user", "index", "grant"})
        @DisplayName("PG 保留字被拒")
        void reservedWords_rejected(String reserved) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validate(reserved, "表名"));
            assertTrue(ex.getMessage().contains("保留字"), "应提示保留字，实际: " + ex.getMessage());
        }

        @ParameterizedTest(name = "拒绝 {0}")
        @ValueSource(strings = {
                "Sys_Config",          // 大写：PG 会折叠成小写导致语义混乱
                "1abc",                // 数字开头
                "a-b",                 // 连字符
                "a b",                 // 空格
                "a;drop table x",      // 注入串
                "sys_config; DROP TABLE users", // 注入串
                "sys_config--",        // 注释
                "表名",                  // 非 ASCII
                "a.b",                 // 含点（schema 限定不该走本方法）
                "",                    // 空串
                "   "                  // 纯空白
        })
        @DisplayName("非法标识符被拒")
        void illegalIdentifiers_rejected(String illegal) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validate(illegal, "表名"),
                    "非法标识符「" + illegal + "」必须被拒绝");
        }

        @Test
        @DisplayName("null 被拒")
        void null_rejected() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validate(null, "列名"));
            assertTrue(ex.getMessage().contains("不能为空"), "实际: " + ex.getMessage());
        }

        @Test
        @DisplayName("🔴 64 字符被拒（PG 会静默截断，表名与预期不符）")
        void over63Chars_rejected() {
            String id = "a".repeat(64);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validate(id, "表名"));
            assertTrue(ex.getMessage().contains("63"), "错误提示应说明 63 上限，实际: " + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("validateExisting —— 历史遗留列名的宽松通道")
    class RelaxedCases {

        @Test
        @DisplayName("🔴 存量保留字列名（如 order）必须放行，否则用户无法清理历史遗留数据")
        void reservedWordExistingColumn_isAllowed() {
            // 这是与 validate 的关键区别：库里已有的 order 列是用引号建的，
            // 清理它时如果被拒绝，用户就被永久困住了。
            assertEquals("order", IdentifierValidator.validateExisting("order", "列名"));
        }

        @Test
        @DisplayName("但格式非法的仍然拒绝（宽松不等于放弃）")
        void illegalFormat_stillRejected() {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateExisting("a-b", "列名"));
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateExisting("", "列名"));
        }
    }

    @Nested
    @DisplayName("quote —— 双引号转义")
    class QuoteCases {

        @Test
        @DisplayName("双引号被翻倍转义")
        void doubleQuoteEscaped() {
            assertEquals("\"a\"\"b\"", IdentifierValidator.quote("a\"b"));
        }

        @Test
        @DisplayName("正常标识符加引号")
        void normalIdentifier() {
            assertEquals("\"sys_config\"", IdentifierValidator.quote("sys_config"));
        }

        @Test
        @DisplayName("null 抛异常而不是返回 \"null\"")
        void null_throws() {
            // 若返回 "\"null\"" 则会静默引用一张叫 null 的表，比报错难查得多
            assertThrows(ServiceException.class, () -> IdentifierValidator.quote(null));
        }
    }

    @Nested
    @DisplayName("validateDataType —— 类型白名单")
    class DataTypeCases {

        @ParameterizedTest(name = "允许类型 {0}")
        @ValueSource(strings = {
                "varchar", "varchar(255)", "numeric(18,2)", "jsonb",
                "text", "timestamp", "bigint", "int", "boolean",
                "date", "double precision", "character varying(64)"})
        @DisplayName("合法类型通过")
        void validTypes_pass(String type) {
            assertDoesNotThrow(() -> IdentifierValidator.validateDataType(type));
        }

        @ParameterizedTest(name = "拒绝类型 {0}")
        @ValueSource(strings = {
                "varchar;drop",                          // 注入
                "varchar(255)); DROP TABLE sys_config; --", // 注入
                "varchar(255",                            // 括号不闭合
                "varchar()",                              // 空精度
                "1varchar",                               // 数字开头
                "varchar(-1)"})                           // 负数
        @DisplayName("非法类型被拒（防类型注入）")
        void illegalTypes_rejected(String type) {
            assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateDataType(type),
                    "非法类型「" + type + "」必须被拒绝");
        }

        @Test
        @DisplayName("🔴 注入串被拒，且不能靠报错信息里回显来『无害』——必须是拒绝而非截断")
        void injectionType_rejectedNotSanitized() {
            String evil = "varchar(10)); DROP TABLE sys_config; --";
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> IdentifierValidator.validateDataType(evil));
            assertTrue(ex.getMessage().contains("非法"), "实际: " + ex.getMessage());
        }

        @Test
        @DisplayName("大小写与空白归一化")
        void normalizedToLowercase() {
            assertEquals("varchar(255)", IdentifierValidator.validateDataType("  VARCHAR(255) "));
            assertEquals("double precision", IdentifierValidator.validateDataType("DOUBLE   PRECISION"));
        }

        @Test
        @DisplayName("空类型被拒")
        void blank_rejected() {
            assertThrows(ServiceException.class, () -> IdentifierValidator.validateDataType(""));
            assertThrows(ServiceException.class, () -> IdentifierValidator.validateDataType(null));
        }
    }

    @Nested
    @DisplayName("isValidFormat —— 批量预筛")
    class FormatCheckCases {

        @Test
        @DisplayName("批量预筛能区分合法与非法，且不抛异常")
        void batchPrefilter() {
            assertTrue(IdentifierValidator.isValidFormat("fe_frm_fd_1_v1"));
            assertTrue(IdentifierValidator.isValidFormat("sys_config"));
            assertFalse(IdentifierValidator.isValidFormat("Sys_Config"));
            assertFalse(IdentifierValidator.isValidFormat("a-b"));
            assertFalse(IdentifierValidator.isValidFormat(null));
        }
    }
}