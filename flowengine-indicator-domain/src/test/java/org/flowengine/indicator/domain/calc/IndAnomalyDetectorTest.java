package org.flowengine.indicator.domain.calc;

import org.flowengine.indicator.domain.model.IndAnomalyAlertRef;
import org.flowengine.indicator.domain.model.IndAnomalyDetectResult;
import org.flowengine.indicator.domain.model.IndAnomalyFinding;
import org.flowengine.indicator.domain.model.IndAnomalySourceRow;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 指标异常检测与归因单测（正常 / 空集 / 阈值边界 / 连续趋势 / 月份过滤）。
 * 纯领域算法对拍，不连库不起 Spring；期望值由确定性公式手推。
 */
@Tag("local")
@Tag("dev")
@DisplayName("指标异常检测与归因（IndAnomalyDetector）")
class IndAnomalyDetectorTest {

    private static final int YEAR = 2026;

    private static IndIndicator indicator(String id) {
        IndIndicator ind = new IndIndicator();
        ind.setId(id);
        ind.setName("营业收入");
        ind.setUnit("亿元");
        return ind;
    }

    private static IndAnomalySourceRow row(long id, String indicatorId, int monthNo, Double ty, Double ly, Double plan) {
        IndAnomalySourceRow row = new IndAnomalySourceRow();
        row.setId(id);
        row.setIndicatorId(indicatorId);
        row.setOrgId("HQ");
        row.setStatYear(YEAR);
        row.setMonthNo(monthNo);
        row.setTyValue(ty);
        row.setLyValue(ly);
        row.setPlanValue(plan);
        row.setTenantId("000000");
        return row;
    }

    private static IndAnomalyAlertRef alert(String id, String cycle, String level, double dev) {
        IndAnomalyAlertRef ref = new IndAnomalyAlertRef();
        ref.setId(id);
        ref.setIndicatorId("I01");
        ref.setCycle(cycle);
        ref.setLevel(level);
        ref.setDev(dev);
        return ref;
    }

    @Test
    @DisplayName("正常集：命中同比/环比/计划偏差，附带来源行与告警旁证")
    void normalDetect() {
        List<IndAnomalySourceRow> rows = new ArrayList<>();
        double[] ty = {102, 101, 100, 130, 100, 98, 95, 94, 93, 92};
        for (int m = 1; m <= 10; m += 1) {
            rows.add(row(1000L + m, "I01", m, ty[m - 1], 100.0, 100.0));
        }
        rows.add(row(1011L, "I01", 11, null, 100.0, 100.0));
        // 已删除/非在用指标的行不得参与
        rows.add(row(2000L, "I99", 4, 999.0, 100.0, 100.0));

        List<IndAnomalyAlertRef> alerts = List.of(alert("AR-I01-HQ-2026-04", "2026-04", "warn", 25.0));
        IndAnomalyDetectResult result = IndAnomalyDetector.detect(
            rows, Map.of("I01", indicator("I01")), alerts, YEAR, null, 10.0);

        assertEquals(10, result.getTotalRows());
        // 4 月突刺（同比/环比/计划均超阈值）＋ 5 月回落（环比 -23.08% 超阈值）
        assertEquals(2, result.getAnomalyCount());
        assertEquals(10.0, result.getThreshold());
        IndAnomalyFinding f = result.getItems().get(0);
        assertEquals(4, f.getMonthNo());
        assertEquals("2026-04", f.getCycle());
        assertEquals(130.0, f.getValue());
        assertEquals(30.0, f.getYoyDev());
        assertEquals(30.0, f.getMomDev());
        assertEquals(30.0, f.getPlanDev());
        assertEquals(30.0, f.getScore());
        assertEquals(1, f.getDir());
        assertEquals("点异常", f.getKind());
        assertTrue(f.getRule().contains("同比超阈值"));
        assertTrue(f.getRule().contains("环比超阈值"));
        assertTrue(f.getRule().contains("计划偏差超阈值"));
        assertEquals(1004L, f.getSource().getId());
        assertEquals(1003L, f.getPrevSource().getId());
        assertEquals(1, f.getAlerts().size());
        assertEquals("AR-I01-HQ-2026-04", f.getAlerts().get(0).getId());
        assertNotNull(f.getReason());
        assertTrue(f.getReason().contains("ind_series_value.id=1004"));
        assertTrue(f.getReason().contains("AR-I01-HQ-2026-04"));

        IndAnomalyFinding rebound = result.getItems().get(1);
        assertEquals(5, rebound.getMonthNo());
        assertEquals(-23.08, rebound.getMomDev());
        assertTrue(rebound.getRule().contains("环比超阈值"));
    }

