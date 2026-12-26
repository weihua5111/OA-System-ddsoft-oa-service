package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.enums.PolicyStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class PolicyRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    @Test
    void expiredDateIsRecognized() {
        assertTrue(PolicyRule.isExpired(LocalDate.of(2026, 11, 30), TODAY));
        assertFalse(PolicyRule.isExpired(LocalDate.of(2027, 1, 15), TODAY));
        assertFalse(PolicyRule.isExpired(null, TODAY));
    }

    @Test
    void expiringWithinThirtyDays() {
        assertTrue(PolicyRule.isExpiringWithin(LocalDate.of(2027, 1, 15), TODAY, PolicyRule.REMIND_DAYS));
        assertTrue(PolicyRule.isExpiringWithin(LocalDate.of(2027, 1, 20), TODAY, PolicyRule.REMIND_DAYS));
        assertTrue(PolicyRule.isExpiringWithin(TODAY, TODAY, PolicyRule.REMIND_DAYS));
        assertFalse(PolicyRule.isExpiringWithin(LocalDate.of(2027, 3, 31), TODAY, PolicyRule.REMIND_DAYS));
        assertFalse(PolicyRule.isExpiringWithin(LocalDate.of(2026, 12, 10), TODAY, PolicyRule.REMIND_DAYS));
    }

    @Test
    void reminderOnlyForEffectiveExpiringPolicy() {
        PolicyDoc expiring = policy(PolicyStatus.EFFECTIVE.getCode(), LocalDate.of(2027, 1, 15));
        PolicyDoc expired = policy(PolicyStatus.EFFECTIVE.getCode(), LocalDate.of(2026, 12, 10));
        PolicyDoc future = policy(PolicyStatus.EFFECTIVE.getCode(), LocalDate.of(2027, 12, 31));
        PolicyDoc abolished = policy(PolicyStatus.ABOLISHED.getCode(), LocalDate.of(2027, 1, 15));

        assertTrue(PolicyRule.needsReminder(expiring, TODAY, PolicyRule.REMIND_DAYS));
        assertTrue(PolicyRule.needsReminder(expired, TODAY, PolicyRule.REMIND_DAYS));
        assertFalse(PolicyRule.needsReminder(future, TODAY, PolicyRule.REMIND_DAYS));
        assertFalse(PolicyRule.needsReminder(abolished, TODAY, PolicyRule.REMIND_DAYS));
    }

    private PolicyDoc policy(String status, LocalDate expireDate) {
        PolicyDoc doc = new PolicyDoc();
        doc.setStatus(status);
        doc.setExpireDate(expireDate);
        return doc;
    }
}
