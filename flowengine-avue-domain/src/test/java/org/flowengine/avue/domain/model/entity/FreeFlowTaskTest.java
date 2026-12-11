package org.flowengine.avue.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 自由流任务实体单元测试。
 * 锁定创建缺省、办理守卫文案、动作白名单（含 switch(null) 的 NPE 语义）、
 * G5 超时判定边界（整点不算、hours<=0 不设守卫、null 兜底 72、创建时间缺失不超时）。
 */
@Tag("dev")
@Tag("local")
class FreeFlowTaskTest {

    private static final LocalDateTime CREATE = LocalDateTime.of(2026, 10, 1, 8, 0, 0);

    // ==================== initForCreate ====================

    @Test
    void 创建缺省_pending与readFlag0() {
        FreeFlowTask task = FreeFlowTask.initForCreate(1L, 3, "u1");
        assertEquals(1L, task.getInstId());
        assertEquals(3, task.getSeq());
        assertEquals("u1", task.getHandlerId());
        assertEquals("pending", task.getAction());
        assertEquals(0, task.getReadFlag());
        assertNull(task.getId());
        assertNull(task.getOpinion());
        assertNull(task.getTimeoutHours());
    }

    // ==================== 办理守卫 ====================

    @Test
    void 待办判定_仅pending为真() {
        assertTrue(new FreeFlowTask().setAction("pending").isPending());
        assertFalse(new FreeFlowTask().setAction("approved").isPending());
        assertFalse(new FreeFlowTask().setAction("cancelled").isPending());
        assertFalse(new FreeFlowTask().isPending());
    }

    @Test
    void 处理人守卫_本人通过他人拒绝文案() {
        FreeFlowTask task = new FreeFlowTask().setHandlerId("U1");
        assertDoesNotThrow(() -> task.requireHandler("U1"));
        assertEquals("只有当前处理人可以办理该任务", assertThrows(ServiceException.class,
                () -> task.requireHandler("U2")).getMessage());
    }

    @Test
    void 处理人守卫_handlerId为null抛NPE语义() {
        // 原式 task.getHandlerId().equals(me)：handlerId 缺失抛 NPE，逐字保留
        assertThrows(NullPointerException.class, () -> new FreeFlowTask().requireHandler("U1"));
    }

    @Test
    void 动作白名单_四个合法动作原样返回() {
        assertEquals("approved", FreeFlowTask.resolveHandleAction("approved"));
        assertEquals("transferred", FreeFlowTask.resolveHandleAction("transferred"));
        assertEquals("rejected", FreeFlowTask.resolveHandleAction("rejected"));
        assertEquals("returned", FreeFlowTask.resolveHandleAction("returned"));
    }

    @Test
    void 动作白名单_非法动作拒绝文案() {
        assertEquals("不支持的处理动作: bogus", assertThrows(ServiceException.class,
                () -> FreeFlowTask.resolveHandleAction("bogus")).getMessage());
        assertEquals("不支持的处理动作: ", assertThrows(ServiceException.class,
                () -> FreeFlowTask.resolveHandleAction("")).getMessage());
    }

    @Test
    void 动作白名单_null动作抛NPE语义() {
        // switch(null) 的既有语义：NPE 而非 ServiceException，逐字保留
        assertThrows(NullPointerException.class, () -> FreeFlowTask.resolveHandleAction(null));
    }

    // ==================== G5 超时判定 ====================

    @Test
    void 超时判定_整点边界不算超时() {
        FreeFlowTask task = FreeFlowTask.initForCreate(1L, 1, "u1")
                .setCreateTime(CREATE).setTimeoutHours(72);
        assertFalse(task.isOverdue(CREATE.plusHours(72)));
    }

    @Test
    void 超时判定_超过一秒即超时() {
        FreeFlowTask task = FreeFlowTask.initForCreate(1L, 1, "u1")
                .setCreateTime(CREATE).setTimeoutHours(72);
        assertTrue(task.isOverdue(CREATE.plusHours(72).plusSeconds(1)));
    }

    @Test
    void 超时判定_hours零或负数不设守卫() {
        FreeFlowTask zero = FreeFlowTask.initForCreate(1L, 1, "u1")
                .setCreateTime(CREATE).setTimeoutHours(0);
        assertFalse(zero.isOverdue(CREATE.plusDays(30)));
        FreeFlowTask negative = FreeFlowTask.initForCreate(1L, 1, "u1")
                .setCreateTime(CREATE).setTimeoutHours(-1);
        assertFalse(negative.isOverdue(CREATE.plusDays(30)));
    }

    @Test
    void 超时判定_hours为null按72兜底() {
        assertEquals(72, FreeFlowTask.DEFAULT_TIMEOUT_HOURS);
        FreeFlowTask task = FreeFlowTask.initForCreate(1L, 1, "u1").setCreateTime(CREATE);
        assertFalse(task.isOverdue(CREATE.plusHours(72)));
        assertTrue(task.isOverdue(CREATE.plusHours(72).plusSeconds(1)));
    }

    @Test
    void 超时判定_创建时间缺失绝不超时() {
        FreeFlowTask task = FreeFlowTask.initForCreate(1L, 1, "u1").setTimeoutHours(72);
        assertFalse(task.isOverdue(LocalDateTime.now()));
    }

    @Test
    void 超时判定_now为null不超时() {
        FreeFlowTask task = FreeFlowTask.initForCreate(1L, 1, "u1")
                .setCreateTime(CREATE).setTimeoutHours(72);
        assertFalse(task.isOverdue(null));
    }

    // ==================== 催办次数缺省 ====================

    @Test
    void 催办次数_null落0有值原样() {
        assertEquals(0, new FreeFlowTask().urgeCountOrZero());
        assertEquals(3, new FreeFlowTask().setUrgeCount(3).urgeCountOrZero());
    }
}