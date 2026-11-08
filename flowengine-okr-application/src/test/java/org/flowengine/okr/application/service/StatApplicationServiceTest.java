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
        @Override public PageResult<FeOkrCheckin> selectPage(int p, int s, Long c, Long k, Long o) {
            return PageResult.of(new ArrayList<>(rows), rows.size(), p, s);
        }
        @Override public Long insert(FeOkrCheckin c) { rows.add(c); return c.getId(); }
        @Override public int update(FeOkrCheckin c) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
    }
}
