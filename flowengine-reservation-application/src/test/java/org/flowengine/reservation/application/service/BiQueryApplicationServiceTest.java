package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.BiPanelVO;
import org.flowengine.reservation.domain.entity.FeRsvBiPanel;
import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;
import org.flowengine.reservation.domain.repository.FeRsvBiPanelRepository;
import org.flowengine.reservation.domain.repository.FeRsvStatSnapshotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BI 大屏取数测试。
 * 20261007-chenweihua：P5 审计补测。三个重点——
 * 比率类指标不能被截断成0（cancel_rate 原先恒为 0.00%）、
 * 全量行与部门行/服务行的 key 不能混（混了取数必错）、
 * 一个面板只查一次快照表（15 秒轮询 × 9 次查库会把设计收益全抵消）。
 */
@Tag("dev")
@DisplayName("BI 大屏取数")
class BiQueryApplicationServiceTest {

    private BiQueryApplicationService service;
    private StubPanelRepository panelRepository;
    private StubSnapshotRepository snapshotRepository;

    @BeforeEach
    void setUp() {
        panelRepository = new StubPanelRepository();
        snapshotRepository = new StubSnapshotRepository();
        service = new BiQueryApplicationService(panelRepository, snapshotRepository);
    }

    @Test
    @DisplayName("整个面板只查一次快照表")
    void panelQueriesSnapshotOnce() {
        panelRepository.panel = panel();
        snapshotRepository.rows.addAll(todayRows());

        service.panel("MAIN");

        assertEquals(1, snapshotRepository.listCalls.get(),
            "大屏 15 秒轮询一次，每次多查库都会成倍放大成事故");
    }

    @Test
    @DisplayName("cancel_rate 展示为百分数，不被截断成 0")
    void cancelRateKeepsFractionAndScalesToPercent() {
        panelRepository.panel = panel();
        // 25% 取消率：快照里存 0.25，全量行（dept=0 且 service=0）
        snapshotRepository.rows.add(row(0L, 0L, "cancel_rate", 0.25));

        BiPanelVO vo = service.panel("MAIN");

        BiPanelVO.Kpi cancel = kpi(vo, "cancelRate");
        // 原实现用 (long)承接 v，0.25 被截成 0，再除以 100 —— 恒为 0.00%
        assertEquals(25.0, (Double) cancel.getValue(), 0.01);
        assertEquals("%", cancel.getUnit());
    }

    @Test
    @DisplayName("计数类指标仍按整数展示")
    void countMetricsRenderAsInteger() {
        panelRepository.panel = panel();
        snapshotRepository.rows.add(row(0L, 0L, "book_count", 42));

        BiPanelVO vo = service.panel("MAIN");

        assertEquals(42L, kpi(vo, "bookCount").getValue());
    }

    @Test
    @DisplayName("取消率超阈值触发部门预警")
    void alertFiresWhenCancelRateHigh() {
        panelRepository.panel = panel();
        snapshotRepository.rows.add(row(100L, 0L, "cancel_rate", 0.45));

        BiPanelVO vo = service.panel("MAIN");

        assertEquals(1, vo.getAlerts().size());
        assertEquals("error", vo.getAlerts().get(0).getLevel());
        assertTrue(vo.getAlerts().get(0).getText().contains("部门 #100"));
    }

    @Test
    @DisplayName("取消率未超阈值不产生预警")
    void noAlertWhenCancelRateLow() {
        panelRepository.panel = panel();
        snapshotRepository.rows.add(row(100L, 0L, "cancel_rate", 0.05));

        BiPanelVO vo = service.panel("MAIN");

        assertTrue(vo.getAlerts().isEmpty());
    }

    @Test
    @DisplayName("全量行 deptId=0 不作为部门预警展示")
    void globalRowNotShownAsDepartmentAlert() {
        panelRepository.panel = panel();
        // 全量行取消率 100%（整体全取消），但它不是某个部门
        snapshotRepository.rows.add(row(0L, 0L, "cancel_rate", 1.0));

        BiPanelVO vo = service.panel("MAIN");

        assertTrue(vo.getAlerts().isEmpty(), "「部门 #0」不是有效预警对象");
    }

    @Test
    @DisplayName("全量行与服务行分桶，互不污染")
    void totalsAndServiceRowsDoNotMix() {
        panelRepository.panel = panel();
        // 全量 book=100，服务 7 的 book=30；两者不能加到一起变成 130
        snapshotRepository.rows.add(row(0L, 0L, "book_count", 100));
        snapshotRepository.rows.add(row(0L, 7L, "book_count", 30));

        BiPanelVO vo = service.panel("MAIN");

        assertEquals(100L, kpi(vo, "bookCount").getValue());
        assertEquals(1, vo.getRank().size());
        assertEquals(30L, vo.getRank().get(0).getValue());
    }

