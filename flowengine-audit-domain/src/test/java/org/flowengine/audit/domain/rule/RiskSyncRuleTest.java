package org.flowengine.audit.domain.rule;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class RiskSyncRuleTest {

    @Test
    void alreadySyncedWhenRiskIdPresent() {
        assertTrue(RiskSyncRule.alreadySynced("risk-001"));
    }

    @Test
    void notSyncedWhenRiskIdBlank() {
        assertFalse(RiskSyncRule.alreadySynced(null));
        assertFalse(RiskSyncRule.alreadySynced(""));
        assertFalse(RiskSyncRule.alreadySynced("   "));
    }
}
