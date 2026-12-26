package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class CsaRuleTest {

    @Test
    void lowScoreBelowThreshold() {
        assertTrue(CsaRule.isLowScore(new BigDecimal("3.9")));
        assertTrue(CsaRule.isLowScore(new BigDecimal("3.0")));
        assertFalse(CsaRule.isLowScore(new BigDecimal("4.0")));
        assertFalse(CsaRule.isLowScore(new BigDecimal("5.0")));
        assertFalse(CsaRule.isLowScore(null));
    }

    @Test
    void completionRateComputed() {
        assertEquals(new BigDecimal("75.0"), CsaRule.rate(3, 4));
        assertEquals(new BigDecimal("100.0"), CsaRule.rate(0, 0));
        assertEquals(new BigDecimal("0.0"), CsaRule.rate(0, 4));
    }

    @Test
    void scoreMustBeBetweenOneAndFive() {
        assertDoesNotThrow(() -> CsaRule.assertScoreValid(new BigDecimal("4.5")));
        assertEquals(400, assertThrows(ServiceException.class,
                () -> CsaRule.assertScoreValid(new BigDecimal("0"))).getCode());
        assertEquals(400, assertThrows(ServiceException.class,
                () -> CsaRule.assertScoreValid(new BigDecimal("6"))).getCode());
    }

    @Test
    void questionRequiresTitleAndDimension() {
        CsaQuestion question = new CsaQuestion();
        question.setTitle("测试题面");
        question.setDimension("CA");
        question.setWeight(BigDecimal.ONE);
        assertDoesNotThrow(() -> CsaRule.validateQuestion(question));

        CsaQuestion noTitle = new CsaQuestion();
        noTitle.setDimension("CA");
        noTitle.setWeight(BigDecimal.ONE);
        assertEquals(400, assertThrows(ServiceException.class, () -> CsaRule.validateQuestion(noTitle)).getCode());

        CsaQuestion badWeight = new CsaQuestion();
        badWeight.setTitle("题面");
        badWeight.setDimension("CA");
        badWeight.setWeight(new BigDecimal("12"));
        assertEquals(400, assertThrows(ServiceException.class, () -> CsaRule.validateQuestion(badWeight)).getCode());
    }
}
