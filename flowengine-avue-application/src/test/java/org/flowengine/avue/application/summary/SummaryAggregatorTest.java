package org.flowengine.avue.application.summary;

import org.flowengine.avue.application.formula.FormulaException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 20261003-chenweihua：G4 汇总聚合器测试（红→绿第五弹）
 * <p>
 * 意图：汇总函数（sum/avg/max/min/count）在内存侧把「一列值」收敛为一个展示值。
 * 语义与 FormulaEngine 的聚合保持一致：null 与非数值忽略，全部无效 → null（count 为 0）。
 * 物理列的全量聚合走 SQL（见 AvueDataService），内存聚合仅用于公式列/当前页，
 * 两者共用同一套语义口径，避免页合计与全量合计不一致。
 */
@Tag("dev")
@Tag("local")
class SummaryAggregatorTest {

    @Test
    void sumOfNumbers() {
        assertEquals(num(60), SummaryAggregator.aggregate("sum", list(num(10), num(20), num(30))));
    }

    @Test
    void sumSkipsNullAndText() {
        assertEquals(num(10), SummaryAggregator.aggregate("sum", list(num(10), null, "文本")));
    }

    @Test
    void sumAllInvalidYieldsNull() {
        assertNull(SummaryAggregator.aggregate("sum", Arrays.asList(null, "文本")));
    }

    @Test
    void avgExactDivision() {
        assertEquals(num(15), SummaryAggregator.aggregate("avg", list(num(10), num(20))));
    }

@Test
    void avgNonIntegralRoundsTo8Places() {
        // (10 + 0 + 0) / 3 = 3.33333333，先除不尽再按 8 位 HALF_UP 收敛
        assertEquals(new BigDecimal("3.33333333"), SummaryAggregator.aggregate("avg", list(num(10), num(0), num(0))));
    }

    @Test
    void maxAndMin() {
        assertEquals(num(100), SummaryAggregator.aggregate("max", list(num(5), num(100), num(-3))));
        assertEquals(num(-3), SummaryAggregator.aggregate("min", list(num(5), num(100), num(-3))));
    }

    @Test
    void countNonNullElements() {
        assertEquals(3L, SummaryAggregator.aggregate("count", list(num(1), "文本", num(2), null)));
    }

    @Test
    void countAllNullIsZero() {
        assertEquals(0L, SummaryAggregator.aggregate("count", Arrays.asList(null, null)));
    }

    @Test
    void emptyListYieldsNullForNumericKinds() {
        assertNull(SummaryAggregator.aggregate("sum", List.of()));
        assertNull(SummaryAggregator.aggregate("avg", List.of()));
    }

    @Test
    void unknownFunctionThrows() {
        assertThrows(FormulaException.class,
                () -> SummaryAggregator.aggregate("median", list(num(1), num(2))));
    }

    private static List<Object> list(Object... values) {
        return Arrays.asList(values);
    }

    private static BigDecimal num(int value) {
        return BigDecimal.valueOf(value);
    }
}