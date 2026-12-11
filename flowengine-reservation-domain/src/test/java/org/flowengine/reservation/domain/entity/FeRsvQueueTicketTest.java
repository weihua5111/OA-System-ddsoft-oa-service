package org.flowengine.reservation.domain.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 排队票实体的状态标签测试。
 *
 * <p>标签原在 QueueApplicationService 的私有方法里，叫号报错文案与大屏展示共用。
 * 锁住四个状态的中文文案与未知码兜底——前端与现场按文案识别状态，改字等于改对外表现。
 */
@Tag("dev")
class FeRsvQueueTicketTest {

    @Test
    void 四个已知状态各返回约定文案() {
        assertEquals("等待中", new FeRsvQueueTicket().setStatus("waiting").statusLabel());
        assertEquals("呼叫中", new FeRsvQueueTicket().setStatus("calling").statusLabel());
        assertEquals("已过号", new FeRsvQueueTicket().setStatus("passed").statusLabel());
        assertEquals("已完成", new FeRsvQueueTicket().setStatus("done").statusLabel());
    }

    @Test
    void 状态为空返回空() {
        assertNull(new FeRsvQueueTicket().statusLabel());
    }

    @Test
    void 未知状态码原样返回不显示空白() {
        assertEquals("frozen", new FeRsvQueueTicket().setStatus("frozen").statusLabel());
        assertEquals("", new FeRsvQueueTicket().setStatus("").statusLabel());
    }
}