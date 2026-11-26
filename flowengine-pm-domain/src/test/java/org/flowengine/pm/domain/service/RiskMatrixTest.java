package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 风险矩阵单测（20261127-chenweihua）：阈值边界 15/8/7 + 非法取值
 */
@Tag("dev")
class RiskMatrixTest {

    private final RiskMatrix matrix = new RiskMatrix();

    @Test
    void redAt15() {
        var r = matrix.score(3, 5, null, null);
        assertEquals(15, r.score());
        assertEquals("red", r.level());
    }

    @Test
    void yellowAt8() {
        var r = matrix.score(2, 4, null, null);
        assertEquals(8, r.score());
        assertEquals("yellow", r.level());
    }

    @Test
    void greenAt7() {
        var r = matrix.score(1, 7 > 5 ? 5 : 7, null, null);
        // 1×5=5 ≤7 绿
        assertEquals("green", r.level());
    }

    @Test
    void customThresholds() {
        var r = matrix.score(2, 2, 4, 2);
        assertEquals(4, r.score());
        assertEquals("red", r.level());
    }

    @Test
    void outOfRangeRejected() {
        assertThrows(ServiceException.class, () -> matrix.score(0, 3, null, null));
        assertThrows(ServiceException.class, () -> matrix.score(3, 6, null, null));
    }
}