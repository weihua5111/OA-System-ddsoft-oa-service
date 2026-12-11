package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.user.StepSignUserRow;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 加签场景纯规则行为锁定测试。
 *
 * <p>20261212-chenweihua：规则原在 TaskSignService.addTempSignUserByInstStep /
 * addPendingTempHandlerRow 内。锁住异常文案与顺序、未办判定的空值口径
 * （dealStatus 为 null 视为未办）、sortNo 从 0 起算、当前办理人 LinkedHashSet
 * 保序去重且被加签人恒在末位追加。
 */
@Tag("dev")
class TaskSignRulesTest {

    private static StepSignUserRow row(String userId, Integer dealStatus, String taskId) {
        return new StepSignUserRow(userId, 2, dealStatus, taskId);
    }

    // ---------- requireInstStep ----------

    @Test
    void 实例ID为空先于步骤ID校验且文案逐字一致() {
        for (String bad : new String[]{null, "", "   "}) {
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskSignRules.requireInstStep(bad, null));
            assertEquals("实例ID不能为空", ex.getMessage());
        }
    }

    @Test
    void 步骤ID为空拒绝且文案逐字一致() {
        for (String bad : new String[]{null, "", "   "}) {
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskSignRules.requireInstStep("i1", bad));
            assertEquals("步骤ID不能为空", ex.getMessage());
        }
    }

    // ---------- pickCurrentTaskId ----------

    @Test
    void 优先取第一条未办行的任务ID() {
        List<StepSignUserRow> rows = List.of(
                row("u1", 1, "t1"),
                row("u2", 0, "t2"),
                row("u3", null, "t3"));
        assertEquals("t2", TaskSignRules.pickCurrentTaskId(rows, "i1", "s1"));
    }

    @Test
    void dealStatus为null视为未办() {
        List<StepSignUserRow> rows = List.of(row("u1", 1, "t1"), row("u2", null, "t2"));
        assertEquals("t2", TaskSignRules.pickCurrentTaskId(rows, "i1", "s1"));
    }

    @Test
    void 全部已办时回落首行() {
        List<StepSignUserRow> rows = List.of(row("u1", 1, "t1"), row("u2", 2, "t2"));
        assertEquals("t1", TaskSignRules.pickCurrentTaskId(rows, "i1", "s1"));
    }

    @Test
    void 空列表拒绝且文案带实例与步骤ID() {
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> TaskSignRules.pickCurrentTaskId(List.of(), "i1", "s1"));
        assertEquals("任务不存在: i1,s1", ex.getMessage());
    }

    @Test
    void 首行任务ID为null或空白同样拒绝() {
        for (String badTaskId : new String[]{null, "", "  "}) {
            List<StepSignUserRow> rows = List.of(row("u1", 0, badTaskId));
            WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                    () -> TaskSignRules.pickCurrentTaskId(rows, "i1", "s1"));
            assertEquals("任务不存在: i1,s1", ex.getMessage());
        }
    }

    // ---------- hasPendingRow ----------

    @Test
    void 行为null时不视为已有未办行() {
        assertFalse(TaskSignRules.hasPendingRow(null, "u1"));
    }

    @Test
    void 同人未办或dealStatus为null均视为已有未办行() {
        assertTrue(TaskSignRules.hasPendingRow(List.of(row("u1", 0, "t1")), "u1"));
        assertTrue(TaskSignRules.hasPendingRow(List.of(row("u1", null, "t1")), "u1"));
    }

    @Test
    void 同人已办或不同人不视为已有未办行() {
        assertFalse(TaskSignRules.hasPendingRow(List.of(row("u1", 1, "t1")), "u1"));
        assertFalse(TaskSignRules.hasPendingRow(List.of(row("u2", 0, "t1")), "u1"));
    }

    // ---------- nextSortNo ----------

    @Test
    void 无行或null时排序号从1起() {
        assertEquals(1, TaskSignRules.nextSortNo(null));
        assertEquals(1, TaskSignRules.nextSortNo(List.of()));
    }

    @Test
    void 取现有最大排序号加一且忽略null() {
        assertEquals(6, TaskSignRules.nextSortNo(Arrays.asList(3, null, 5, 1)));
    }

    @Test
    void 全为null或负数时仍从1起() {
        assertEquals(1, TaskSignRules.nextSortNo(Arrays.asList(null, null)));
        assertEquals(1, TaskSignRules.nextSortNo(List.of(-3)));
    }

    // ---------- pendingHandlerIds ----------

    @Test
    void 只收未办且非空白的用户ID并保序去重() {
        List<StepSignUserRow> rows = new ArrayList<>();
        rows.add(row("u1", 0, "t1"));
        rows.add(row("u1", null, "t1"));
        rows.add(row("  ", 0, "t1"));
        rows.add(row(null, 0, "t1"));
        rows.add(row("u2", 1, "t1"));
        rows.add(row("u3", 0, "t1"));
        assertEquals(List.of("u1", "u3", "u9"),
                List.copyOf(TaskSignRules.pendingHandlerIds(rows, "u9")));
    }

    @Test
    void 被加签人恒追加在末位且已有未办时不重复() {
        List<StepSignUserRow> rows = List.of(row("u1", 0, "t1"), row("u2", 0, "t1"));
        assertEquals(List.of("u1", "u2"),
                List.copyOf(TaskSignRules.pendingHandlerIds(rows, "u2")));
        assertEquals(List.of("u1", "u2", "u9"),
                List.copyOf(TaskSignRules.pendingHandlerIds(rows, "u9")));
    }

    @Test
    void 行为null时只含被加签人() {
        assertEquals(List.of("u9"),
                List.copyOf(TaskSignRules.pendingHandlerIds(null, "u9")));
    }
}