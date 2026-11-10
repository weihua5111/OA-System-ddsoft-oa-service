package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.repository.FeOkrBlockerRepository;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
import org.flowengine.okr.domain.common.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统计应用服务测试（方案 §4 M8，S4 验收：雷达数值与库中数据逐项一致）。
 *
 * <p>20261010-chenweihua：本测试的重点不是「算得对不对」（那由
 * {@code StatAggregatorTest} 穷举保证），而是<b>取数范围对不对</b>——
 * 统计看板出错几乎都是取错了数据：
 * <ul>
 *   <li>组织下钻时把别的部门的目标算进来了；</li>
 *   <li>把已放弃的目标计入达成率，导致分母虚高、达成率永远偏低；</li>
 *   <li>未评分的 KR 被当成 0 分，把达成率整体拉垮。</li>
 * </ul>
 */
@Tag("dev")
@DisplayName("统计应用服务")
class StatApplicationServiceTest {

    private StubCycleRepository cycleRepo;
    private StubObjectiveRepository objectiveRepo;
    private StubKeyResultRepository krRepo;
    private StubScoreRepository scoreRepo;
    private StubBlockerRepository blockerRepo;
    private StubCheckinRepository checkinRepo;
    private StatApplicationService service;

    @BeforeEach
    void setUp() {
        cycleRepo = new StubCycleRepository();
        objectiveRepo = new StubObjectiveRepository();
        krRepo = new StubKeyResultRepository();
        scoreRepo = new StubScoreRepository();
        blockerRepo = new StubBlockerRepository();
        checkinRepo = new StubCheckinRepository();
        service = new StatApplicationService(cycleRepo, objectiveRepo, krRepo,
                scoreRepo, blockerRepo, checkinRepo,
                // 20261010-chenweihua：本类测取数口径（放弃子树、部门下钻、未评分处理），
                // 数据权限不该干扰，故给 ALL 档位。权限接线由 StatDataScopeTest 单独覆盖。
                Scopes.permissive());

        cycleRepo.store(new FeOkrCycle().setId(100L).setCycleName("2026 Q4")
                .setStatus("active").setWeekCount(13).setDelFlag("0"));
    }

    private FeOkrObjective objective(Long id, Long deptId, String status, String weight) {
        FeOkrObjective o = new FeOkrObjective().setId(id).setCycleId(100L)
                .setTitle("O" + id).setOwnerId(1L).setDeptId(deptId)
                .setWeight(weight == null ? null : new BigDecimal(weight))
                .setLevel(1).setParentId(0L)
                .setStatus(status).setDelFlag("0");
        objectiveRepo.store(o);
        return o;
    }

    private FeOkrKeyResult kr(Long id, Long objectiveId, Long deptId, String weight, Integer progress) {
        FeOkrKeyResult k = new FeOkrKeyResult().setId(id).setObjectiveId(objectiveId)
                .setCycleId(100L).setTitle("KR" + id).setOwnerId(1L).setDeptId(deptId)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                .setWeight(weight == null ? null : new BigDecimal(weight))
                .setProgress(progress)
                .setConfidence("on_track")
                .setStatus("active").setDelFlag("0");
        krRepo.store(k);
        return k;
    }

    private void score(Long krId, String suggest, String fin) {
        FeOkrScore s = new FeOkrScore().setId(krId * 10).setCycleId(100L)
                .setKeyResultId(krId).setTargetType("key_result")
                .setSuggestScore(suggest == null ? null : new BigDecimal(suggest))
                .setFinalScore(fin == null ? null : new BigDecimal(fin))
                .setOwnerId(1L).setDeptId(10L)
                .setLockedFlag("0").setDelFlag("0");
        scoreRepo.store(s);
    }

    @Nested
    @Tag("dev")
    @DisplayName("雷达聚合（取数范围）")
    class Radar {

        @Test
        @Tag("dev")
        @DisplayName("某周期全量：五个维度均按 KR 加权算出，非空")
        void shouldAggregateAllDimensions() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "50", 80);
            kr(201L, 300L, 10L, "50", 60);
            score(200L, "0.8", "0.8");
            score(201L, "0.6", "0.6");

            StatApplicationService.RadarData radar = service.radar(100L, null);

