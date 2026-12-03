package org.flowengine.common.core.utils;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Excel 公式注入防护契约测试。
 * 锁定危险前缀被中和、正常文本不被误伤。
 */
@Tag("local")
@Tag("dev")
@Tag("ci")
class ExcelFormulaGuardTest {

    @Test
    void shouldNeutralizeDangerousPrefixes() {
        assertEquals("'=1+1", ExcelFormulaGuard.safe("=1+1"));
        assertEquals("'+cmd", ExcelFormulaGuard.safe("+cmd"));
        assertEquals("'-2", ExcelFormulaGuard.safe("-2"));
        assertEquals("'@SUM(A1)", ExcelFormulaGuard.safe("@SUM(A1)"));
        assertEquals("'\t=1", ExcelFormulaGuard.safe("\t=1"));
        assertEquals("'\r=1", ExcelFormulaGuard.safe("\r=1"));
    }

    @Test
    void shouldKeepSafeTextUnchanged() {
        assertEquals("张三", ExcelFormulaGuard.safe("张三"));
        assertEquals("2026-12-03", ExcelFormulaGuard.safe("2026-12-03"));
        assertEquals("hello world", ExcelFormulaGuard.safe("hello world"));
        assertEquals("", ExcelFormulaGuard.safe(""));
    }

    @Test
    void shouldHandleNullAndObjectOverload() {
        assertNull(ExcelFormulaGuard.safe((String) null));
        assertNull(ExcelFormulaGuard.safe((Object) null));
        assertEquals("'=1+1", ExcelFormulaGuard.safe((Object) "=1+1"));
        assertEquals("123", ExcelFormulaGuard.safe((Object) 123));
    }

    @Test
    void safeIfStringShouldOnlyTouchStrings() {
        assertEquals("'=1+1", ExcelFormulaGuard.safeIfString("=1+1"));
        assertEquals("张三", ExcelFormulaGuard.safeIfString("张三"));
        assertEquals(123, ExcelFormulaGuard.safeIfString(123));
        assertNull(ExcelFormulaGuard.safeIfString(null));
    }
}
