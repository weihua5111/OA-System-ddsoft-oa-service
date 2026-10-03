package org.flowengine.avue.application.formula;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * 20261003-chenweihua：G4 计算公式表达式引擎测试（红→绿第一弹）
 * <p>
 * 意图：引擎是纯函数（入参决定出参、零副作用），所有边界必须一次钉死：
 * 1. 优先级与括号：先乘除后加减、括号优先、嵌套括号；
 * 2. 字段引用：上下文缺字段 / 值为 null 时空值传染，不抛异常；
 * 3. 除零与非法表达式：一律抛 FormulaException，消息能定位问题；
 * 4. 聚合函数：sum/avg/max/min/count 对子表单列（JSONB 数组）行级汇总；
 * 5. 精度：全程 BigDecimal，小数运算不产生浮点误差。
 */
@Tag("dev")
@Tag("local")
class FormulaEngineTest {

    // ===================== 四则运算与优先级 =====================

    @Test
    void addTwoNumbers() {
        assertEquals(num(3), FormulaEngine.evaluate("1 + 2", Map.of()));
    }

    @Test
    void multiplyPrecedesAdd() {
        // 1 + 2 * 3 = 7，先乘后加
        assertEquals(num(7), FormulaEngine.evaluate("1 + 2 * 3", Map.of()));
    }

    @Test
    void parenthesesOverridePrecedence() {
        assertEquals(num(9), FormulaEngine.evaluate("(1 + 2) * 3", Map.of()));
    }

    @Test
    void nestedParentheses() {
        // ((1 + 2) * 3) / 2 + 0.5 = 9 / 2 + 0.5 = 5
        assertEquals(num(5), FormulaEngine.evaluate("((1 + 2) * 3) / 2 + 0.5", Map.of()));
    }

    @Test
    void divisionByDecimal() {
        assertEquals(num("3.33333333"), FormulaEngine.evaluate("10 / 3", Map.of()));
    }

    @Test
    void unaryMinus() {
        assertEquals(num(-5), FormulaEngine.evaluate("-5", Map.of()));
        assertEquals(num(3), FormulaEngine.evaluate("-1 + 4", Map.of()));
        assertEquals(num(-6), FormulaEngine.evaluate("-(1 + 2) * 2", Map.of()));
    }

    @Test
    void decimalPrecisionKeptByBigDecimal() {
        // 0.1 + 0.2 用 double 会是 0.30000000000000004，BigDecimal 必须给 0.3
        assertEquals(num("0.3"), FormulaEngine.evaluate("0.1 + 0.2", Map.of()));
    }

    // ===================== 字段引用 =====================

