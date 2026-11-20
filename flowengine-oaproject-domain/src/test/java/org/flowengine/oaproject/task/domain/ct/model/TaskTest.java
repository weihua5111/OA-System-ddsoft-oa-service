package org.flowengine.oaproject.task.domain.ct.model;

import org.flowengine.oaproject.task.domain.ct.event.TaskAssignedEvent;
import org.flowengine.oaproject.task.domain.ct.event.TaskStatusChangedEvent;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：Task 聚合根不变式单测（ct 重构 T0-03，不连真实库）
 */
@Tag("dev")
class TaskTest {

    private Task newTask() {
        return Task.create("测试任务", "TASK", 1L, "000000");
    }

    @Test
    void createRequiresTitleAndCreator() {
        assertThrows(IllegalArgumentException.class, () -> Task.create(" ", "TASK", 1L, "000000"));
        assertThrows(IllegalArgumentException.class, () -> Task.create("标题", "TASK", null, "000000"));
    }

    @Test
    void createDefaults() {
        Task t = newTask();
        assertEquals("DRAFT", t.getStatusCode());
        assertEquals(0, t.getProgress());
        assertEquals(ProgressMode.MANUAL, t.getProgressMode());
        assertEquals(1, t.getLevel());
        assertEquals(1L, t.getOwnerId());
    }

    @Test
    void applyStatusToDoneSetsCompletionAndProgress() {
        Task t = newTask();
        t.applyStatus("DONE", true, 9L);
        assertEquals("DONE", t.getStatusCode());
        assertEquals(100, t.getProgress());
        assertNotNull(t.getCompleteTime());
        assertNotNull(t.getActualEnd());
        assertEquals(1, t.getUncommittedEventsCount());
        TaskStatusChangedEvent e = (TaskStatusChangedEvent) t.getUncommittedEvents().get(0);
        assertEquals("DRAFT", e.getFromCode());
        assertEquals("DONE", e.getToCode());
        assertEquals(9L, e.getOperatorId());
    }

    @Test
    void reopenClearsCompletionTraces() {
        Task t = newTask();
        t.applyStatus("DONE", true, 9L);
        t.applyStatus("DOING", false, 9L);
        assertNull(t.getCompleteTime());
        assertNull(t.getActualEnd());
    }

    @Test
    void firstDoingSetsActualStart() {
        Task t = newTask();
        assertNull(t.getActualStart());
        t.applyStatus("DOING", false, 9L);
        assertNotNull(t.getActualStart());
    }

    @Test
    void assignRegistersEventWithServerOperator() {
        Task t = newTask();
        t.assign(2L, 9L);
        assertEquals(2L, t.getOwnerId());
        TaskAssignedEvent e = (TaskAssignedEvent) t.getUncommittedEvents().get(0);
        assertEquals(1L, e.getPreviousOwnerId());
        assertEquals(2L, e.getNewOwnerId());
        assertEquals(9L, e.getOperatorId());
        assertThrows(IllegalArgumentException.class, () -> t.assign(null, 9L));
    }

    @Test
    void manualProgressOnlyInManualMode() {
        Task t = newTask();
        t.updateProgress(60, 9L);
        assertEquals(60, t.getProgress());
        assertThrows(IllegalArgumentException.class, () -> t.updateProgress(101, 9L));
        assertThrows(IllegalArgumentException.class, () -> t.updateProgress(-1, 9L));
        t.setProgressMode(ProgressMode.ROLLUP);
        assertThrows(IllegalArgumentException.class, () -> t.updateProgress(50, 9L));
    }

    @Test
    void rollupWeightedAverage() {
        Task parent = newTask();
        parent.setProgressMode(ProgressMode.ROLLUP);
        Task c1 = newTask();
        c1.setProgress(80);
        c1.setWeight(3);
        Task c2 = newTask();
        c2.setProgress(20);
        c2.setWeight(1);
        parent.rollupFromChildren(List.of(c1, c2));
        // (80*3 + 20*1) / 4 = 65
        assertEquals(65, parent.getProgress());
    }

    @Test
    void rollupIgnoresEmptyChildrenAndOtherModes() {
        Task parent = newTask();
        parent.setProgressMode(ProgressMode.ROLLUP);
        parent.setProgress(40);
        parent.rollupFromChildren(List.of());
        assertEquals(40, parent.getProgress());
        parent.setProgressMode(ProgressMode.MANUAL);
        parent.rollupFromChildren(List.of(newTask()));
        assertEquals(40, parent.getProgress());
    }

    @Test
    void worklogProgressFormula() {
        Task t = newTask();
        t.setProgressMode(ProgressMode.WORKLOG);
        t.applyWorklogProgress(new BigDecimal("6"), new BigDecimal("4"));
        assertEquals(60, t.getProgress());
        t.applyWorklogProgress(BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(0, t.getProgress());
        t.applyWorklogProgress(new BigDecimal("1"), new BigDecimal("2"));
        assertEquals(33, t.getProgress());
    }

    @Test
    void blockedFlagAndRiskFloor() {
        Task t = newTask();
        assertFalse(t.isBlocked());
        t.markBlocked("等待上游接口");
        assertTrue(t.isBlocked());
        assertTrue(t.getRiskLevel() >= 3);
        t.clearBlocked();
        assertFalse(t.isBlocked());
    }

    @Test
    void relocateEnforcesMaxLevel() {
        Task t = newTask();
        t.relocate(10L, 10L, 5);
        assertEquals(5, t.getLevel());
        assertThrows(IllegalArgumentException.class, () -> t.relocate(10L, 10L, 6));
        assertThrows(IllegalArgumentException.class, () -> t.relocate(10L, 10L, 0));
    }

    @Test
    void softDeleteRecordsOperator() {
        Task t = newTask();
        t.softDelete(9L);
        assertTrue(t.getDeleted());
        assertEquals(9L, t.getDeleteBy());
        assertNotNull(t.getDeleteTime());
    }
}