package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.RiskLevel;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class RiskScoringRuleTest {

    @Test
    void scoreIsLikelihoodTimesImpact() {
        assertEquals(20, RiskScoringRule.score(4, 5));
        assertEquals(1, RiskScoringRule.score(1, 1));
        assertEquals(25, RiskScoringRule.score(5, 5));
    }

    @Test
    void levelFollowsScoreBands() {
        assertEquals(RiskLevel.CRITICAL, RiskScoringRule.level(20));
        assertEquals(RiskLevel.CRITICAL, RiskScoringRule.level(25));
        assertEquals(RiskLevel.HIGH, RiskScoringRule.level(12));
        assertEquals(RiskLevel.HIGH, RiskScoringRule.level(16));
        assertEquals(RiskLevel.MEDIUM, RiskScoringRule.level(6));
        assertEquals(RiskLevel.MEDIUM, RiskScoringRule.level(10));
        assertEquals(RiskLevel.LOW, RiskScoringRule.level(1));
        assertEquals(RiskLevel.LOW, RiskScoringRule.level(5));
    }

    @Test
    void scaleOutOfRangeIsRejectedWith400() {
        ServiceException tooHigh = assertThrows(ServiceException.class, () -> RiskScoringRule.score(6, 3));
        assertEquals(400, tooHigh.getCode());
        ServiceException zero = assertThrows(ServiceException.class, () -> RiskScoringRule.score(0, 3));
        assertEquals(400, zero.getCode());
        ServiceException missing = assertThrows(ServiceException.class, () -> RiskScoringRule.score(null, 3));
        assertEquals(400, missing.getCode());
    }
}