package org.flowengine.avue.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 自由流抄送实体单元测试：实例级抄送创建缺省（apply 与转交/退回共用同一写入口）。
 */
@Tag("dev")
@Tag("local")
class FreeFlowCcTest {

    @Test
    void 创建缺省_实例级抄送taskId为null且未读未删() {
        FreeFlowCc cc = FreeFlowCc.initForCreate(1L, "c1");
        assertEquals(1L, cc.getInstId());
        assertEquals("c1", cc.getUserId());
        assertNull(cc.getTaskId());
        assertEquals(0, cc.getReadFlag());
        assertEquals(0, cc.getDelFlag());
        assertNull(cc.getId());
        assertNull(cc.getUserName());
    }
}