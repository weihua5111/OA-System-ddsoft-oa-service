package org.flowengine.workflow.application.workflow.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FormulaEvaluator 只做四则运算，不接受任何可执行语法。
 * 断言分两类：能算的对、像代码的一律原样吐回。
 */
@Tag("dev")
@Tag("local")
class FormulaEvaluatorTest {

    private static BigDecimal num(Object value) {
        return (BigDecimal) value;
    }

    @Test
    void shouldEvaluateArithmetic() {
        assertEquals(0, num(FormulaEvaluator.eval("1+1")).compareTo(BigDecimal.valueOf(2)));
        assertEquals(0, num(FormulaEvaluator.eval(" (1 + 2) * 3 ")).compareTo(BigDecimal.valueOf(9)));
        assertEquals(0, num(FormulaEvaluator.eval("10 - 2 * 3")).compareTo(BigDecimal.valueOf(4)));
        assertEquals(0, num(FormulaEvaluator.eval("7 % 4")).compareTo(BigDecimal.valueOf(3)));
        assertEquals(0, num(FormulaEvaluator.eval("-2 + 5")).compareTo(BigDecimal.valueOf(3)));
        assertEquals(0, num(FormulaEvaluator.eval("1.5 * 2")).compareTo(BigDecimal.valueOf(3)));
    }

    @Test
    void shouldKeepDecimalPrecision() {
        assertEquals(0, num(FormulaEvaluator.eval("0.1 + 0.2")).compareTo(new BigDecimal("0.3")));
        assertEquals("0.3", FormulaEvaluator.eval("0.1 + 0.2").toString());
    }

    @Test
    void shouldNotCarryExponentNotation() {
        // 100 去掉尾零后不能变成 1E+2
        assertEquals("100", FormulaEvaluator.eval("50 + 50").toString());
    }

    @Test
    void shouldReturnNullForBlank() {
        assertNull(FormulaEvaluator.eval(null));
        assertNull(FormulaEvaluator.eval(""));
        assertNull(FormulaEvaluator.eval("   "));
    }

    @Test
    void shouldRejectScriptPayloads() {
        String[] payloads = {
                "constructor.constructor(\"return process\")()",
                "this[\"constructor\"][\"constructor\"](\"return this.process\")()",
                "(function(){return process})()",
                "Java.type(\"java.lang.Runtime\")",
                "java.lang.Runtime.getRuntime().exec(\"id\")",
                "process.mainModule.require(\"child_process\")",
                "1+1;process.exit()",
                "new Function('return 1')()",
                "1e3"
        };
        for (String payload : payloads) {
            assertSame(payload, FormulaEvaluator.eval(payload), "危险表达式必须原样返回: " + payload);
            assertFalse(FormulaEvaluator.isComputable(payload), "isComputable 应为 false: " + payload);
        }
    }

    @Test
    void shouldRejectMalformedExpressions() {
        assertSame("1+", FormulaEvaluator.eval("1+"));
        assertSame("(1+2", FormulaEvaluator.eval("(1+2"));
        assertSame("1/0", FormulaEvaluator.eval("1/0"));
        assertSame("1.2.3", FormulaEvaluator.eval("1.2.3"));
    }

    @Test
    void isComputableShouldMatchEvaluation() {
        assertTrue(FormulaEvaluator.isComputable("(1 + 2) / 4"));
        assertFalse(FormulaEvaluator.isComputable("a + b"));
    }

    @Test
    void evalSafeShouldFallBack() {
        assertEquals("fallback", FormulaEvaluator.evalSafe("1+", "fallback"));
        assertEquals("7", FormulaEvaluator.evalSafe("3 + 4", "fallback").toString());
    }
}
