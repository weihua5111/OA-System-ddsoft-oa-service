package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("local")
class DashboardMetricRuleTest {

    @Test
    void percentDividesByZeroReturnsZero() {
        assertEquals(0.0, DashboardMetricRule.percent(5, 0));
        assertEquals(0.0, DashboardMetricRule.percent(5, -3));
    }

    @Test
    void percentRoundsToOneDecimal() {
        assertEquals(75.0, DashboardMetricRule.percent(3, 4));
        assertEquals(33.3, DashboardMetricRule.percent(1, 3));
        assertEquals(100.0, DashboardMetricRule.percent(8, 8));
        assertEquals(0.0, DashboardMetricRule.percent(0, 9));
    }

    @Test
    void coverageEmptyScopeIsFull() {
        assertEquals(100.0, DashboardMetricRule.coveragePercent(0, 0));
        assertEquals(100.0, DashboardMetricRule.coveragePercent(0, -2));
        assertEquals(60.0, DashboardMetricRule.coveragePercent(3, 5));
    }

    @Test
    void uncoveredClampsNegative() {
        assertEquals(4L, DashboardMetricRule.uncovered(10, 6));
        assertEquals(0L, DashboardMetricRule.uncovered(6, 10));
        assertEquals(0L, DashboardMetricRule.uncovered(0, 0));
    }

    @Test
    void activeStatusFilter() {
        assertFalse(DashboardMetricRule.isActiveControl("INVALID"));
        assertTrue(DashboardMetricRule.isActiveControl("ACTIVE"));
        assertTrue(DashboardMetricRule.isActiveControl(null));
        assertFalse(DashboardMetricRule.isActiveRisk("CANCELLED"));
        assertTrue(DashboardMetricRule.isActiveRisk("ACTIVE"));
    }

    @Test
    void heatmapFillsAllTwentyFiveCellsWithZeroDefault() {
        List<HeatmapCell> cells = DashboardMetricRule.fillHeatmap(List.of());
        assertEquals(25, cells.size());
        assertTrue(cells.stream().allMatch(c -> c.count() == 0L));
    }

    @Test
    void heatmapPreservesAggregatedCountsAndFillsMissing() {
        HeatmapCell hit = new HeatmapCell();
        hit.setLikelihood(3);
        hit.setImpact(4);
        hit.setCnt(7L);
        HeatmapCell outOfRange = new HeatmapCell();
        outOfRange.setLikelihood(6);
        outOfRange.setImpact(2);
        outOfRange.setCnt(99L);

        List<HeatmapCell> cells = DashboardMetricRule.fillHeatmap(List.of(hit, outOfRange));
        assertEquals(25, cells.size());
        Map<String, Long> index = cells.stream()
                .collect(Collectors.toMap(c -> c.getLikelihood() + "|" + c.getImpact(), HeatmapCell::count));
        assertEquals(7L, index.get("3|4"));
        assertFalse(index.containsKey("6|2"));
        assertEquals(0L, index.get("1|1"));
        assertEquals(0L, index.get("5|5"));
    }
}
