package org.flowengine.audit.domain.rule;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class ExternalAccessRuleTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 12, 0, 0);

    @Test
    void activeRequiresStatusActiveAndNotExpired() {
        assertTrue(ExternalAccessRule.isActive("ACTIVE", LocalDateTime.of(2027, 6, 30, 18, 0, 0), NOW));
        assertFalse(ExternalAccessRule.isActive("EXPIRED", LocalDateTime.of(2027, 6, 30, 18, 0, 0), NOW));
        assertFalse(ExternalAccessRule.isActive("REVOKED", LocalDateTime.of(2027, 6, 30, 18, 0, 0), NOW));
        assertFalse(ExternalAccessRule.isActive("ACTIVE", LocalDateTime.of(2026, 11, 30, 18, 0, 0), NOW));
        assertFalse(ExternalAccessRule.isActive("ACTIVE", null, NOW));
    }

    @Test
    void scopeMustBeWithinGrantedList() {
        List<String> granted = List.of("finance", "procurement");
        assertTrue(ExternalAccessRule.scopeAllowed(granted, "finance"));
        assertFalse(ExternalAccessRule.scopeAllowed(granted, "sales"));
        assertFalse(ExternalAccessRule.scopeAllowed(List.of(), "finance"));
        assertFalse(ExternalAccessRule.scopeAllowed(granted, null));
        assertFalse(ExternalAccessRule.scopeAllowed(granted, "  "));
    }
}
