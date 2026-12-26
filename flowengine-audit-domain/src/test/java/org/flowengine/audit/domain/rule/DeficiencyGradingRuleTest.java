package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.DeficiencyLevel;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class DeficiencyGradingRuleTest {

    @Test
    void amountBandFollowsAmountThresholds() {
        assertEquals(1, DeficiencyGradingRule.amountBand(new BigDecimal("50000")));
        assertEquals(1, DeficiencyGradingRule.amountBand(new BigDecimal("100000")));
        assertEquals(2, DeficiencyGradingRule.amountBand(new BigDecimal("320000")));
        assertEquals(2, DeficiencyGradingRule.amountBand(new BigDecimal("1000000")));
        assertEquals(3, DeficiencyGradingRule.amountBand(new BigDecimal("1200000")));
    }

    @Test
    void gradeCombinesBandNatureLikelihood() {
        // 120 万：金额档 3*3=9，性质 5，可能性 4 => 18，重大
        DeficiencyGradeResult major = DeficiencyGradingRule.grade(new BigDecimal("1200000"), 5, 4);
        assertEquals(3, major.amountBand());
        assertEquals(9, major.amountScore());
        assertEquals(18, major.totalScore());
        assertEquals(DeficiencyLevel.MAJOR.getCode(), major.levelCode());
        assertEquals("R-DEF-001", major.ruleCode());

        // 32 万：档 2*3=6，性质 3，可能性 3 => 12，重要
        DeficiencyGradeResult important = DeficiencyGradingRule.grade(new BigDecimal("320000"), 3, 3);
        assertEquals(12, important.totalScore());
        assertEquals(DeficiencyLevel.IMPORTANT.getCode(), important.levelCode());

        // 5 万：档 1*3=3，性质 2，可能性 2 => 7，一般
        DeficiencyGradeResult general = DeficiencyGradingRule.grade(new BigDecimal("50000"), 2, 2);
        assertEquals(7, general.totalScore());
        assertEquals(DeficiencyLevel.GENERAL.getCode(), general.levelCode());
    }

    @Test
    void levelBandEdgesAreCorrect() {
        assertEquals(DeficiencyLevel.MAJOR, DeficiencyGradingRule.levelOf(14));
        assertEquals(DeficiencyLevel.IMPORTANT, DeficiencyGradingRule.levelOf(13));
        assertEquals(DeficiencyLevel.IMPORTANT, DeficiencyGradingRule.levelOf(9));
        assertEquals(DeficiencyLevel.GENERAL, DeficiencyGradingRule.levelOf(8));
        assertEquals(DeficiencyLevel.GENERAL, DeficiencyGradingRule.levelOf(1));
    }

    @Test
    void scaleOutOfRangeIsRejectedWith400() {
        ServiceException high = assertThrows(ServiceException.class,
                () -> DeficiencyGradingRule.grade(new BigDecimal("1"), 6, 3));
        assertEquals(400, high.getCode());
        ServiceException zero = assertThrows(ServiceException.class,
                () -> DeficiencyGradingRule.grade(new BigDecimal("1"), 0, 3));
        assertEquals(400, zero.getCode());
        ServiceException missing = assertThrows(ServiceException.class,
                () -> DeficiencyGradingRule.grade(new BigDecimal("1"), null, 3));
        assertEquals(400, missing.getCode());
    }
}