    @Test
    @DisplayName("空集：null/空行/无来源行均返回空结果且不报错")
    void emptyInputs() {
        Map<String, IndIndicator> inds = Map.of("I01", indicator("I01"));
        IndAnomalyDetectResult r1 = IndAnomalyDetector.detect(null, inds, null, YEAR, null, 10.0);
        assertEquals(0, r1.getTotalRows());
        assertEquals(0, r1.getAnomalyCount());
        assertTrue(r1.getItems().isEmpty());

        IndAnomalyDetectResult r2 = IndAnomalyDetector.detect(List.of(), Map.of(), List.of(), YEAR, null, 10.0);
        assertEquals(0, r2.getTotalRows());
        assertTrue(r2.getItems().isEmpty());

        List<IndAnomalySourceRow> allNull = List.of(
            row(1L, "I01", 1, null, 100.0, 100.0),
            row(2L, "I01", 2, null, null, null));
        IndAnomalyDetectResult r3 = IndAnomalyDetector.detect(allNull, inds, List.of(), YEAR, null, 10.0);
        assertEquals(0, r3.getTotalRows());
        assertTrue(r3.getItems().isEmpty());
    }

    @Test
    @DisplayName("阈值边界：恰好等于阈值命中，略高于阈值不命中")
    void thresholdBoundary() {
        List<IndAnomalySourceRow> rows = List.of(row(1L, "I01", 5, 110.0, 100.0, 100.0));
        Map<String, IndIndicator> inds = Map.of("I01", indicator("I01"));

        IndAnomalyDetectResult hit = IndAnomalyDetector.detect(rows, inds, List.of(), YEAR, null, 10.0);
        assertEquals(1, hit.getAnomalyCount());
        assertEquals(10.0, hit.getItems().get(0).getScore());

        IndAnomalyDetectResult miss = IndAnomalyDetector.detect(rows, inds, List.of(), YEAR, null, 10.01);
        assertEquals(0, miss.getAnomalyCount());

        assertThrows(IllegalArgumentException.class,
            () -> IndAnomalyDetector.detect(rows, inds, List.of(), YEAR, null, 0.0));
        assertThrows(IllegalArgumentException.class,
            () -> IndAnomalyDetector.detect(rows, inds, List.of(), YEAR, 13, 10.0));
    }

    @Test
    @DisplayName("连续趋势异常：连续三个月同向偏离判为集体异常，并可只回指定月份")
    void collectiveAndMonthFilter() {
        List<IndAnomalySourceRow> rows = List.of(
            row(1L, "I01", 1, 100.0, 100.0, 100.0),
            row(2L, "I01", 2, 115.0, 100.0, 100.0),
            row(3L, "I01", 3, 116.0, 100.0, 100.0),
            row(4L, "I01", 4, 117.0, 100.0, 100.0));
        Map<String, IndIndicator> inds = Map.of("I01", indicator("I01"));

        IndAnomalyDetectResult all = IndAnomalyDetector.detect(rows, inds, List.of(), YEAR, null, 10.0);
        assertEquals(3, all.getAnomalyCount());
        assertEquals("集体异常", all.getItems().get(2).getKind());
        assertEquals(3, all.getItems().get(2).getStreak());
        assertTrue(all.getItems().get(2).getRule().contains("连续趋势异常"));

        IndAnomalyDetectResult onlyApril = IndAnomalyDetector.detect(rows, inds, List.of(), YEAR, 4, 10.0);
        assertEquals(1, onlyApril.getAnomalyCount());
        assertEquals(4, onlyApril.getItems().get(0).getMonthNo());
        assertEquals(4, onlyApril.getMonthNo());
    }
}
