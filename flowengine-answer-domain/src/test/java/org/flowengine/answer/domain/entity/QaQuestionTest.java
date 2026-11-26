package org.flowengine.answer.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

@Tag("dev")
class QaQuestionTest {
    private QaQuestion open() {
        QaQuestion q = new QaQuestion();
        q.setId(1L); q.setAuthorId(100L); q.setStatus("open"); q.setBountyStatus("none");
        return q;
    }
    @Test void acceptOnlyByAuthor() {
        QaQuestion q = open();
        assertThrows(ServiceException.class, () -> q.assertAcceptableBy(200L));
        assertDoesNotThrow(() -> q.assertAcceptableBy(100L));
    }
    @Test void closedForbidsAnswer() {
        QaQuestion q = open(); q.close();
        assertThrows(ServiceException.class, q::assertAnswerable);
    }
    @Test void bountyStateMachineOneWay() {
        QaQuestion q = open();
        q.startBounty(50, LocalDateTime.now().plusDays(3));
        assertEquals("active", q.getBountyStatus());
        assertThrows(ServiceException.class, () -> q.startBounty(60, LocalDateTime.now().plusDays(1)));
        q.markBountySettled();
        assertEquals("settled", q.getBountyStatus());
        assertThrows(ServiceException.class, q::markBountyRefunded);
        assertThrows(ServiceException.class, () -> q.startBounty(10, LocalDateTime.now().plusDays(1)));
    }
    @Test void changeAcceptedResolves() {
        QaQuestion q = open();
        q.changeAccepted(9L);
        assertEquals(9L, q.getAcceptedAnswerId());
        assertEquals("resolved", q.getStatus());
    }
}
