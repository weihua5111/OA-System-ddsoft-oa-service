package org.flowengine.partner.procurement.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 采购域计算支撑契约口径测试（契约 06 卷 §6.3 阈值 + §6.5.2 计算口径，真源 demo/procurement.ts）。
 * 20261117-chenweihua：钉住保证金上限基数（估算价×2%）、容差比较、利息 4 位、加权总分 2 位、
 * 偏离阈值（>0.08 notice / >0.15 warn，边界不触发）、预算四档文案（en-dash）、权重装配。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Tag("dev")
@Tag("local")
class ProcurementCalcTest {

    // ==================== ① 舍入 ====================

    @Test
    void 舍入_null安全与HALF_UP() {
        assertEquals(BigDecimal.ZERO, ProcurementCalc.round2(null));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.round3(null));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.round4(null));
        assertEquals(new BigDecimal("88.46"), ProcurementCalc.round2(new BigDecimal("88.455")));
        assertEquals(new BigDecimal("0.124"), ProcurementCalc.round3(new BigDecimal("0.1235")));
        assertEquals(new BigDecimal("0.0001"), ProcurementCalc.round4(new BigDecimal("0.00005")));
    }

    // ==================== ② 保证金上限与比例 ====================

    @Test
    void 保证金上限_基数为估算价() {
        assertEquals(new BigDecimal("20.00"), ProcurementCalc.depositCapRaw(new BigDecimal("1000")));
        assertEquals(new BigDecimal("19.98"), ProcurementCalc.depositCapDisplay(new BigDecimal("999")));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.depositCapRaw(null));
    }

    @Test
    void 保证金比例_四位与零估算价() {
        assertEquals(new BigDecimal("0.0150"), ProcurementCalc.capRatio(new BigDecimal("15"), new BigDecimal("1000")));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.capRatio(new BigDecimal("15"), BigDecimal.ZERO));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.capRatio(null, new BigDecimal("1000")));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.capRatio(new BigDecimal("15"), null));
    }

    @Test
    void 退还利息_四位() {
        assertEquals(new BigDecimal("0.0500"), ProcurementCalc.interest(new BigDecimal("100")));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.interest(null));
    }

    // ==================== ③ 评分总分与偏离 ====================

    @Test
    void 加权总分_综合办法() {
        Map<String, BigDecimal> weights = ProcurementCalc.weightsOf("comprehensive");
        BigDecimal total = ProcurementCalc.scoreTotal(new BigDecimal("80"), new BigDecimal("90"),
                new BigDecimal("70"), new BigDecimal("60"), weights);
        assertEquals(new BigDecimal("80.00"), total, "80×0.4+90×0.35+70×0.15+60×0.1=80");
    }

    @Test
    void 加权总分_null分项按零() {
        Map<String, BigDecimal> weights = ProcurementCalc.weightsOf("lowest_price");
        assertEquals(new BigDecimal("80.00"), ProcurementCalc.scoreTotal(new BigDecimal("80"), null, null, null, weights));
        assertEquals(new BigDecimal("0.00"), ProcurementCalc.scoreTotal(null, null, null, null, null));
    }

    @Test
    void 偏离原始值_六位精度() {
        assertEquals(new BigDecimal("0.125000"), ProcurementCalc.deviationRaw(new BigDecimal("90"), new BigDecimal("80")));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.deviationRaw(new BigDecimal("90"), BigDecimal.ZERO));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.deviationRaw(null, new BigDecimal("80")));
    }

    @Test
    void 偏离等级_边界不触发() {
        assertEquals("warn", ProcurementCalc.deviationLevel(new BigDecimal("0.16")));
        assertEquals("notice", ProcurementCalc.deviationLevel(new BigDecimal("0.15")), "恰 0.15 不 warn");
        assertEquals("notice", ProcurementCalc.deviationLevel(new BigDecimal("0.09")));
        assertNull(ProcurementCalc.deviationLevel(new BigDecimal("0.08")), "恰 0.08 不 notice");
        assertNull(ProcurementCalc.deviationLevel(new BigDecimal("0.01")));
        assertNull(ProcurementCalc.deviationLevel(null));
    }

    // ==================== ④ 预算区间提示 ====================

    @Test
    void 预算提示_四档边界() {
        assertEquals("1000 万元以上", ProcurementCalc.budgetHint(new BigDecimal("1000")));
        assertEquals("300–1000 万元", ProcurementCalc.budgetHint(new BigDecimal("999.99")));
        assertEquals("300–1000 万元", ProcurementCalc.budgetHint(new BigDecimal("300")));
        assertEquals("100–300 万元", ProcurementCalc.budgetHint(new BigDecimal("299")));
        assertEquals("100–300 万元", ProcurementCalc.budgetHint(new BigDecimal("100")));
        assertEquals("100 万元以下", ProcurementCalc.budgetHint(new BigDecimal("99")));
        assertEquals("100 万元以下", ProcurementCalc.budgetHint(null));
    }

    // ==================== ⑤ 权重装配 ====================

    @Test
    void 权重_三办法合计为一() {
        Map<String, BigDecimal> comprehensive = ProcurementCalc.weightsOf("comprehensive");
        assertEquals(new BigDecimal("0.4"), comprehensive.get("price"));
        assertEquals(new BigDecimal("0.35"), comprehensive.get("tech"));
        assertEquals(new BigDecimal("0.15"), comprehensive.get("commercial"));
        assertEquals(new BigDecimal("0.1"), comprehensive.get("delivery"));

        Map<String, BigDecimal> evaluated = ProcurementCalc.weightsOf("evaluated_lowest");
        assertEquals(new BigDecimal("0.6"), evaluated.get("price"));
        assertEquals(new BigDecimal("0.2"), evaluated.get("tech"));

        Map<String, BigDecimal> lowest = ProcurementCalc.weightsOf("lowest_price");
        assertEquals(BigDecimal.ONE, lowest.get("price"));
        assertEquals(BigDecimal.ZERO, lowest.get("tech"));

        Map<String, BigDecimal> fallback = ProcurementCalc.weightsOf("unknown_method");
        assertEquals(BigDecimal.ONE, fallback.get("price"), "未知办法回落最低价法");
        assertEquals(BigDecimal.ZERO, ProcurementCalc.weightOf(null, "price"));
        assertEquals(BigDecimal.ZERO, ProcurementCalc.weightOf(comprehensive, "missing"));
    }
}