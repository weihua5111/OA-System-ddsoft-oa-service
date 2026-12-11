package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 任务关联实体的领域规则测试。锁住身份完整性、归属继承、挂载缺省
 * （手动挂载与拆解回挂共用同一套）。异常文案与搬迁前逐字一致。
 */
@Tag("dev")
class FeOkrTaskLinkTest {

    private FeOkrKeyResult kr() {
        return new FeOkrKeyResult().setId(1L).setObjectiveId(10L).setCycleId(88L);
    }

    @Test
    void 必须指定KR与任务() {
        assertEquals("任务关联必须指定关键结果",
                assertThrows(ServiceException.class,
                        () -> new FeOkrTaskLink().setTaskId(100L).requireIdentity()).getMessage());
        assertEquals("任务关联必须指定任务",
                assertThrows(ServiceException.class,
                        () -> new FeOkrTaskLink().setKeyResultId(1L).requireIdentity()).getMessage());
        assertDoesNotThrow(() -> new FeOkrTaskLink().setKeyResultId(1L).setTaskId(100L).requireIdentity());
    }

    @Test
    void 归属继承自KR() {
        FeOkrTaskLink link = new FeOkrTaskLink().setObjectiveId(999L).setCycleId(999L);
        link.inheritFrom(kr());
        assertEquals(10L, link.getObjectiveId(), "归属由 KR 决定，调用方传入的其它目标要被覆盖");
        assertEquals(88L, link.getCycleId());
    }

    @Test
    void 挂载缺省支撑型非里程碑未删除() {
        FeOkrTaskLink link = new FeOkrTaskLink();
        link.initForLink();
        assertEquals("support", link.getLinkType());
        assertEquals("0", link.getMilestoneFlag());
        assertEquals("0", link.getDelFlag());
    }

    @Test
    void 显式里程碑型不被缺省覆盖() {
        FeOkrTaskLink link = new FeOkrTaskLink().setLinkType("milestone").setMilestoneFlag("1");
        link.initForLink();
        assertEquals("milestone", link.getLinkType());
        assertEquals("1", link.getMilestoneFlag());
    }
}