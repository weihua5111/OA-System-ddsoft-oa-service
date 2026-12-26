package org.flowengine.audit.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class StdTreeRuleTest {

    @Test
    void validLevelsPass() {
        assertDoesNotThrow(() -> StdTreeRule.assertLevel(1));
        assertDoesNotThrow(() -> StdTreeRule.assertLevel(StdTreeRule.MAX_LEVEL));
    }

    @Test
    void levelBeyondMaxRejectedWith422() {
        ServiceException e = assertThrows(ServiceException.class, () -> StdTreeRule.assertLevel(5));
        assertEquals(422, e.getCode());
    }

    @Test
    void cycleRejectedWhenTargetIsDescendant() {
        String nodePath = "/node-a";
        String descendantPath = "/node-a/node-b";
        ServiceException e = assertThrows(ServiceException.class,
                () -> StdTreeRule.assertNoCycle(nodePath, descendantPath));
        assertEquals(409, e.getCode());
    }

    @Test
    void noCycleWhenTargetIsSibling() {
        assertDoesNotThrow(() -> StdTreeRule.assertNoCycle("/node-a", "/node-b"));
    }

    @Test
    void moveWithinMaxLevelPasses() {
        assertDoesNotThrow(() -> StdTreeRule.assertMoveFeasible(0, 3));
    }

    @Test
    void moveExceedingMaxLevelRejectedWith422() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> StdTreeRule.assertMoveFeasible(1, 3));
        assertEquals(422, e.getCode());
    }
}
