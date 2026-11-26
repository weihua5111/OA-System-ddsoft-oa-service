package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 排期引擎单测（20261127-chenweihua）：FS/SS/FF/SF + 环检测 + 周末扣除 + 关键路径
 */
@Tag("dev")
class ScheduleEngineTest {

    // 2026-11-02 周一；07/08、14/15 周末
    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private final ScheduleEngine engine = new ScheduleEngine(Set.of());

    private ScheduleEngine.SchedTask task(long id, LocalDate start, int dur) {
        return new ScheduleEngine.SchedTask(id, start, dur, "asap", null, false);
    }

    @Test
    void fsChainCriticalPath() {
        var tasks = List.of(task(1, MON, 2), task(2, MON, 1), task(3, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 2, "FS", 0), new ScheduleEngine.Dep(2, 3, "FS", 0));
        var r = engine.schedule(tasks, deps);
        assertEquals(LocalDate.of(2026, 11, 3), r.ef().get(1L));
        assertEquals(LocalDate.of(2026, 11, 4), r.es().get(2L));
        assertEquals(LocalDate.of(2026, 11, 5), r.es().get(3L));
        assertEquals(List.of(1L, 2L, 3L), r.criticalPath());
        assertEquals(LocalDate.of(2026, 11, 5), r.projectForecast());
        assertEquals(0, r.totalFloat().get(2L));
    }

    @Test
    void fsLagSkipsWeekend() {
        // A 周五 11-06 完成 1 天；B FS lag0 → 下周一 11-09
        var tasks = List.of(task(1, LocalDate.of(2026, 11, 6), 1), task(2, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 2, "FS", 0));
        var r = engine.schedule(tasks, deps);
        assertEquals(LocalDate.of(2026, 11, 9), r.es().get(2L));
    }

    @Test
    void ssAndFfAndSf() {
        var tasks = List.of(task(1, MON, 3), task(2, MON, 2), task(3, MON, 2), task(4, MON, 2));
        var deps = List.of(
                new ScheduleEngine.Dep(1, 2, "SS", 1),
                new ScheduleEngine.Dep(1, 3, "FF", 0),
                new ScheduleEngine.Dep(1, 4, "SF", 0));
        var r = engine.schedule(tasks, deps);
        // SS lag1：B 最早开始 = A 开始 +1 工作日 = 11-03
        assertEquals(LocalDate.of(2026, 11, 3), r.es().get(2L));
        // FF：C 完成 ≥ A 完成(11-04) → C 开始 ≥ 11-03
        assertEquals(LocalDate.of(2026, 11, 3), r.es().get(3L));
        // SF：D 完成 ≥ A 开始(11-02) → D 开始 ≥ 11-02（dur2 → 完成 11-03 ≥ 11-02 成立）
        assertNotNull(r.es().get(4L));
    }

    @Test
    void cycleRejectedWithPath() {
        var tasks = List.of(task(1, MON, 1), task(2, MON, 1), task(3, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 2, "FS", 0),
                new ScheduleEngine.Dep(2, 3, "FS", 0), new ScheduleEngine.Dep(3, 1, "FS", 0));
        ServiceException ex = assertThrows(ServiceException.class, () -> engine.schedule(tasks, deps));
        assertTrue(ex.getMessage().contains("→"), "环路径应含箭头：" + ex.getMessage());
    }

    @Test
    void selfDependencyRejected() {
        var tasks = List.of(task(1, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 1, "FS", 0));
        assertThrows(ServiceException.class, () -> engine.schedule(tasks, deps));
    }

    @Test
    void duplicateEdgeRejected() {
        var tasks = List.of(task(1, MON, 1), task(2, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 2, "FS", 0), new ScheduleEngine.Dep(1, 2, "FS", 0));
        assertThrows(ServiceException.class, () -> engine.schedule(tasks, deps));
    }

    @Test
    void holidayExcluded() {
        ScheduleEngine withHoliday = new ScheduleEngine(Set.of(LocalDate.of(2026, 11, 3)));
        var tasks = List.of(task(1, MON, 1), task(2, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 2, "FS", 0));
        var r = withHoliday.schedule(tasks, deps);
        // 11-03 假日 → B 顺延 11-04
        assertEquals(LocalDate.of(2026, 11, 4), r.es().get(2L));
    }

    @Test
    void constraintNotEarlierThan() {
        var tasks = List.of(new ScheduleEngine.SchedTask(1, MON, 1, "net", LocalDate.of(2026, 11, 10), false));
        var r = engine.schedule(tasks, List.of());
        assertEquals(LocalDate.of(2026, 11, 10), r.es().get(1L));
    }

    @Test
    void summaryExcluded() {
        var tasks = List.of(task(1, MON, 1), new ScheduleEngine.SchedTask(9, MON, 10, "asap", null, true));
        var r = engine.schedule(tasks, List.of());
        assertFalse(r.es().containsKey(9L));
        assertEquals(1, r.es().size());
    }

    @Test
    void emptyTasks() {
        var r = engine.schedule(List.of(), List.of());
        assertNull(r.projectForecast());
        assertTrue(r.criticalPath().isEmpty());
    }

    @Test
    void floatPositiveForNonCritical() {
        // A(2天)→C(1天)；B(1天) 独立 → B 有浮动
        var tasks = List.of(task(1, MON, 2), task(2, MON, 1), task(3, MON, 1));
        var deps = List.of(new ScheduleEngine.Dep(1, 3, "FS", 0));
        var r = engine.schedule(tasks, deps);
        assertTrue(r.totalFloat().get(2L) > 0);
        assertFalse(r.criticalPath().contains(2L));
    }
}