    @Test
    void referenceFieldFromContext() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("price", num(10));
        ctx.put("quantity", num(3));
        assertEquals(num(30), FormulaEngine.evaluate("price * quantity", ctx));
    }

    @Test
    void referenceStringNumberField() {
        // 前端 inputNumber 可能传字符串 "8"，必须能参与运算
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("price", "12.5");
        ctx.put("quantity", "2");
        assertEquals(num("25"), FormulaEngine.evaluate("price * quantity", ctx));
    }

    @Test
    void missingFieldYieldsNull() {
        assertNull(FormulaEngine.evaluate("nonexistent + 1", Map.of()));
    }

    @Test
    void nullFieldInfectsArithmetic() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("a", null);
        ctx.put("b", num(2));
        // 任一操作数为 null → 结果为 null（前端显示空，不误算）
        assertNull(FormulaEngine.evaluate("a + b", ctx));
        assertNull(FormulaEngine.evaluate("b / a", ctx));
    }

    @Test
    void nonNumericFieldInfectsArithmetic() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("name", "张三");
        assertNull(FormulaEngine.evaluate("name * 2", ctx));
    }

    // ===================== 除零保护 =====================

    @Test
    void divideByZeroThrows() {
        FormulaException ex = assertThrows(FormulaException.class,
                () -> FormulaEngine.evaluate("1 / 0", Map.of()));
        assertTrue(ex.getMessage().contains("除零"),
                "除零错误消息应包含原因，实际: " + ex.getMessage());
    }

    @Test
    void divideByZeroExpressionInFunctionAlsoThrows() {
        assertThrows(FormulaException.class,
                () -> FormulaEngine.evaluate("sum(1, 2) / (3 - 3)", Map.of()));
    }

    // ===================== 非法表达式 =====================

    @Test
    void illegalTokenThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("1 @ 2", Map.of()));
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("price # 2", Map.of()));
    }

    @Test
    void danglingOperatorThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("1 +", Map.of()));
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("* 3", Map.of()));
    }

    @Test
    void unbalancedParenthesisThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("(1 + 2", Map.of()));
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("1 + 2)", Map.of()));
    }

    @Test
    void adjacentTokensThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("1 2", Map.of()));
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("1 (2)", Map.of()));
    }

    @Test
    void unknownFunctionThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("foo(1)", Map.of()));
    }

    @Test
    void nullOrBlankExpressionThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate(null, Map.of()));
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("   ", Map.of()));
    }

    @Test
    void illegalNumberTokenThrows() {
        assertThrows(FormulaException.class, () -> FormulaEngine.evaluate("1.2.3", Map.of()));
    }

    // ===================== 聚合函数 =====================

    @Test
    void sumWithMultipleArguments() {
        assertEquals(num(6), FormulaEngine.evaluate("sum(1, 2, 3)", Map.of()));
    }

    @Test
    void sumIgnoreNullAndNonNumeric() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("a", num(1));
        ctx.put("b", null);
        ctx.put("c", "文本");
        // 1 + 忽略 null + 忽略文本 = 1
        assertEquals(num(1), FormulaEngine.evaluate("sum(a, b, c)", ctx));
    }

    @Test
    void sumOverChildTableColumn() {
        // 子表单列：detail 是 JSONB 数组，detail.amount 取所有行的 amount
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(
                Map.of("amount", num(10)),
                Map.of("amount", num(20)),
                map("amount", null)));
        assertEquals(num(30), FormulaEngine.evaluate("sum(detail.amount)", ctx));
    }

    @Test
    void sumAllNullReturnsNull() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(map("amount", null)));
        assertNull(FormulaEngine.evaluate("sum(detail.amount)", ctx));
    }

    @Test
    void avgOverChildTableColumn() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(
                Map.of("amount", num(10)),
                Map.of("amount", num(30))));
        assertEquals(num(20), FormulaEngine.evaluate("avg(detail.amount)", ctx));
    }

    @Test
    void avgIgnoresNullElements() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(
                Map.of("amount", num(10)),
                map("amount", null),
                Map.of("amount", num(20))));
        // 两个有效值取平均，缺值行不参与
        assertEquals(num(15), FormulaEngine.evaluate("avg(detail.amount)", ctx));
    }

    @Test
    void maxAndMinOverChildTableColumn() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(
                Map.of("amount", num(5)),
                Map.of("amount", num(100)),
                Map.of("amount", num(-3))));
        assertEquals(num(100), FormulaEngine.evaluate("max(detail.amount)", ctx));
        assertEquals(num(-3), FormulaEngine.evaluate("min(detail.amount)", ctx));
    }

    @Test
    void countChildRows() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(map("amount", num(1)), map("amount", num(2))));
        assertEquals(2L, FormulaEngine.evaluate("count(detail)", ctx));
    }

    @Test
    void countSkipsNullElements() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(Map.of("amount", num(1)), map("amount", null)));
        assertEquals(1L, FormulaEngine.evaluate("count(detail.amount)", ctx));
    }

    @Test
    void countScalarNonNull() {
        assertEquals(1L, FormulaEngine.evaluate("count(1)", Map.of()));
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("x", null);
        assertEquals(0L, FormulaEngine.evaluate("count(x)", ctx));
    }

@Test
    void functionNamesCaseInsensitive() {
        assertEquals(num(3), FormulaEngine.evaluate("SUM(1, 2)", Map.of()));
        assertEquals(num(2), FormulaEngine.evaluate("Avg(1, 2, 3)", Map.of()));
    }

    /**
     * P1-3/P2-4 回归：AST 解析缓存命中（同一表达式两次求值结果必须一致），
     * 同时验证缓存不改变纯函数语义（入参决定出参）。
     */
    @Test
    void astCacheRepeatEvaluationConsistent() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(
                Map.of("price", num(12), "quantity", num(5)),
                Map.of("price", num(8), "quantity", num(10))));
        String expr = "sum(detail.price * detail.quantity) + 6 / 3";
        // 首次求值（可能触发解析入缓存）12*5 + 8*10 + 6/3 = 60 + 80 + 2 = 142
        assertEquals(num(142), FormulaEngine.evaluate(expr, ctx));
        // 再次求值（缓存命中路径）结果必须一致
        assertEquals(num(142), FormulaEngine.evaluate(expr, ctx));
        // 不同上下文、同一表达式也不受缓存影响
        Map<String, Object> ctx2 = new LinkedHashMap<>();
        ctx2.put("detail", List.of(Map.of("price", num(1), "quantity", num(2))));
        assertEquals(num(4), FormulaEngine.evaluate(expr, ctx2));
    }

    @Test
    void sumAndArithmeticCompose() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("detail", List.of(
                Map.of("price", num(2), "quantity", num(3)),
                Map.of("price", num(5), "quantity", num(4))));
        // 先按行求小计再聚合：2*3 + 5*4 = 26
        assertEquals(num(26), FormulaEngine.evaluate("sum(detail.price * detail.quantity)", ctx));
    }

    // ===================== 类型与结果形态 =====================

    @Test
    void integerResultIsBigDecimal() {
        Object value = FormulaEngine.evaluate("1 + 2", Map.of());
        assertInstanceOf(BigDecimal.class, value);
        assertEquals(num(3), value);
    }

    @Test
    void nullResultAllowed() {
        // 整个表达式结果允许为 null（缺失字段场景），不抛异常
        assertNull(FormulaEngine.evaluate("a * b", Map.of()));
    }


    /** 构造允许 null 值的字段上下文（Map.of 拒绝 null） */
    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new java.util.HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static BigDecimal num(String value) {
        return new BigDecimal(value);
    }

    private static BigDecimal num(int value) {
        return BigDecimal.valueOf(value);
    }
}