    @Test
    @DisplayName("趋势缺数日期补 0，折线不断线")
    void trendFillsMissingDaysWithZero() {
        panelRepository.panel = panel();
        LocalDate today = LocalDate.now();
        snapshotRepository.rows.add(row(0L, 0L, "book_count", 5, today));

        BiPanelVO vo = service.panel("MAIN");

        assertEquals(14, vo.getTrend().size());
        assertEquals(5L, vo.getTrend().get(13).getValue());
        assertEquals(0L, vo.getTrend().get(0).getValue());
    }

    @Test
    @DisplayName("排行按数值降序取前十")
    void rankSortedDescLimitedTen() {
        panelRepository.panel = panel();
        for (long i = 1; i <= 12; i++) {
            snapshotRepository.rows.add(row(0L, i, "book_count", i));
        }

        BiPanelVO vo = service.panel("MAIN");

        assertEquals(10, vo.getRank().size());
        assertEquals(12L, vo.getRank().get(0).getValue());
        assertEquals(3L, vo.getRank().get(9).getValue());
    }

    @Test
    @DisplayName("面板不存在直接报错，不返回空壳数据")
    void missingPanelFails() {
        panelRepository.panel = null;

        assertThrows(ServiceException.class, () -> service.panel("NOPE"));
    }

    @Test
    @DisplayName("KPI 环比：有昨日数据才给 trend")
    void trendOnlyWhenPreviousDayExists() {
        panelRepository.panel = panel();
        snapshotRepository.rows.add(row(0L, 0L, "book_count", 10));

        BiPanelVO vo = service.panel("MAIN");

        // 昨日无快照行时不给环比，而不是给 0%（会被读成「量掉了 100%」）
        assertEquals(null, kpi(vo, "bookCount").getTrend());
    }

    // ------------------------------------------------------------------ 夹具

    private static BiPanelVO.Kpi kpi(BiPanelVO vo, String key) {
        return vo.getKpis().stream().filter(k -> key.equals(k.getKey())).findFirst().orElseThrow();
    }

    private static FeRsvBiPanel panel() {
        return new FeRsvBiPanel().setId(1L).setCode("MAIN").setName("预约总览");
    }

    /** 当日一组典型快照行：全量 + 一个部门 + 一个服务 */
    private static List<FeRsvStatSnapshot> todayRows() {
        List<FeRsvStatSnapshot> rows = new ArrayList<>();
        rows.add(row(0L, 0L, "book_count", 10));
        rows.add(row(0L, 0L, "done_count", 6));
        rows.add(row(100L, 0L, "cancel_rate", 0.1));
        return rows;
    }

    private static FeRsvStatSnapshot row(Long deptId, Long serviceId, String metricKey, Object v) {
        return row(deptId, serviceId, metricKey, v, LocalDate.now());
    }

    private static FeRsvStatSnapshot row(Long deptId, Long serviceId, String metricKey,
                                          Object v, LocalDate date) {
        return new FeRsvStatSnapshot()
                .setId((long) (date.toEpochDay() + deptId + serviceId))
                .setSnapshotDate(date)
                .setPeriod("daily")
                .setDeptId(deptId)
                .setSceneId(0L)
                .setServiceId(serviceId)
                .setBizForm("booking")
                .setMetricKey(metricKey)
                .setMetricValue("{\"v\":" + v + "}");
    }

    private static class StubPanelRepository implements FeRsvBiPanelRepository {

        FeRsvBiPanel panel;

        @Override
        public FeRsvBiPanel selectById(Long id) {
            return panel;
        }

        @Override
        public FeRsvBiPanel selectByCode(String code) {
            return panel;
        }

        @Override
        public int insert(FeRsvBiPanel panel) {
            return 1;
        }

        @Override
        public int update(FeRsvBiPanel panel) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }
    }

    private static class StubSnapshotRepository implements FeRsvStatSnapshotRepository {

        final List<FeRsvStatSnapshot> rows = new ArrayList<>();
        final AtomicInteger listCalls = new AtomicInteger();

        @Override
        public void upsert(FeRsvStatSnapshot snapshot) {
            // 不参与本测试
        }

        @Override
        public List<FeRsvStatSnapshot> listByPeriod(LocalDate dateFrom, LocalDate dateTo,
                                                     String period, String metricKey) {
            listCalls.incrementAndGet();
            return rows;
        }
    }
}