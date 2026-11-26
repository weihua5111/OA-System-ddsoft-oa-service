package org.flowengine.pm.domain.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 资源负载单测（20261127-chenweihua）：摊布 / 请假 0 容量 / 平衡不动关键任务
 */
@Tag("dev")
class WorkloadCalculatorTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final LocalDate FRI = LocalDate.of(2026, 11, 6);
    private final WorkloadCalculator calc = new WorkloadCalculator(Set.of());

    @Test
    void spreadOverWorkdays() {
        // 10h 摊 Mon..Fri 5 天 = 2h/天；容量 8 → 25% 闲置
        var assigns = List.of(new WorkloadCalculator.Assign(1, 100, MON, FRI, new BigDecimal("10"), "P2", 0));
        var loads = calc.dailyLoads(assigns, Map.of(100L, new BigDecimal("40")), Map.of(), MON, FRI);
        var days = loads.get(100L);
        assertEquals(5, days.size());
        assertEquals(0, new BigDecimal("2.00").compareTo(days.get(0).load()));
        assertEquals("idle", days.get(0).level());
    }

    @Test
    void overloadRed() {
        var assigns = List.of(new WorkloadCalculator.Assign(1, 100, MON, FRI, new BigDecimal("50"), "P2", 0));
        var loads = calc.dailyLoads(assigns, Map.of(100L, new BigDecimal("40")), Map.of(), MON, FRI);
        assertEquals("red", loads.get(100L).get(0).level());
    }

    @Test
    void leaveZeroCapacity() {
        var assigns = List.of(new WorkloadCalculator.Assign(1, 100, MON, FRI, new BigDecimal("10"), "P2", 0));
        var leave = Map.of(100L, Map.of(LocalDate.of(2026, 11, 4), new BigDecimal("8")));
        var loads = calc.dailyLoads(assigns, Map.of(100L, new BigDecimal("40")), leave, MON, FRI);
        var wed = loads.get(100L).stream().filter(d -> d.date().equals(LocalDate.of(2026, 11, 4))).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(wed.capacity()));
        assertEquals("red", wed.level());
    }

    @Test
    void weekendExcluded() {
        var assigns = List.of(new WorkloadCalculator.Assign(1, 100, MON, LocalDate.of(2026, 11, 9), new BigDecimal("10"), "P2", 0));
        var loads = calc.dailyLoads(assigns, Map.of(100L, new BigDecimal("40")), Map.of(), MON, LocalDate.of(2026, 11, 9));
        // Mon..Fri + 下周一 = 6 个工作日
        assertEquals(6, loads.get(100L).size());
    }

    @Test
    void levelingMovesOnlyFloatTasks() {
        // 过载：两任务各 30h 同周（6h/天×2=12>8）；任务2 浮动 2 可移，任务1 关键不动
        var assigns = List.of(
                new WorkloadCalculator.Assign(1, 100, MON, FRI, new BigDecimal("30"), "P0", 0),
                new WorkloadCalculator.Assign(2, 100, MON, FRI, new BigDecimal("30"), "P3", 2));
        var shifts = calc.levelPreview(assigns, Map.of(100L, new BigDecimal("40")), Map.of(), MON, FRI);
        assertFalse(shifts.isEmpty());
        assertTrue(shifts.stream().allMatch(s -> s.taskId() == 2L), "关键任务不应被移动");
    }

    @Test
    void noOverloadNoShift() {
        var assigns = List.of(new WorkloadCalculator.Assign(1, 100, MON, FRI, new BigDecimal("10"), "P2", 0));
        var shifts = calc.levelPreview(assigns, Map.of(100L, new BigDecimal("40")), Map.of(), MON, FRI);
        assertTrue(shifts.isEmpty());
    }
}