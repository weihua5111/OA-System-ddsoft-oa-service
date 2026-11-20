package org.flowengine.oaproject.task.domain.ct.scheduling;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：CPM 计算器单测（ct 重构 T0-06，经典网络图用例）
 */
@Tag("dev")
class CpmCalculatorTest {

    private Map<Long, CpmCalculator.Result> index(List<CpmCalculator.Result> results) {
        return results.stream().collect(Collectors.toMap(CpmCalculator.Result::taskId, Function.identity()));
    }

    @Test
    void classicNetworkCriticalPath() {
        // A(3)→B(4)→D(2)；A→C(2)→D。关键路径 A-B-D=9 天，C 浮动 2 天
        List<CpmCalculator.Node> nodes = List.of(
                new CpmCalculator.Node(1, 3), new CpmCalculator.Node(2, 4),
                new CpmCalculator.Node(3, 2), new CpmCalculator.Node(4, 2));
        List<CpmCalculator.Edge> edges = List.of(
                new CpmCalculator.Edge(1, 2, "FS", 0),
                new CpmCalculator.Edge(2, 4, "FS", 0),
                new CpmCalculator.Edge(1, 3, "FS", 0),
                new CpmCalculator.Edge(3, 4, "FS", 0));
        Map<Long, CpmCalculator.Result> r = index(CpmCalculator.compute(nodes, edges));
        assertEquals(0, r.get(1L).es());
        assertEquals(3, r.get(1L).ef());
        assertEquals(3, r.get(2L).es());
        assertEquals(7, r.get(2L).ef());
        assertEquals(3, r.get(3L).es());
        assertEquals(5, r.get(3L).ef());
        assertEquals(7, r.get(4L).es());
        assertEquals(9, r.get(4L).ef());
        assertTrue(r.get(1L).critical());
        assertTrue(r.get(2L).critical());
        assertTrue(r.get(4L).critical());
        assertFalse(r.get(3L).critical());
        assertEquals(2, r.get(3L).totalFloat());
        assertEquals(2, r.get(3L).freeFloat());
        assertEquals(0, r.get(1L).totalFloat());
    }

    @Test
    void fsLagShiftsSuccessor() {
        List<CpmCalculator.Node> nodes = List.of(
                new CpmCalculator.Node(1, 2), new CpmCalculator.Node(2, 3));
        List<CpmCalculator.Edge> edges = List.of(new CpmCalculator.Edge(1, 2, "FS", 2));
        Map<Long, CpmCalculator.Result> r = index(CpmCalculator.compute(nodes, edges));
        assertEquals(4, r.get(2L).es());
        assertEquals(7, r.get(2L).ef());
        assertTrue(r.get(1L).critical());
        assertTrue(r.get(2L).critical());
    }

    @Test
    void ssRelation() {
        // SS 只约束开始：A 延迟开始会违反 SS，故 A 浮动为 0（关键）；
        // A 的完成浮动不受 B 约束（freeFloat 按 SS 口径 = ES_B - ES_A = 0）
        List<CpmCalculator.Node> nodes = List.of(
                new CpmCalculator.Node(1, 2), new CpmCalculator.Node(2, 5));
        List<CpmCalculator.Edge> edges = List.of(new CpmCalculator.Edge(1, 2, "SS", 0));
        Map<Long, CpmCalculator.Result> r = index(CpmCalculator.compute(nodes, edges));
        assertEquals(0, r.get(2L).es());
        assertEquals(5, r.get(2L).ef());
        assertEquals(0, r.get(1L).totalFloat());
        assertTrue(r.get(1L).critical());
        assertTrue(r.get(2L).critical());
    }

    @Test
    void ffRelation() {
        // B 完成不早于 A 完成（FF）：A(4) B(2) → B 的 EF≥4 → ES≥2
        List<CpmCalculator.Node> nodes = List.of(
                new CpmCalculator.Node(1, 4), new CpmCalculator.Node(2, 2));
        List<CpmCalculator.Edge> edges = List.of(new CpmCalculator.Edge(1, 2, "FF", 0));
        Map<Long, CpmCalculator.Result> r = index(CpmCalculator.compute(nodes, edges));
        assertEquals(2, r.get(2L).es());
        assertEquals(4, r.get(2L).ef());
    }

    @Test
    void independentNodesAllCriticalAtOwnLength() {
        List<CpmCalculator.Node> nodes = List.of(
                new CpmCalculator.Node(1, 3), new CpmCalculator.Node(2, 5));
        Map<Long, CpmCalculator.Result> r = index(CpmCalculator.compute(nodes, List.of()));
        assertEquals(0, r.get(1L).es());
        assertEquals(2, r.get(1L).totalFloat());
        assertTrue(r.get(2L).critical());
    }

    @Test
    void cycleFailsFast() {
        List<CpmCalculator.Node> nodes = List.of(
                new CpmCalculator.Node(1, 1), new CpmCalculator.Node(2, 1));
        List<CpmCalculator.Edge> edges = List.of(
                new CpmCalculator.Edge(1, 2, "FS", 0),
                new CpmCalculator.Edge(2, 1, "FS", 0));
        assertThrows(IllegalArgumentException.class, () -> CpmCalculator.compute(nodes, edges));
    }

    @Test
    void emptyInput() {
        assertTrue(CpmCalculator.compute(List.of(), List.of()).isEmpty());
    }
}