            assertNotNull(radar.dimensions());
            assertEquals(5, radar.dimensions().size(), "雷达应有 5 个维度，实际：" + radar.dimensions().keySet());
            assertNotNull(radar.dimensions().get("achievementRate"), "达成率不应为 null");
            assertEquals(0, new BigDecimal("0.7").compareTo(radar.dimensions().get("achievementRate")),
                    "达成率应为 (0.8+0.6)/2 = 0.7，实际：" + radar.dimensions().get("achievementRate"));
        }

        @Test
        @Tag("dev")
        @DisplayName("组织下钻：只统计该部门的目标/KR，不含其他部门")
        void shouldFilterByDeptWhenDrillingDown() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "50", 100);
            score(200L, "1.0", "1.0");

            // 另一个部门的目标，分数很差，绝不能被算进来
            objective(301L, 20L, "active", "100");
            kr(201L, 301L, 20L, "50", 0);
            score(201L, "0.0", "0.0");

            StatApplicationService.RadarData radar = service.radar(100L, 10L);

            assertEquals(0, BigDecimal.ONE.compareTo(radar.dimensions().get("achievementRate")),
                    "部门 10 只有 1.0 的 KR，达成率应为 1.0（若含部门 20 会变成 0.5），实际："
                            + radar.dimensions().get("achievementRate"));
        }

        @Test
        @Tag("dev")
        @DisplayName("已放弃的目标不计入统计（分母虚高会让达成率永远偏低）")
        void shouldExcludeAbandonedObjective() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "100", 100);
            score(200L, "1.0", "1.0");

            objective(301L, 10L, "abandoned", "100");
            kr(201L, 301L, 10L, "100", 0);
            score(201L, "0.0", "0.0");

            StatApplicationService.RadarData radar = service.radar(100L, null);

            assertEquals(0, BigDecimal.ONE.compareTo(radar.dimensions().get("achievementRate")),
                    "已放弃目标不应拉低达成率，实际：" + radar.dimensions().get("achievementRate"));
        }

        @Test
        @Tag("dev")
        @DisplayName("无任何评分 → 达成率维度为 null（无数据），不是 0")
        void shouldReturnNullDimensionWhenNoScore() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "50", null);

            StatApplicationService.RadarData radar = service.radar(100L, null);

            assertNull(radar.dimensions().get("achievementRate"),
                    "无数据必须返回 null，返回 0 会被读成「达成极差」");
        }

        @Test
        @Tag("dev")
        @DisplayName("周期内无 KR → 不抛异常，返回全 null 维度")
        void shouldNotThrowWhenCycleEmpty() {
            StatApplicationService.RadarData radar = service.radar(100L, null);

            assertNotNull(radar);
            for (Map.Entry<String, BigDecimal> e : radar.dimensions().entrySet()) {
                assertNull(e.getValue(), e.getKey() + " 应为 null");
            }
        }

        @Test
        @Tag("dev")
        @DisplayName("周期不存在 → 抛业务异常（不静默返回空图）")
        void shouldThrowWhenCycleMissing() {
            assertThrows(ServiceException.class, () -> service.radar(999L, null));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("达成分布")
    class Distribution {

        @Test
        @Tag("dev")
        @DisplayName("按三档分桶 + unscored 单列，总数 = KR 数")
        void shouldDistributeByLevel() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 90); score(200L, "0.9", "0.9");
            kr(201L, 300L, 10L, "1", 50); score(201L, "0.5", "0.5");
            kr(202L, 300L, 10L, "1", 10); score(202L, "0.1", "0.1");
            kr(203L, 300L, 10L, "1", null); score(203L, null, null);

            Map<String, Integer> dist = service.distribution(100L, null);

            assertEquals(1, dist.get("excellent"));
            assertEquals(1, dist.get("good"));
            assertEquals(1, dist.get("poor"));
            assertEquals(1, dist.get("unscored"));
        }

        @Test
        @Tag("dev")
        @DisplayName("已放弃目标的 KR 不计入分布")
        void shouldExcludeAbandonedFromDistribution() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 90); score(200L, "0.9", "0.9");

            objective(301L, 10L, "abandoned", "100");
            kr(201L, 301L, 10L, "1", 0); score(201L, "0.0", "0.0");

            Map<String, Integer> dist = service.distribution(100L, null);

            assertEquals(1, dist.get("excellent"));
            assertEquals(0, dist.get("poor"), "已放弃目标下的 KR 不应出现在分布里");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("质量分析（信心度 + 阻塞）")
    class Quality {

        @Test
        @Tag("dev")
        @DisplayName("信心度分布取自最新打卡，而非 KR 上的冗余列")
        void shouldUseLatestCheckinConfidence() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 80);
            // KR 上的 confidence 是冗余列，故意设为 on_track
            // 而打卡记录里最新一次是 off_track —— 应以后者为准
            checkinRepo.store(new FeOkrCheckin().setId(1L).setKeyResultId(200L)
                    .setCycleWeek(1).setConfidence("on_track").setDelFlag("0"));
            checkinRepo.store(new FeOkrCheckin().setId(2L).setKeyResultId(200L)
                    .setCycleWeek(2).setConfidence("off_track").setDelFlag("0"));

            Map<String, Integer> dist = service.quality(100L, null).confidenceDistribution();

            assertEquals(1, dist.get("off_track"), "应取最新一次打卡的信心度");
            assertEquals(0, dist.get("on_track"));
        }

        @Test
        @Tag("dev")
        @DisplayName("未了结阻塞数（风险看板口径）")
        void shouldCountOpenBlockers() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 80);
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L).setCycleId(100L)
                    .setDeptId(10L).setStatus("open").setSeverity("high").setEscalated("0").setDelFlag("0"));
            blockerRepo.store(new FeOkrBlocker().setId(2L).setKeyResultId(200L).setCycleId(100L)
                    .setDeptId(10L).setStatus("resolved").setSeverity("low").setEscalated("0").setDelFlag("0"));

            StatApplicationService.QualityData q = service.quality(100L, null);

            assertEquals(1, q.openBlockerCount(), "只应统计未了结的阻塞");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("对齐树")
    class AlignmentTree {

        @Test
        @Tag("dev")
        @DisplayName("按 parent_id 组装父子层级，父在前子在后")
        void shouldBuildHierarchy() {
            FeOkrObjective parent = objective(300L, 10L, "active", "100");
            FeOkrObjective child = new FeOkrObjective().setId(301L).setCycleId(100L)
                    .setTitle("子目标").setOwnerId(1L).setDeptId(10L)
                    .setLevel(2).setParentId(300L)
                    .setStatus("active").setDelFlag("0");
            objectiveRepo.store(child);

            List<StatApplicationService.AlignmentNode> tree = service.alignmentTree(100L);

            assertEquals(1, tree.size(), "应只有 1 个根节点");
            assertEquals(300L, tree.get(0).objectiveId());
            assertEquals(1, tree.get(0).children().size());
            assertEquals(301L, tree.get(0).children().get(0).objectiveId());
        }

        @Test
        @Tag("dev")
        @DisplayName("父目标被放弃时子树一并不可见（避免孤儿节点浮在顶层）")
        void shouldDropOrphanWhenParentAbandoned() {
            objective(300L, 10L, "abandoned", "100");
            FeOkrObjective child = new FeOkrObjective().setId(301L).setCycleId(100L)
                    .setTitle("子目标").setOwnerId(1L).setDeptId(10L)
                    .setLevel(2).setParentId(300L)
                    .setStatus("active").setDelFlag("0");
            objectiveRepo.store(child);

            List<StatApplicationService.AlignmentNode> tree = service.alignmentTree(100L);

            assertTrue(tree.isEmpty(),
                    "父已放弃时子节点不应作为顶层节点浮现，实际：" + tree.size() + " 个根");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("导出（方案 §4 M8「导出」）")
    class Export {

        @Test
        @Tag("dev")
        @DisplayName("逐 KR 一行，含目标/部门/权重/分数/档位，未评分的分数列为 null")
        void shouldExportOneRowPerKeyResult() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "60", 90); score(200L, "0.9", "0.9");
            kr(201L, 300L, 10L, "40", null); score(201L, null, null);

            List<Map<String, Object>> rows = service.exportRows(100L, null);

            assertEquals(2, rows.size(), "每个 KR 一行");
            Map<String, Object> first = rows.get(0);
            assertEquals(200L, first.get("keyResultId"));
            assertEquals("KR200", first.get("keyResultTitle"));
            assertEquals(300L, first.get("objectiveId"));
            assertEquals("O300", first.get("objectiveTitle"));
            assertEquals(10L, first.get("deptId"));
            assertNotNull(first.get("effectiveScore"));
            // 未出分那行分数必须为 null，不能是 0（否则导出后被当成「得了 0 分」）
            assertNull(rows.get(1).get("effectiveScore"),
                    "未评分行的分数应为 null，实际：" + rows.get(1).get("effectiveScore"));
            assertNull(rows.get(1).get("scoreLevel"));
        }

        @Test
        @Tag("dev")
        @DisplayName("导出遵守部门过滤与放弃目标排除")
        void shouldRespectScope() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 90);
            objective(301L, 20L, "active", "100");
            kr(201L, 301L, 20L, "1", 90);
            objective(302L, 10L, "abandoned", "100");
            kr(202L, 302L, 10L, "1", 90);

            List<Map<String, Object>> rows = service.exportRows(100L, 10L);

            assertEquals(1, rows.size(), "部门 10 且非放弃目标下应只有 1 个 KR，实际：" + rows.size());
            assertEquals(200L, rows.get(0).get("keyResultId"));
        }

        @Test
        @Tag("dev")
        @DisplayName("定稿分优先于建议分（导出的是考核口径，不是引擎口径）")
        void shouldPreferFinalScore() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 90); score(200L, "0.9", "0.6");

            List<Map<String, Object>> rows = service.exportRows(100L, null);

            assertEquals(0, new BigDecimal("0.6").compareTo((BigDecimal) rows.get(0).get("effectiveScore")),
                    "应取定稿分 0.6，实际：" + rows.get(0).get("effectiveScore"));
            assertEquals(0, new BigDecimal("0.9").compareTo((BigDecimal) rows.get(0).get("suggestScore")));
        }
    }

    /**
     * 跨周期趋势（20261110-chenweihua，「周期统计图」需求）。
     *
     * <p>这组用例只盯三件最容易出事的地方：点的<b>顺序与数量</b>（趋势图错一个点就等于错）、
     * <b>null 与 0 的区分</b>（无数据画成 0 会被读成「这季度得了 0 分」）、
     * 以及<b>与单周期视角数字一致</b>（同一个数字在两处不同，用户会认为系统不算数）。
     */
    @Nested
    @Tag("dev")
    @DisplayName("跨周期趋势 cycleTrend")
    class CycleTrend {

        /**
         * 内存桩的 setUp 只给了周期壳子且<b>没有 startDate</b>（生产库该列 NOT NULL，
         * 排序不会遇到 null）。趋势按开始日期排序，故本组用例先把周期补成带日期的形态。
         */
        @BeforeEach
        void giveCycleAStartDate() {
            cycle(100L, "2026 Q4", "active", LocalDate.of(2025, 1, 1));
        }

        private void cycle(Long id, String name, String status, LocalDate startDate) {
            cycleRepo.store(new FeOkrCycle().setId(id).setCycleName(name).setStatus(status)
                    .setStartDate(startDate).setEndDate(startDate.plusDays(90))
                    .setWeekCount(13).setDelFlag("0"));
        }

        @Test
        @Tag("dev")
        @DisplayName("按开始日期升序出点，draft/active/archived 一条不漏")
        void ascendingAndAllStatuses() {
            // HashMap 桩的遍历顺序不可依赖，正是这个不确定性要由服务层排序消掉
            cycle(3L, "2026Q3", "draft", LocalDate.of(2026, 7, 1));
            cycle(1L, "2026Q1", "archived", LocalDate.of(2026, 1, 1));
            cycle(2L, "2026Q2", "active", LocalDate.of(2026, 4, 1));

            List<StatApplicationService.CycleTrendRow> rows = service.cycleTrend(null, null);

            // @BeforeEach 里的 100 号周期开始于 2025-01-01，因此排在最前
            assertEquals(List.of("2026 Q4", "2026Q1", "2026Q2", "2026Q3"),
                    rows.stream().map(StatApplicationService.CycleTrendRow::cycleName).toList(),
                    "x 轴必须时间正序，且归档/草稿周期都要出点");
            assertEquals(List.of("active", "archived", "active", "draft"),
                    rows.stream().map(StatApplicationService.CycleTrendRow::status).toList());
            assertEquals(LocalDate.of(2026, 1, 1), rows.get(1).startDate());
            assertEquals(LocalDate.of(2026, 4, 1).plusDays(90), rows.get(2).endDate());
        }

        @Test
        @Tag("dev")
        @DisplayName("limit：默认 8、显式截断保留最近 N 个、上限 24、非正数回落默认")
        void limitDefaultTruncateAndCap() {
            for (int i = 1; i <= 30; i++) {
                // 2026 年开始，都晚于用例 @BeforeEach 里的 2025-01-01，故「最近 N 个」不含 Q4
                cycle((long) i, "P" + i, "archived", LocalDate.of(2026, 1, 1).plusDays(i));
            }

            List<StatApplicationService.CycleTrendRow> dflt = service.cycleTrend(null, null);
            assertEquals(8, dflt.size(), "limit 缺省应为 8");
            assertEquals("P23", dflt.get(0).cycleName(), "默认只保留最近 8 个周期");
            assertEquals("P30", dflt.get(7).cycleName(), "末点必须是最新周期");

            List<StatApplicationService.CycleTrendRow> two = service.cycleTrend(null, 2);
            assertEquals(2, two.size());
            assertEquals(List.of("P29", "P30"),
                    two.stream().map(StatApplicationService.CycleTrendRow::cycleName).toList());

            assertEquals(24, service.cycleTrend(null, 999).size(), "上限 24 收口，防前端传爆");
            assertEquals("P7", service.cycleTrend(null, 999).get(0).cycleName());
            assertEquals(8, service.cycleTrend(null, 0).size(), "非正数按默认处理，不是全量也不是报错");
        }

        @Test
        @Tag("dev")
        @DisplayName("与单周期视角逐字一致：趋势行的数字就是 summary / radar 的返回")
        void sameNumbersAsPerCycleView() {
            objective(300L, 10L, "active", "100");
            // KR 的 score 列喂 summary 的平均分、评分表喂雷达图的达成率：两处数据源都给值，
            // 才能证明趋势上的数字确实是从这两个方法取的，而不是自己另算了一份
            kr(200L, 300L, 10L, "50", 80).setScore(new BigDecimal("0.8"));
            kr(201L, 300L, 10L, "50", 60).setScore(new BigDecimal("0.6"));
            score(200L, "0.8", "0.8");
            score(201L, "0.6", "0.6");
            checkinRepo.store(new FeOkrCheckin().setId(1L).setKeyResultId(200L).setCycleId(100L)
                    .setCycleWeek(1).setGranularity("week").setCheckinDate(LocalDate.now())
                    .setCurrentValue(new BigDecimal("80")).setConfidence("on_track").setDelFlag("0"));

            StatApplicationService.SummaryData summary = service.summary(100L, null);
            StatApplicationService.RadarData radar = service.radar(100L, null);
            List<StatApplicationService.CycleTrendRow> rows = service.cycleTrend(null, null);
            StatApplicationService.CycleTrendRow row = rows.get(0);

            assertEquals(100L, row.cycleId().longValue());
            assertEquals(summary.objectiveCount(), row.objectiveCount());
            assertEquals(summary.krCount(), row.krCount());
            assertEquals(summary.avgScore(), row.avgScore(), "趋势图的平均分必须与看板汇总同一个数");
            assertEquals(radar.dimensions().get("achievementRate"), row.achievementRate(),
                    "趋势图的达成率必须与该周期雷达图同一个数");
            assertEquals(radar.dimensions().get("checkinRate"), row.checkinRate());
            assertEquals(radar.openBlockerCount(), row.openBlockerCount());
        }

        @Test
        @Tag("dev")
        @DisplayName("空周期出点但比率为 null：无数据不能当 0 画")
        void emptyCycleIsNullNotNullZero() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "50", 80).setScore(new BigDecimal("0.8"));
            cycle(555L, "还没开始的周期", "draft", LocalDate.of(2026, 6, 1));

            Map<Long, StatApplicationService.CycleTrendRow> byCycle =
                    service.cycleTrend(null, null).stream()
                            .collect(java.util.stream.Collectors.toMap(
                                    StatApplicationService.CycleTrendRow::cycleId, r -> r));

            StatApplicationService.CycleTrendRow empty = byCycle.get(555L);
            assertNotNull(empty, "没有任何数据的周期也要出点，否则趋势线断裂");
            assertEquals(0, empty.objectiveCount());
            assertEquals(0, empty.krCount());
            assertEquals(0, empty.openBlockerCount());
            assertNull(empty.avgScore(), "一条评分都没有应是 null，不是 0");
            assertNull(empty.achievementRate(), "没有 KR 时达成率应是 null，不是 0");
            assertNull(empty.checkinRate());

            assertNotNull(byCycle.get(100L).avgScore(), "有评分的周期才允许有平均分");
        }

        @Test
        @Tag("dev")
        @DisplayName("deptId 原样透传：部门下钻后的数字与 summary/deptId 完全一致")
        void deptIdPassedThrough() {
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", 80);
            objective(301L, 20L, "active", "100");
            kr(201L, 301L, 20L, "1", 60);

            StatApplicationService.CycleTrendRow all = service.cycleTrend(null, null).get(0);
            StatApplicationService.CycleTrendRow only10 = service.cycleTrend(10L, null).get(0);

            assertEquals(2, all.objectiveCount());
            assertEquals(2, all.krCount());
            assertEquals(1, only10.krCount(), "deptId 只筛统计分母（KR），趋势图必须与 summary 同口径");
            // 目标数不受 deptId 影响：这是 summary 的既有口径，趋势照抄而不是在这里「顺手修正」，
            // 否则同一个周期在趋势图和看板汇总上会给出两个目标数
            assertEquals(2, only10.objectiveCount());
            assertEquals(service.summary(100L, 10L).objectiveCount(), only10.objectiveCount());
            assertEquals(service.summary(100L, 10L).krCount(), only10.krCount());
            assertEquals(service.summary(100L, 10L).avgScore(), only10.avgScore());
        }
    }

    /**
     * 目标逐周进度（20261110-chenweihua，「周期统计图」需求）。
     *
     * <p>核心断言是「喂给加权算法的是截至该周的读数，不是今天的读数」：
     * 用例特意把 KR 落库的 currentValue 设成最后一周才出现的值，
     * 只要服务把当前值当成第 1 周的读数，第 1 周就不会是 null。
     */
    @Nested
    @Tag("dev")
    @DisplayName("目标逐周进度 objectiveWeeklyTrend")
    class ObjectiveWeeklyTrend {

        @Test
        @Tag("dev")
        @DisplayName("未打卡周沿用上周读数；该周之前一条周卡都没有则 null（不是 0）")
        void carriesForwardAndStartsNull() {
            cycle(4);
            objective(300L, 10L, "active", "100");
            // 落库的 currentValue=99 是「最新值」，它属于第 3 周，绝不能出现在第 1、2 周
            kr(200L, 300L, 10L, "1", null).setCurrentValue(new BigDecimal("99"));
            weekCard(200L, 3, "60");

            List<StatApplicationService.WeeklyProgressRow> rows = service.objectiveWeeklyTrend(300L);

            assertEquals(4, rows.size(), "周期 4 周且都已过去，应出 4 个点");
            assertNull(rows.get(0).progress(), "第 1 周之前没有任何周卡，进度无从计算");
            assertEquals(0, rows.get(0).checkinCount());
            assertNull(rows.get(1).progress());
            assertEquals(60, rows.get(2).progress().intValue(), "第 3 周读到 60（start 0 / target 100）");
            assertEquals(1, rows.get(2).checkinCount());
            assertEquals(60, rows.get(3).progress().intValue(), "第 4 周缺卡：沿用上周读数，不是归零");
            assertEquals(0, rows.get(3).checkinCount());
            assertEquals(3, rows.get(2).cycleWeek());
            assertEquals(start().plusDays(14), rows.get(2).weekStart(), "第 3 周起点 = 周期开始日 + 14 天");
        }

        @Test
        @Tag("dev")
        @DisplayName("中间周补卡：补的那周生效，其后的周继承，之前的周不受影响")
        void backfilledWeekTakesEffectFromThenOn() {
            cycle(4);
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", null);
            weekCard(200L, 1, "20");
            weekCard(200L, 3, "80");   // 第 3 周补卡

            List<StatApplicationService.WeeklyProgressRow> rows = service.objectiveWeeklyTrend(300L);

            assertEquals(List.of(20, 20, 80, 80),
                    rows.stream().map(StatApplicationService.WeeklyProgressRow::progress).toList());
            assertEquals(List.of(1, 0, 1, 0),
                    rows.stream().map(StatApplicationService.WeeklyProgressRow::checkinCount).toList());
        }

        @Test
        @Tag("dev")
        @DisplayName("权重和不为 1：按权重占比加权（3:1 → 75），未打卡的 KR 计 0 参与分母")
        void weightsNotSumToOne() {
            cycle(2);
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "3", null);   // 权重 3，第 1 周打满
            kr(201L, 300L, 10L, "1", null);   // 权重 1，一条卡都没有
            weekCard(200L, 1, "100");

            List<StatApplicationService.WeeklyProgressRow> rows = service.objectiveWeeklyTrend(300L);

            assertEquals(75, rows.get(0).progress().intValue(),
                    "(100×3 + 0×1) / 4 = 75：权重和不为 1 时按占比归一，不是把权重当百分比直接相加");
            assertEquals(75, rows.get(1).progress().intValue(), "第 2 周缺卡，沿用第 1 周读数");
        }

        @Test
        @Tag("dev")
        @DisplayName("权重全缺：沿用既有兜底——退化为等权平均，而不是拒绝计算")
        void allWeightsMissing() {
            cycle(1);
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, null, null);
            kr(201L, 300L, 10L, null, null);
            weekCard(200L, 1, "100");

            assertEquals(50, service.objectiveWeeklyTrend(300L).get(0).progress().intValue(),
                    "两条 KR 等权：(100 + 0) / 2 = 50");
        }

        @Test
        @Tag("dev")
        @DisplayName("晚于今天的周次不出点")
        void futureWeeksAreNotReturned() {
            cycleRepo.store(new FeOkrCycle().setId(100L).setCycleName("本季度")
                    .setStatus("active").setStartDate(LocalDate.now()).setWeekCount(13).setDelFlag("0"));
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", null);
            weekCard(200L, 1, "30");

            List<StatApplicationService.WeeklyProgressRow> rows = service.objectiveWeeklyTrend(300L);

            assertEquals(1, rows.size(), "周期从今天开始：只有第 1 周已到来，其余 12 周不该出点");
            assertEquals(1, rows.get(0).cycleWeek());
            assertEquals(30, rows.get(0).progress().intValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("日卡不占周次格子；里程碑周卡计入打卡条数（有卡就是有人报过）")
        void dayCardsSkipWeeksAndMilestoneCardsCount() {
            cycle(3);
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", null);
            // 里程碑 KR：无起止值（ProgressCalculator 缺三值按 0 计），打卡只留文字记录、不写数值
            kr(201L, 300L, 10L, "1", null).setMetricType("milestone")
                    .setStartValue(null).setTargetValue(null);
            checkinRepo.store(new FeOkrCheckin().setId(9001L).setKeyResultId(200L).setCycleId(100L)
                    .setCycleWeek(0).setGranularity("day").setCheckinDate(LocalDate.now())
                    .setCurrentValue(new BigDecimal("100")).setConfidence("on_track").setDelFlag("0"));
            weekCard(201L, 2, null);   // 里程碑周卡：没有数值

            List<StatApplicationService.WeeklyProgressRow> rows = service.objectiveWeeklyTrend(300L);

            assertNull(rows.get(0).progress(), "日卡不推进周次读数：第 1 周仍应是一条卡都没有");
            assertEquals(0, rows.get(0).checkinCount());
            assertEquals(0, rows.get(1).progress().intValue(), "有周卡但都没写数值 → 0 而不是 null");
            assertEquals(1, rows.get(1).checkinCount(), "里程碑周卡也要计入打卡条数");
        }

        @Test
        @Tag("dev")
        @DisplayName("周期未设总周数：按已有周卡的最大周次铺格，不至于画不出曲线")
        void fallsBackToMaxCheckedWeek() {
            cycleRepo.store(new FeOkrCycle().setId(100L).setCycleName("没填周数的周期")
                    .setStatus("active").setStartDate(start()).setWeekCount(0).setDelFlag("0"));
            objective(300L, 10L, "active", "100");
            kr(200L, 300L, 10L, "1", null);
            weekCard(200L, 3, "40");

            List<StatApplicationService.WeeklyProgressRow> rows = service.objectiveWeeklyTrend(300L);

            assertEquals(3, rows.size(), "周数缺失时退化到「已有周卡的最大周次」");
            assertNull(rows.get(0).progress());
            assertEquals(40, rows.get(2).progress().intValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("放弃的目标不产数；缺 id 直接拒绝")
        void abandonedOrMissingId() {
            cycle(2);
            objective(300L, 10L, "abandoned", "100");
            kr(200L, 300L, 10L, "1", null);
            weekCard(200L, 1, "50");

            assertTrue(service.objectiveWeeklyTrend(300L).isEmpty(),
                    "放弃子树不进统计，趋势图也不该为它画一条线");
            assertThrows(ServiceException.class, () -> service.objectiveWeeklyTrend(null));
            assertThrows(ServiceException.class, () -> service.objectiveWeeklyTrend(777L));
        }

        /** 周期开始日：往前推 28 天，保证前 4 周都已过去，用例不必随「今天」变化而抖动 */
        private LocalDate start() {
            return LocalDate.now().minusDays(28);
        }

        private void cycle(int weekCount) {
            cycleRepo.store(new FeOkrCycle().setId(100L).setCycleName("2026 Q4")
                    .setStatus("active").setStartDate(start()).setWeekCount(weekCount).setDelFlag("0"));
        }

        /** 周卡：cycle_week 落库（与生产同口径），value 为空即里程碑式「只报不写数」 */
        private void weekCard(Long krId, int week, String value) {
            checkinRepo.store(new FeOkrCheckin().setId(krId * 100 + week)
                    .setKeyResultId(krId).setObjectiveId(300L).setCycleId(100L)
                    .setCycleWeek(week).setGranularity("week")
                    .setCheckinDate(start().plusDays(7L * (week - 1)))
                    .setCurrentValue(value == null ? null : new BigDecimal(value))
                    .setConfidence("on_track").setDelFlag("0"));
        }
    }

    // ---------- 内存桩 ----------

    private static class StubCycleRepository implements FeOkrCycleRepository {
        final Map<Long, FeOkrCycle> byId = new HashMap<>();
        void store(FeOkrCycle c) { byId.put(c.getId(), c); }
        @Override public FeOkrCycle selectById(Long id) { return byId.get(id); }
        @Override public FeOkrCycle selectCurrent() { return null; }
        @Override public List<FeOkrCycle> selectAll() { return new ArrayList<>(byId.values()); }
        @Override public PageResult<FeOkrCycle> selectPage(int p, int s, String st, String kw) {
            return PageResult.of(new ArrayList<>(byId.values()), byId.size(), p, s);
        }
        @Override public Long insert(FeOkrCycle c) { byId.put(c.getId(), c); return c.getId(); }
        @Override public int update(FeOkrCycle c) { byId.put(c.getId(), c); return 1; }
        @Override public int deleteById(Long id) { return byId.remove(id) != null ? 1 : 0; }
        @Override public int clearCurrentExcept(Long id) { return 1; }
    }

    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        final Map<Long, FeOkrObjective> byId = new HashMap<>();
        void store(FeOkrObjective o) { byId.put(o.getId(), o); }
        @Override public FeOkrObjective selectById(Long id) { return byId.get(id); }
        @Override public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return byId.values().stream().filter(o -> ids.contains(o.getId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return byId.values().stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndOwner(Long c, Long o) { return List.of(); }
        @Override public List<FeOkrObjective> selectByCycleAndDept(Long c, Collection<Long> d) { return List.of(); }
        @Override public List<FeOkrObjective> selectByParentId(Long parentId) {
            return byId.values().stream().filter(o -> parentId.equals(o.getParentId())).toList();
        }
        @Override public PageResult<FeOkrObjective> selectPage(int p, int s, Long c, Long o, Long d,
                                                               String st, String kw,
                                                               Long scopeUserId,
                                                               java.util.Collection<Long> collaboratorObjectiveIds) {
            return PageResult.empty(p, s);
        }
        @Override public Long insert(FeOkrObjective o) { byId.put(o.getId(), o); return o.getId(); }
        @Override public int update(FeOkrObjective o) { byId.put(o.getId(), o); return 1; }
        @Override public int deleteById(Long id) { return byId.remove(id) != null ? 1 : 0; }
        @Override public long countByCycleAndOwner(Long c, Long o) { return 0; }
        @Override public List<Long> selectDistinctDeptIds() { return List.of(); }
    }

    private static class StubKeyResultRepository implements FeOkrKeyResultRepository {
        final Map<Long, FeOkrKeyResult> byId = new HashMap<>();
        void store(FeOkrKeyResult k) { byId.put(k.getId(), k); }
        @Override public FeOkrKeyResult selectById(Long id) { return byId.get(id); }
        @Override public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return byId.values().stream().filter(k -> ids.contains(k.getId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> ids) {
            return byId.values().stream().filter(k -> ids.contains(k.getObjectiveId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return byId.values().stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }
        @Override public PageResult<FeOkrKeyResult> selectPage(int p, int s, Long c, Long o, Long ow,
                                                               String st, String kw) {
            return PageResult.of(new ArrayList<>(byId.values()), byId.size(), p, s);
        }
        @Override public Long insert(FeOkrKeyResult k) { byId.put(k.getId(), k); return k.getId(); }
        @Override public int update(FeOkrKeyResult k) { byId.put(k.getId(), k); return 1; }
        @Override public int deleteById(Long id) { return byId.remove(id) != null ? 1 : 0; }
        @Override public long countByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(k -> objectiveId.equals(k.getObjectiveId())).count();
        }
    }

    private static class StubScoreRepository implements FeOkrScoreRepository {
        final Map<Long, FeOkrScore> byKr = new HashMap<>();
        void store(FeOkrScore s) { byKr.put(s.getKeyResultId(), s); }
        @Override public FeOkrScore selectById(Long id) {
            return byKr.values().stream().filter(s -> id.equals(s.getId())).findFirst().orElse(null);
        }
        @Override public List<FeOkrScore> selectByCycleId(Long cycleId) {
            return byKr.values().stream().filter(s -> cycleId.equals(s.getCycleId())).toList();
        }
        @Override public FeOkrScore selectByKeyResultId(Long keyResultId) { return byKr.get(keyResultId); }
        @Override public List<FeOkrScore> selectByKeyResultIds(Collection<Long> ids) {
            return byKr.values().stream().filter(s -> ids.contains(s.getKeyResultId())).toList();
        }
        @Override public PageResult<FeOkrScore> selectPage(int p, int s, Long c, String t, Long d) {
            return PageResult.of(new ArrayList<>(byKr.values()), byKr.size(), p, s);
        }
        @Override public Long insert(FeOkrScore s) { byKr.put(s.getKeyResultId(), s); return s.getId(); }
        @Override public int update(FeOkrScore s) { byKr.put(s.getKeyResultId(), s); return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public int deleteByKeyResultId(Long id) { return byKr.remove(id) != null ? 1 : 0; }
    }

    private static class StubBlockerRepository implements FeOkrBlockerRepository {
        final List<FeOkrBlocker> rows = new ArrayList<>();
        void store(FeOkrBlocker b) { rows.add(b); }
        @Override public FeOkrBlocker selectById(Long id) {
            return rows.stream().filter(b -> id.equals(b.getId())).findFirst().orElse(null);
        }
        @Override public List<FeOkrBlocker> selectByKeyResultId(Long id) {
            return rows.stream().filter(b -> id.equals(b.getKeyResultId())).toList();
        }
        @Override public List<FeOkrBlocker> selectByKeyResultIds(Collection<Long> ids) {
            return rows.stream().filter(b -> ids.contains(b.getKeyResultId())).toList();
        }
        @Override public List<FeOkrBlocker> selectOpenByCycle(Long cycleId, Long deptId) {
            return rows.stream()
                    .filter(b -> cycleId.equals(b.getCycleId()))
                    .filter(b -> deptId == null || deptId.equals(b.getDeptId()))
                    .filter(b -> !"resolved".equals(b.getStatus()) && !"closed".equals(b.getStatus()))
                    .toList();
        }
        @Override public PageResult<FeOkrBlocker> selectPage(int p, int s, Long c, Long k,
                                                             String st, String sv) {
            return PageResult.empty(p, s);
        }
        @Override public Long insert(FeOkrBlocker b) { rows.add(b); return b.getId(); }
        @Override public int update(FeOkrBlocker b) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
    }

    private static class StubCheckinRepository implements FeOkrCheckinRepository {
        final List<FeOkrCheckin> rows = new ArrayList<>();
        void store(FeOkrCheckin c) { rows.add(c); }
        @Override public FeOkrCheckin selectById(Long id) {
            return rows.stream().filter(c -> id.equals(c.getId())).findFirst().orElse(null);
        }
        @Override public List<FeOkrCheckin> selectByKeyResultId(Long id) {
            return rows.stream().filter(c -> id.equals(c.getKeyResultId())).toList();
        }
        @Override public FeOkrCheckin selectByKrAndWeek(Long krId, Integer week) {
            return rows.stream().filter(c -> krId.equals(c.getKeyResultId())
                    && week.equals(c.getCycleWeek())).findFirst().orElse(null);
        }
        @Override public List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> ids) {
            return rows.stream().filter(c -> ids.contains(c.getKeyResultId())).toList();
        }
        @Override public List<FeOkrCheckin> selectByCycleAndWeek(Long cycleId, Integer week) {
            return rows.stream().filter(c -> week.equals(c.getCycleWeek())).toList();
        }
        @Override public PageResult<FeOkrCheckin> selectPage(int p, int s, Long c, Long k, Long o,
                                                             Collection<Long> visibleKeyResultIds) {
            return PageResult.of(new ArrayList<>(rows), rows.size(), p, s);
        }
        @Override public Long insert(FeOkrCheckin c) { rows.add(c); return c.getId(); }
        @Override public int update(FeOkrCheckin c) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
    }
}
