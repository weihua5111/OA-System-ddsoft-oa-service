package org.flowengine.oaproject.task.common.constant;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 状态机流转矩阵测试（P0-08 重开语义回归守卫）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Tag("local")
class OaTaskStatusTest {

    @Test
    void sequentialFlowAllowed() {
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.DRAFT, OaTaskStatus.PENDING));
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.PENDING, OaTaskStatus.IN_PROGRESS));
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.IN_PROGRESS, OaTaskStatus.SUBMITTED));
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.SUBMITTED, OaTaskStatus.ACCEPTING));
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.ACCEPTING, OaTaskStatus.COMPLETED));
    }

    @Test
    void reopenCompletedAllowed() {
        // P0-08：已完成可重开（原 COMPLETED 出边全禁导致 /unfinish 必失败）
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.COMPLETED, OaTaskStatus.IN_PROGRESS));
    }

    @Test
    void terminalStatesFrozen() {
        for (int to = 1; to <= 9; to++) {
            assertFalse(OaTaskStatus.canTransition(OaTaskStatus.CANCELLED, to));
            assertFalse(OaTaskStatus.canTransition(OaTaskStatus.CLOSED, to));
        }
        assertFalse(OaTaskStatus.canTransition(OaTaskStatus.COMPLETED, OaTaskStatus.DRAFT));
    }

    @Test
    void skipForbidden() {
        // 进行中不能直达完成（须 submit→accept）
        assertFalse(OaTaskStatus.canTransition(OaTaskStatus.IN_PROGRESS, OaTaskStatus.COMPLETED));
        assertFalse(OaTaskStatus.canTransition(OaTaskStatus.DRAFT, OaTaskStatus.COMPLETED));
    }

    @Test
    void pauseResume() {
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.IN_PROGRESS, OaTaskStatus.PAUSED));
        assertTrue(OaTaskStatus.canTransition(OaTaskStatus.PAUSED, OaTaskStatus.IN_PROGRESS));
        assertFalse(OaTaskStatus.canTransition(OaTaskStatus.PAUSED, OaTaskStatus.COMPLETED));
    }

    @Test
    void nullAndSelfRejected() {
        assertFalse(OaTaskStatus.canTransition(null, OaTaskStatus.PENDING));
        assertFalse(OaTaskStatus.canTransition(OaTaskStatus.PENDING, null));
        assertFalse(OaTaskStatus.canTransition(OaTaskStatus.PENDING, OaTaskStatus.PENDING));
    }
}