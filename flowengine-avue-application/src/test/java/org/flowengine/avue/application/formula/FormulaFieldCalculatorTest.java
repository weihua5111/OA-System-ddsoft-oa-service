package org.flowengine.avue.application.formula;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261003-chenweihua：G4 公式字段级联计算器测试（红→绿第二弹）
 * <p>
 * 意图：FormulaEngine 一次只算单个表达式；页面在保存/回显时需要把一组公式字段
 * 按依赖连坐计算（金额依赖单价、数量；净额再依赖金额），并拦截配置层面的死结——
 * 循环引用（A 依赖 B、B 依赖 A）与自引用必须在运行时抛错而不是死循环或栈溢出。
 * 同时保证：只碰配置了公式的字段，其余行数据原样保留（不动现有功能）。
 */
@Tag("dev")
@Tag("local")
class FormulaFieldCalculatorTest {

    @Test
    void calculatesSimpleFormulaInPlace() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("price", num(10));
        row.put("quantity", num(3));
        FormulaFieldCalculator.calculate(row, Map.of("amount", "price * quantity"));
        assertEquals(num(30), row.get("amount"));
    }

    @Test
    void cascadesFormulaReferencingFormulaField() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("price", num(10));
        row.put("quantity", num(3));
        Map<String, String> formulas = new LinkedHashMap<>();
        formulas.put("gross", "price * quantity");
        formulas.put("net", "gross * 0.9");
        FormulaFieldCalculator.calculate(row, formulas);
        assertEquals(num(30), row.get("gross"));
        assertEquals(num(27), row.get("net"));
    }

    @Test
    void detectsCircularReference() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("a", num(1));
        Map<String, String> formulas = new LinkedHashMap<>();
        formulas.put("a", "b + 1");
        formulas.put("b", "a + 1");
        FormulaException ex = assertThrows(FormulaException.class,
                () -> FormulaFieldCalculator.calculate(row, formulas));
        assertTrue(ex.getMessage().contains("循环引用"),
                "循环引用消息应包含原因，实际: " + ex.getMessage());
    }

    @Test
    void detectsSelfReference() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("a", num(1));
        FormulaException ex = assertThrows(FormulaException.class,
                () -> FormulaFieldCalculator.calculate(row, Map.of("a", "a + 1")));
        assertTrue(ex.getMessage().contains("循环引用"),
                "循环引用消息应包含原因，实际: " + ex.getMessage());
    }

    @Test
    void missingDependencyYieldsNullNotException() {
        // 依赖的普通字段缺失：空值传染为 null，不抛异常，前端显示为空
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("quantity", num(3));
        FormulaFieldCalculator.calculate(row, Map.of("amount", "price * quantity"));
        assertNull(row.get("amount"));
    }

    @Test
    void leavesNonFormulaFieldsUntouched() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", "张三");
        row.put("price", num(10));
        FormulaFieldCalculator.calculate(row, Map.of("amount", "price * 2"));
        assertEquals("张三", row.get("name"), "非公式字段不能被改动");
        assertEquals(num(20), row.get("amount"));
    }

    @Test
    void invalidFormulaThrows() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("price", num(10));
        assertThrows(FormulaException.class,
                () -> FormulaFieldCalculator.calculate(row, Map.of("amount", "1 / 0")));
    }

    @Test
    void blankFormulaThrows() {
        // 配置了公式但表达式为空：属于配置错误，必须暴露而不是静默跳过
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("price", num(10));
        assertThrows(FormulaException.class,
                () -> FormulaFieldCalculator.calculate(row, Map.of("amount", "  ")));
    }

    @Test
    void emptyFormulasIsNoOp() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("price", num(10));
        FormulaFieldCalculator.calculate(row, Map.of());
        assertEquals(num(10), row.get("price"));
        assertEquals(1, row.size(), "无公式配置时整行数据不得被改动");
    }

    private static BigDecimal num(int value) {
        return BigDecimal.valueOf(value);
    }
}