package org.flowengine.audit.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class RiskStateRuleTest {

    @Test
    void legalTransitionsPass() {
        assertDoesNotThrow(() -> RiskStateRule.assertTransit("DRAFT", "ASSESSED"));
        assertDoesNotThrow(() -> RiskStateRule.assertTransit("ASSESSED", "ACTIVE"));
        assertDoesNotThrow(() -> RiskStateRule.assertTransit("ASSESSED", "DRAFT"));
        assertDoesNotThrow(() -> RiskStateRule.assertTransit("ACTIVE", "CLOSED"));
        assertDoesNotThrow(() -> RiskStateRule.assertTransit("DRAFT", "CANCELLED"));
    }

    @Test
    void illegalTransitionsRejectedWith409() {
        ServiceException skip = assertThrows(ServiceException.class, () -> RiskStateRule.assertTransit("DRAFT", "ACTIVE"));
        assertEquals(409, skip.getCode());
        ServiceException reopen = assertThrows(ServiceException.class, () -> RiskStateRule.assertTransit("CLOSED", "ACTIVE"));
        assertEquals(409, reopen.getCode());
        ServiceException revive = assertThrows(ServiceException.class, () -> RiskStateRule.assertTransit("CANCELLED", "DRAFT"));
        assertEquals(409, revive.getCode());
    }

    @Test
    void unknownTargetStatusRejectedWith400() {
        ServiceException e = assertThrows(ServiceException.class, () -> RiskStateRule.assertTransit("DRAFT", "UNKNOWN"));
        assertEquals(400, e.getCode());
    }

    @Test
    void finalStatusesHaveNoExit() {
        assertTrue(RiskStateRule.isFinal("CLOSED"));
        assertTrue(RiskStateRule.isFinal("CANCELLED"));
    }
}