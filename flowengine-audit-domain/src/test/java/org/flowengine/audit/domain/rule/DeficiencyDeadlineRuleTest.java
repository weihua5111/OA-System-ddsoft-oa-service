package org.flowengine.audit.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class DeficiencyDeadlineRuleTest {

    @Test
    void daysFollowLevel() {
        assertEquals(90, DeficiencyDeadlineRule.daysByLevel("GENERAL"));
        assertEquals(180, DeficiencyDeadlineRule.daysByLevel("IMPORTANT"));
        assertEquals(360, DeficiencyDeadlineRule.daysByLevel("MAJOR"));
    }

    @Test
    void deadlineIsCertifiedAtPlusDays() {
        LocalDateTime certifiedAt = LocalDateTime.of(2026, 11, 8, 10, 20, 0);
        assertEquals(LocalDate.of(2027, 11, 3), DeficiencyDeadlineRule.deadline("MAJOR", certifiedAt));
        assertEquals(LocalDate.of(2027, 5, 7), DeficiencyDeadlineRule.deadline("IMPORTANT", certifiedAt));
        assertEquals(LocalDate.of(2027, 2, 6), DeficiencyDeadlineRule.deadline("GENERAL", certifiedAt));
    }

    @Test
    void overdueIsAfterDeadline() {
        LocalDate deadline = LocalDate.of(2026, 11, 30);
        assertTrue(DeficiencyDeadlineRule.isOverdue(deadline, LocalDateTime.of(2026, 12, 25, 8, 0, 0)));
        assertFalse(DeficiencyDeadlineRule.isOverdue(deadline, LocalDateTime.of(2026, 11, 28, 16, 0, 0)));
        assertFalse(DeficiencyDeadlineRule.isOverdue(null, LocalDateTime.now()));
    }

    @Test
    void illegalLevelRejectedWith400() {
        ServiceException e = assertThrows(ServiceException.class, () -> DeficiencyDeadlineRule.daysByLevel("CRITICAL"));
        assertEquals(400, e.getCode());
    }
}
