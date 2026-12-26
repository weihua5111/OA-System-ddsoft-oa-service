package org.flowengine.audit.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class SodRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    @Test
    void detectsHolderWithBothSides() {
        Set<String> holder = Set.of("出纳", "付款复核人");
        assertTrue(SodRule.holdsBothSides(holder, "出纳", "付款复核人"));
        assertFalse(SodRule.holdsBothSides(Set.of("出纳"), "出纳", "付款复核人"));
        assertFalse(SodRule.holdsBothSides(holder, null, "付款复核人"));
    }

    @Test
    void waiveRejectedWhenRuleForbids() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> SodRule.assertWaive(false, LocalDate.of(2027, 6, 30), "审计部-王磊", TODAY));
        assertEquals(409, e.getCode());
    }

    @Test
    void waiveRejectedWithoutDeadlineOrApprover() {
        ServiceException noDeadline = assertThrows(ServiceException.class,
                () -> SodRule.assertWaive(true, null, "审计部-王磊", TODAY));
        assertEquals(400, noDeadline.getCode());
        ServiceException noApprover = assertThrows(ServiceException.class,
                () -> SodRule.assertWaive(true, LocalDate.of(2027, 6, 30), "  ", TODAY));
        assertEquals(400, noApprover.getCode());
    }

    @Test
    void waiveRejectedWhenDeadlinePast() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> SodRule.assertWaive(true, LocalDate.of(2026, 12, 10), "审计部-王磊", TODAY));
        assertEquals(422, e.getCode());
    }

    @Test
    void validWaivePasses() {
        assertDoesNotThrow(() -> SodRule.assertWaive(true, LocalDate.of(2027, 6, 30), "审计部-王磊", TODAY));
    }

    @Test
    void onlyOpenOrIgnoredCanBeHandled() {
        assertTrue(SodRule.canHandle("OPEN"));
        assertTrue(SodRule.canHandle("IGNORED"));
        assertFalse(SodRule.canHandle("RESOLVED"));
        assertFalse(SodRule.canHandle("WAIVED"));
    }
}
