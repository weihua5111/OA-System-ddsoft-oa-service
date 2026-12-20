package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("dev")
class CodeSeqPolicyTest {

    @Test
    void maxValueMatchesWidth() {
        assertEquals(9L, CodeSeqPolicy.maxValue(1));
        assertEquals(999999L, CodeSeqPolicy.maxValue(6));
        assertEquals(999999999999999999L, CodeSeqPolicy.maxValue(18));
    }

    @Test
    void invalidWidthIsRejected() {
        assertThrows(ServiceException.class, () -> CodeSeqPolicy.maxValue(0));
        assertThrows(ServiceException.class, () -> CodeSeqPolicy.maxValue(19));
    }

    @Test
    void exhaustionIsRejected() {
        assertThrows(ServiceException.class, () -> CodeSeqPolicy.assertNotExhausted(1000L, 999L));
        CodeSeqPolicy.assertNotExhausted(999L, 999L);
    }
}
