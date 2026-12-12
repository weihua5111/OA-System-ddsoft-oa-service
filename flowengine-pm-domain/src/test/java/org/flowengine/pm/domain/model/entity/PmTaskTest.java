package org.flowengine.pm.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 任务实体纯规则测试：标题/日期校验文案逐字、工期含首尾、创建缺省、
 * closed/冻结守卫、移动守卫、任务中心九态/优先级投影（跨类别才改）。
 */
@Tag("dev")
class PmTaskTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private PmTask task(Long id) {
        PmTask t = new PmTask();
        t.setId(id);
        return t;
    }

    private String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 标题 / 日期 / 工期 ----------

    @Test
    void 标题_空白拒绝300为边界() {
        assertEquals("任务标题不能为空", messageOf(() -> PmTask.requireValidTitle(null)));
        assertEquals("任务标题不能为空", messageOf(() -> PmTask.requireValidTitle(" ")));
        assertEquals("任务标题最多 300 字", messageOf(() -> PmTask.requireValidTitle("字".repeat(301))));
        PmTask.requireValidTitle("字".repeat(300));
    }

    @Test
    void 日期_倒挂拒绝同日与缺省放行() {
        assertEquals("计划结束日期不能早于开始日期",
                messageOf(() -> PmTask.requireDateOrder(DAY, DAY.minusDays(1))));
        PmTask.requireDateOrder(DAY, DAY);
        PmTask.requireDateOrder(null, DAY);
        PmTask.requireDateOrder(DAY, null);
    }

    @Test
    void 工期_含首尾两天缺省按1天倒挂兜底1() {
        assertEquals(1, PmTask.durationDays(null, null));
        assertEquals(1, PmTask.durationDays(DAY, null));
        assertEquals(1, PmTask.durationDays(DAY, DAY));
        assertEquals(3, PmTask.durationDays(DAY, DAY.plusDays(2)));
        assertEquals(1, PmTask.durationDays(DAY, DAY.minusDays(5)));
    }

    // ---------- 创建缺省 ----------

    @Test
    void 创建缺省_P2零工时零进度asap不冻结() {
        PmTask t = task(500L);
        t.applyCreateDefaults();
        assertEquals("P2", t.getPriority());
        assertEquals(BigDecimal.ZERO, t.getEstimatedHours());
        assertEquals(BigDecimal.ZERO, t.getRemainingHours());
        assertEquals(BigDecimal.ZERO, t.getConsumedHours());
        assertEquals(0, t.getProgress());
        assertEquals("0", t.getIsMilestone());
        assertEquals("asap", t.getConstraintType());
        assertEquals("0", t.getChangeFreeze());
        assertEquals(0, t.getVersion());
    }

    @Test
    void 创建缺省_剩余估时跟随预估显式值保留() {
        PmTask t = task(500L);
        t.setPriority("P0");
        t.setEstimatedHours(new BigDecimal("8"));
        t.setProgress(50);
        t.setIsMilestone("1");
        t.setConstraintType("mso");
        t.applyCreateDefaults();
        assertEquals("P0", t.getPriority());
        assertEquals(new BigDecimal("8"), t.getRemainingHours());
        assertEquals(50, t.getProgress());
        assertEquals("1", t.getIsMilestone());
        assertEquals("mso", t.getConstraintType());
        assertEquals(BigDecimal.ZERO, t.getConsumedHours(), "consumed 恒从 0 起");
        assertEquals("0", t.getChangeFreeze(), "创建恒不冻结");
    }

    // ---------- 编辑守卫 ----------

    @Test
    void 编辑_已关闭拒绝其余放行() {
        PmTask closed = task(500L);
        closed.setStatusCategory("closed");
        assertEquals("已关闭任务禁编辑，请先 reopen", messageOf(closed::requireNotClosed));
        PmTask doing = task(500L);
        doing.setStatusCategory("doing");
        doing.requireNotClosed();
        task(500L).requireNotClosed();
    }

    @Test
    void 冻结_只拦改期不拦其他编辑() {
        PmTask frozen = task(500L);
        frozen.setChangeFreeze("1");
        assertEquals("任务处于变更冻结中，不可改期", messageOf(() -> frozen.requireNotFrozenForDates(true)));
        frozen.requireNotFrozenForDates(false);
        task(500L).requireNotFrozenForDates(true);
    }

    // ---------- 移动守卫 ----------

    @Test
    void 移动_自身与子树拒绝() {
        PmTask moving = task(500L);
        assertEquals("不能将任务移动到自身下", messageOf(() -> moving.requireMoveTarget(task(500L))));
        PmTask child = task(600L);
        child.setPath("/500/600/");
        assertEquals("不能将任务移动到其子任务下", messageOf(() -> moving.requireMoveTarget(child)));
    }

    void 移动_正常父任务与空路径放行() {
        assertDoesNotThrow(() -> {
            PmTask moving = task(500L);
            PmTask parent = task(600L);
            parent.setPath("/600/");
            moving.requireMoveTarget(parent);
            moving.requireMoveTarget(task(700L));
            PmTask lookalike = task(800L);
            lookalike.setPath("/5001/800/");
            moving.requireMoveTarget(lookalike);
        });
    }

    // ---------- 任务中心投影 ----------

    @Test
    void 九态投影_四类别映射() {
        PmTask t = task(500L);
        t.setStatusCategory("doing");
        assertArrayEquals(new String[]{"todo", "todo"}, t.centerStatusProjection(1));
        assertArrayEquals(new String[]{"todo", "todo"}, t.centerStatusProjection(2));
        assertArrayEquals(new String[]{"todo", "todo"}, t.centerStatusProjection(7));
        assertArrayEquals(new String[]{"done", "done"}, t.centerStatusProjection(6));
        assertArrayEquals(new String[]{"closed", "closed"}, t.centerStatusProjection(8));
        assertArrayEquals(new String[]{"closed", "closed"}, t.centerStatusProjection(9));
    }

    @Test
    void 九态投影_同类别不覆盖状态key() {
        PmTask t = task(500L);
        t.setStatusCategory("doing");
        assertNull(t.centerStatusProjection(3));
        assertNull(t.centerStatusProjection(4));
        assertNull(t.centerStatusProjection(5));
    }

    @Test
    void 九态投影_未知码与空不改() {
        PmTask t = task(500L);
        t.setStatusCategory("doing");
        assertNull(t.centerStatusProjection(99));
        assertNull(t.centerStatusProjection(null));
    }

    @Test
    void 优先级投影_低中高超急映射未知兜底P2() {
        assertEquals("P3", PmTask.fromCenterPriority(1));
        assertEquals("P2", PmTask.fromCenterPriority(2));
        assertEquals("P1", PmTask.fromCenterPriority(3));
        assertEquals("P0", PmTask.fromCenterPriority(4));
        assertEquals("P2", PmTask.fromCenterPriority(99));
        assertNull(PmTask.fromCenterPriority(null));
    }
}