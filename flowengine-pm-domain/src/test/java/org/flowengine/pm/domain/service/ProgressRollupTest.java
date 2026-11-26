package org.flowengine.pm.domain.service;

import org.flowengine.pm.domain.model.entity.PmTask;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 进度汇总单测（20261127-chenweihua）：加权/等权/只汇总叶子/包络
 */
@Tag("dev")
class ProgressRollupTest {

    private final ProgressRollup rollup = new ProgressRollup();

    private PmTask task(long id, Long parent, int level, String est, int progress, LocalDate start, LocalDate end) {
        PmTask t = new PmTask();
        t.setId(id);
        t.setParentId(parent);
        t.setLevel(level);
        t.setEstimatedHours(new BigDecimal(est));
        t.setProgress(progress);
        t.setPlannedStart(start);
        t.setPlannedEnd(end);
        return t;
    }

    @Test
    void weightedByEstimatedHours() {
        // 父1：子2(估时30,进度100) + 子3(估时10,进度0) → (30×100+10×0)/40 = 75
        var tasks = List.of(
                task(1, null, 1, "40", 0, null, null),
                task(2, 1L, 2, "30", 100, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)),
                task(3, 1L, 2, "10", 0, LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 6)));
        var r = rollup.rollup(tasks);
        assertEquals(75, r.progress().get(1L));
        assertEquals(75, r.projectProgress());
    }

    @Test
    void equalWeightFallback() {
        var tasks = List.of(
                task(1, null, 1, "0", 0, null, null),
                task(2, 1L, 2, "0", 100, null, null),
                task(3, 1L, 2, "0", 0, null, null));
        var r = rollup.rollup(tasks);
        assertEquals(50, r.progress().get(1L));
    }

    @Test
    void onlyLeavesCountedNoDoubleCount() {
        // 祖父1 → 父2 → 叶3(100)；父2 自身 progress 字段不参与汇总
        var tasks = List.of(
                task(1, null, 1, "10", 0, null, null),
                task(2, 1L, 2, "10", 0, null, null),
                task(3, 2L, 3, "10", 100, null, null));
        var r = rollup.rollup(tasks);
        assertEquals(100, r.progress().get(2L));
        assertEquals(100, r.progress().get(1L));
        assertEquals(100, r.projectProgress());
    }

    @Test
    void envelopeMinMax() {
        var tasks = List.of(
                task(1, null, 1, "0", 0, null, null),
                task(2, 1L, 2, "0", 0, LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 6)),
                task(3, 1L, 2, "0", 0, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 9)));
        var r = rollup.rollup(tasks);
        assertEquals(LocalDate.of(2026, 11, 2), r.envelopeStart().get(1L));
        assertEquals(LocalDate.of(2026, 11, 9), r.envelopeEnd().get(1L));
    }

    @Test
    void emptyTree() {
        var r = rollup.rollup(List.of());
        assertEquals(0, r.projectProgress());
    }
}