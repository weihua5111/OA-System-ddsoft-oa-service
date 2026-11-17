package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.PartnerScorecardTrend;
import org.flowengine.partner.domain.enums.PartnerScorecardDimensionEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 记分卡派生口径测试（契约 05 卷 §5.3：等级阈值后端算，与 demo/performance.ts 同套）。
 * 20261116-chenweihua：钉住默认权重、权重合计校验、加权总分精度、等级阈值边界、环比持平阈值。
 */
@Tag("dev")
@Tag("local")
class ScorecardCalcTest {

    @Test
    void 默认权重_五维齐全且合计为1() {
        Map<String, BigDecimal> weights = ScorecardCalc.defaultWeights();
        assertEquals(5, weights.size());
        for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
            assertTrue(weights.containsKey(dim.getCode()), "缺维度 " + dim.getCode());
        }
        assertEquals(0, ScorecardCalc.weightSum(weights).compareTo(BigDecimal.ONE));
        assertNull(ScorecardCalc.validateWeights(weights));
        assertEquals(0, new BigDecimal("0.25").compareTo(weights.get("quality")));
        assertEquals(0, new BigDecimal("0.15").compareTo(weights.get("compliance")));
    }

    @Test
    void 零分缺省_五维全0() {
        Map<String, BigDecimal> scores = ScorecardCalc.zeroScores();
        assertEquals(5, scores.size());
        for (BigDecimal value : scores.values()) {
            assertEquals(0, value.compareTo(BigDecimal.ZERO));
        }
    }

    @Test
    void 权重校验_合计偏离拦截() {
        assertEquals("权重合计必须等于 100%",
                ScorecardCalc.validateWeights(weightsOf("0.25", "0.25", "0.2", "0.15", "0.1")));
        assertEquals("权重合计必须等于 100%", ScorecardCalc.validateWeights(null));
        assertEquals("权重合计必须等于 100%", ScorecardCalc.validateWeights(new LinkedHashMap<>()));
        assertNull(ScorecardCalc.validateWeights(weightsOf("0.3", "0.3", "0.2", "0.1", "0.1")));
    }

    @Test
    void 加权总分_保留一位小数() {
        Map<String, BigDecimal> weights = ScorecardCalc.defaultWeights();
        assertEquals(0, new BigDecimal("90.0").compareTo(
                ScorecardCalc.weightedTotal(scoresOf("90", "90", "90", "90", "90"), weights)));
        // 100×.25 + 80×.25 + 60×.2 + 40×.15 + 20×.15 = 25+20+12+6+3 = 66
        assertEquals(0, new BigDecimal("66.0").compareTo(
                ScorecardCalc.weightedTotal(scoresOf("100", "80", "60", "40", "20"), weights)));
        // 缺失维度按 0
        Map<String, BigDecimal> partial = new LinkedHashMap<>();
        partial.put("quality", new BigDecimal("100"));
        assertEquals(0, new BigDecimal("25.0").compareTo(ScorecardCalc.weightedTotal(partial, weights)));
        assertEquals(0, BigDecimal.ZERO.compareTo(ScorecardCalc.weightedTotal(null, null)));
    }

    @Test
    void 等级阈值_边界分值() {
        assertEquals("A", ScorecardCalc.gradeOf(new BigDecimal("90")));
        assertEquals("B", ScorecardCalc.gradeOf(new BigDecimal("89.9")));
        assertEquals("B", ScorecardCalc.gradeOf(new BigDecimal("80")));
        assertEquals("C", ScorecardCalc.gradeOf(new BigDecimal("79.9")));
        assertEquals("C", ScorecardCalc.gradeOf(new BigDecimal("70")));
        assertEquals("D", ScorecardCalc.gradeOf(new BigDecimal("69.9")));
        assertEquals("D", ScorecardCalc.gradeOf(new BigDecimal("60")));
        assertEquals("E", ScorecardCalc.gradeOf(new BigDecimal("59.9")));
        assertEquals("E", ScorecardCalc.gradeOf(BigDecimal.ZERO));
        assertEquals("E", ScorecardCalc.gradeOf(null));
    }

    @Test
    void 等级文案_发布toast用() {
        assertEquals("A 优秀", ScorecardCalc.gradeLabel("A"));
        assertEquals("B 良好", ScorecardCalc.gradeLabel("B"));
        assertEquals("C 合格", ScorecardCalc.gradeLabel("C"));
        assertEquals("D 待改进", ScorecardCalc.gradeLabel("D"));
        assertEquals("E 不合格", ScorecardCalc.gradeLabel("E"));
    }

    @Test
    void 环比_持平阈值与方向() {
        PartnerScorecardTrend up = ScorecardCalc.trendOf(new BigDecimal("90"), new BigDecimal("88.5"));
        assertEquals("up", up.getDirection());
        assertEquals(0, new BigDecimal("1.5").compareTo(up.getDelta()));

        PartnerScorecardTrend flat = ScorecardCalc.trendOf(new BigDecimal("90"), new BigDecimal("89.5"));
        assertEquals("flat", flat.getDirection());
        assertEquals(0, new BigDecimal("0.5").compareTo(flat.getDelta()));

        // 边界：恰 1 分仍持平
        PartnerScorecardTrend edge = ScorecardCalc.trendOf(new BigDecimal("90"), new BigDecimal("91"));
        assertEquals("flat", edge.getDirection());
        assertEquals(0, new BigDecimal("-1.0").compareTo(edge.getDelta()));

        PartnerScorecardTrend down = ScorecardCalc.trendOf(new BigDecimal("90"), new BigDecimal("91.5"));
        assertEquals("down", down.getDirection());
        assertEquals(0, new BigDecimal("-1.5").compareTo(down.getDelta()));

        PartnerScorecardTrend nullPrev = ScorecardCalc.trendOf(new BigDecimal("90"), null);
        assertEquals("up", nullPrev.getDirection());
        assertEquals(0, new BigDecimal("90.0").compareTo(nullPrev.getDelta()));
    }

    // ==================== 测试辅助 ====================

    private static Map<String, BigDecimal> weightsOf(String... values) {
        return mapOf(values);
    }

    private static Map<String, BigDecimal> scoresOf(String... values) {
        return mapOf(values);
    }

    private static Map<String, BigDecimal> mapOf(String... values) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        PartnerScorecardDimensionEnum[] dims = PartnerScorecardDimensionEnum.values();
        for (int i = 0; i < dims.length; i++) {
            map.put(dims[i].getCode(), values[i] == null ? null : new BigDecimal(values[i]));
        }
        return map;
    }
}
