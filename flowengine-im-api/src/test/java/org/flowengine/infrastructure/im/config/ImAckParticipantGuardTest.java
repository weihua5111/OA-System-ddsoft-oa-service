package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("dev")
@Tag("local")
class ImAckParticipantGuardTest {

    @Test
    void allowFromAndTo() {
        assertTrue(ImAckParticipantGuard.isAllowed("1", "1", "2", "friend", null, g -> false));
        assertTrue(ImAckParticipantGuard.isAllowed("2", "1", "2", "friend", null, g -> false));
        assertFalse(ImAckParticipantGuard.isAllowed("9", "1", "2", "friend", null, g -> false));
    }

    @Test
    void allowGroupMember() {
        assertTrue(ImAckParticipantGuard.isAllowed("9", "1", "g1", "group", "g1", g -> "g1".equals(g)));
        assertFalse(ImAckParticipantGuard.isAllowed("9", "1", "g1", "group", "g1", g -> false));
    }

    @Test
    void resolveActorRejectsForgedClaim() {
        assertNull(ImAckParticipantGuard.resolveActorOrNull("100", "999"));
        assertEquals("100", ImAckParticipantGuard.resolveActorOrNull("100", null));
        assertEquals("100", ImAckParticipantGuard.resolveActorOrNull("100", "100"));
        assertNull(ImAckParticipantGuard.resolveActorOrNull(null, "100"));
    }
}
