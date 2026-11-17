package org.flowengine.hr.application.talent.support;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 20261117-chenweihua：B3-T5 perfCoefficientOf 等级→系数表钉死（talent-effects.ts L172/175 逐字）：
 * S1.2/A1.1/B1.0/C0.9/D0.8，未知等级（含 null/空串/小写）兜底 1.0（不奖不罚，暴露配置缺口）。
 * 改映射表或兜底值本用例必红。
 */
@Tag("dev")
class TalentRulesPerfCoefficientTest {

    @Test
    void 系数表_S到D逐字() {
        assertEquals(new BigDecimal("1.2"), TalentRules.perfCoefficientOf("S"));
        assertEquals(new BigDecimal("1.1"), TalentRules.perfCoefficientOf("A"));
        assertEquals(BigDecimal.ONE, TalentRules.perfCoefficientOf("B"));
        assertEquals(new BigDecimal("0.9"), TalentRules.perfCoefficientOf("C"));
        assertEquals(new BigDecimal("0.8"), TalentRules.perfCoefficientOf("D"));
    }

    @Test
    void 未知等级_兜底1不臆造系数() {
        assertEquals(BigDecimal.ONE, TalentRules.perfCoefficientOf("E"));
        assertEquals(BigDecimal.ONE, TalentRules.perfCoefficientOf(""));
        assertEquals(BigDecimal.ONE, TalentRules.perfCoefficientOf("s"), "大小写敏感，小写不命中表");
        assertEquals(BigDecimal.ONE, TalentRules.perfCoefficientOf(null), "null 等级兜底 1.0 不抛 NPE");
    }
}