package org.flowengine.exam.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExamGradingTask 实体规则测试（分数闭区间与文案）。
 */
@Tag("dev")
class ExamGradingTaskTest {

    @Test
    void 区间_零分与满分放行() {
        assertDoesNotThrow(() -> ExamGradingTask.requireScoreInRange(0, 10));
        assertDoesNotThrow(() -> ExamGradingTask.requireScoreInRange(10, 10));
    }

    @Test
    void 区间_负分拒绝且文案带满分() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamGradingTask.requireScoreInRange(-0.01, 10));
        assertEquals("分数必须在 0–10.0 之间", ex.getMessage());
    }

    @Test
    void 区间_超满分拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamGradingTask.requireScoreInRange(10.01, 10));
        assertEquals("分数必须在 0–10.0 之间", ex.getMessage());
    }

    @Test
    void 区间_小数满分文案逐字() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamGradingTask.requireScoreInRange(8, 7.5));
        assertEquals("分数必须在 0–7.5 之间", ex.getMessage());
    }

    @Test
    void 区间_零满分仅零分放行() {
        assertDoesNotThrow(() -> ExamGradingTask.requireScoreInRange(0, 0));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamGradingTask.requireScoreInRange(0.1, 0));
        assertEquals("分数必须在 0–0.0 之间", ex.getMessage());
    }
}