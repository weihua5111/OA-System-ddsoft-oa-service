package org.flowengine.avue.application.summary;

import org.flowengine.avue.application.formula.FormulaException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 20261003-chenweihua：G4 汇总列配置解析器测试（红→绿第四弹）
 * <p>
 * 意图：表格列汇总配置同样挂在 avue 列扩展位——
 * {@code { prop: "amount", summary: "sum" }}。解析器只认聚合白名单
 * sum/avg/count/max/min：无 summary 扩展位的列忽略；不在白名单的值抛错，
 * 防止配置笔误（如 "Sum" vs "sum"、输入法全角）造成汇总静默缺失。
 */
@Tag("dev")
@Tag("local")
class SummaryConfigParserTest {

    @Test
    void parsesSummaryColumn() {
        List<SummaryColumn> columns = SummaryConfigParser.parse(List.of(
                Map.of("prop", "amount", "summary", "sum")));
        assertEquals(1, columns.size());
        assertEquals("amount", columns.get(0).prop());
        assertEquals("sum", columns.get(0).func());
    }

    @Test
    void columnsWithoutSummaryAreIgnored() {
        List<SummaryColumn> columns = SummaryConfigParser.parse(List.of(
                Map.of("prop", "name", "label", "名称"),
                Map.of("prop", "amount", "summary", "avg")));
        assertEquals(1, columns.size());
        assertEquals("amount", columns.get(0).prop());
    }

    @Test
    void acceptsAllAggregateKinds() {
        List<SummaryColumn> columns = SummaryConfigParser.parse(List.of(
                Map.of("prop", "a", "summary", "sum"),
                Map.of("prop", "b", "summary", "avg"),
                Map.of("prop", "c", "summary", "count"),
                Map.of("prop", "d", "summary", "max"),
                Map.of("prop", "e", "summary", "min")));
        assertEquals(5, columns.size());
    }

    @Test
    void unknownSummaryKindThrows() {
        assertThrows(FormulaException.class, () -> SummaryConfigParser.parse(List.of(
                Map.of("prop", "amount", "summary", "Sum"))));
    }

    @Test
    void nullColumnsIsEmpty() {
        assertEquals(0, SummaryConfigParser.parse(null).size());
    }
}