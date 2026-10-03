package org.flowengine.avue.application.formula;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261003-chenweihua：G4 公式字段配置解析器测试（红→绿第三弹）
 * <p>
 * 意图：avue 的 option_json.column[] 是纯 JSON 数据，公式配置就挂在列的扩展位上——
 * {@code { prop: "amount", formula: { expression: "price * quantity", materialized: true } }}。
 * 解析器只做映射与校验：无 formula 扩展位的列一律忽略（不与现有配置体系冲突）；
 * 有扩展位但结构非法（缺 prop / 缺 expression / formula 不是对象）必须报错，
 * 让配置错误在上线前暴露，而不是运行时静默不计算。
 */
@Tag("dev")
@Tag("local")
class FormulaColumnParserTest {

    @Test
    void parsesFormulaColumn() {
        List<FormulaColumn> columns = FormulaColumnParser.parse(List.of(
                Map.of("prop", "amount", "label", "金额",
                        "formula", Map.of("expression", "price * quantity", "materialized", true))));
        assertEquals(1, columns.size());
        FormulaColumn column = columns.get(0);
        assertEquals("amount", column.prop());
        assertEquals("price * quantity", column.expression());
        assertTrue(column.materialized());
    }

    @Test
    void materializedDefaultsToFalse() {
        List<FormulaColumn> columns = FormulaColumnParser.parse(List.of(
                Map.of("prop", "amount", "formula", Map.of("expression", "price * quantity"))));
        assertFalse(columns.get(0).materialized());
    }

    @Test
    void columnsWithoutFormulaAreIgnored() {
        List<FormulaColumn> columns = FormulaColumnParser.parse(List.of(
                Map.of("prop", "name", "label", "名称"),
                Map.of("prop", "amount", "formula", Map.of("expression", "price * quantity"))));
        assertEquals(1, columns.size(), "无 formula 扩展位的普通列必须被忽略");
        assertEquals("amount", columns.get(0).prop());
    }

    @Test
    void formulaWithoutExpressionThrows() {
        assertThrows(FormulaException.class, () -> FormulaColumnParser.parse(List.of(
                Map.of("prop", "amount", "formula", Map.of("materialized", true)))));
    }

    @Test
    void formulaWithoutPropThrows() {
        assertThrows(FormulaException.class, () -> FormulaColumnParser.parse(List.of(
                Map.of("formula", Map.of("expression", "price * quantity")))));
    }

    @Test
    void formulaNotAMapThrows() {
        assertThrows(FormulaException.class, () -> FormulaColumnParser.parse(List.of(
                Map.of("prop", "amount", "formula", "price * quantity"))));
    }

    @Test
    void keepsDeclarationOrder() {
        List<FormulaColumn> columns = FormulaColumnParser.parse(List.of(
                Map.of("prop", "b", "formula", Map.of("expression", "1")),
                Map.of("prop", "a", "formula", Map.of("expression", "2"))));
        assertEquals("b", columns.get(0).prop());
        assertEquals("a", columns.get(1).prop());
    }
}