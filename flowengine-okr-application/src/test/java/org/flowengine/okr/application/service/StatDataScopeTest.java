package org.flowengine.okr.application.service;

import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.domain.common.PageResult;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统计看板的数据权限接线测试（方案 §4 M10）。
 *
 * <p>20261010-chenweihua：<b>看板是越权读收益最高的地方</b>——
 * 它把全量数据聚合成几个数字，一个没接权限的看板等于给所有人开了一份
 * 全公司数据摘要，而且因为输出是聚合结果，泄密比明细列表更隐蔽、
 * 更难在 code review 里被看出来。
 *
 * <p>本组测试覆盖五条经 {@code scopedKeyResults} 的端点
 * （radar / distribution / quality / export），以及单独取数的 alignmentTree。
 *
 * <p>20261110-chenweihua：新增的两个跨周期/逐周趋势端点（trend、objectiveTrend）
 * 同样在本组登记，因为它们都从 {@code scopedKeyResults} 取数：趋势端点最容易出的
 * 越权形态不是「多返回一个字段」，而是「横轴多几个点、每个点都是别人的数字」。
 *
 * <p>本组还固定一个容易忽略的口径要求：<b>未了结阻塞数必须与可见 KR 同范围</b>。
 * 原先 quality 直接用 {@code selectOpenByCycle(cycleId, deptId)}，那个查询没有
 * 任何权限约束，于是会出现「信心度样本 3 条、未了结阻塞 47 个」这种自相矛盾的组合。
 */
@Tag("dev")
@DisplayName("统计看板数据权限接线")
class StatDataScopeTest {

    private static final Long MY_DEPT = 100L;
    private static final Long OTHER_DEPT = 200L;
    private static final Long MY_USER = 7L;

    private Stubs.Cycles cycles;
    private Stubs.Objectives objectives;
    private Stubs.KeyResults keyResults;
    private Stubs.Scores scores;
    private Stubs.Blockers blockers;
    private Stubs.Checkins checkins;

    @BeforeEach
    void setUp() {
        cycles = new Stubs.Cycles();
        objectives = new Stubs.Objectives();
        keyResults = new Stubs.KeyResults();
        scores = new Stubs.Scores();
        blockers = new Stubs.Blockers();
        checkins = new Stubs.Checkins();

        // start_date 在库里是 NOT NULL；trend 按它排序、objectiveWeeklyTrend 按它铺周次格子，
        // 这里给一个「四周前开始」的周期，使逐周曲线能出多个点（未来周次不出点）
        cycles.store(new FeOkrCycle().setId(100L).setCycleName("2026Q4")
                .setStatus("active").setWeekCount(13).setDelFlag("0")
                .setStartDate(LocalDate.now().minusDays(28)).setEndDate(LocalDate.now().plusDays(60)));

        // 目标 1 = 本部门（1 个 KR），目标 2 = 他部门（2 个 KR，其中一个有阻塞）
        objectives.store(objective(1L, MY_DEPT, "1"));
        objectives.store(objective(2L, OTHER_DEPT, "0"));

        keyResults.store(kr(101L, 1L, MY_DEPT, "80"));
        keyResults.store(kr(201L, 2L, OTHER_DEPT, "20"));
        keyResults.store(kr(202L, 2L, OTHER_DEPT, "30"));

        scores.store(score(101L, "80"));
        scores.store(score(201L, "20"));
        scores.store(score(202L, "30"));

        // 他部门 KR 上有 2 个未了结阻塞
        blockers.store(blocker(201L, OTHER_DEPT, "open"));
        blockers.store(blocker(202L, OTHER_DEPT, "open"));
    }

    private StatApplicationService build(OkrDataScopeResolver resolver) {
        return new StatApplicationService(cycles, objectives, keyResults,
                scores, blockers, checkins, resolver);
    }

    private FeOkrObjective objective(Long id, Long deptId, String isPublic) {
        return new FeOkrObjective().setId(id).setCycleId(100L).setTitle("O" + id)
                .setOwnerId(id + 10).setDeptId(deptId).setIsPublic(isPublic)
                .setWeight(new BigDecimal("50")).setLevel(1).setParentId(0L)
                .setStatus("active").setDelFlag("0");
    }

    private FeOkrKeyResult kr(Long id, Long objectiveId, Long deptId, String progress) {
        return new FeOkrKeyResult().setId(id).setObjectiveId(objectiveId).setCycleId(100L)
                .setTitle("KR" + id).setOwnerId(id + 1000).setDeptId(deptId)
                .setWeight(new BigDecimal("100")).setProgress(Integer.valueOf(progress))
                .setConfidence("on_track").setDelFlag("0");
    }

    private FeOkrScore score(Long krId, String value) {
        return new FeOkrScore().setId(krId).setKeyResultId(krId).setCycleId(100L)
                .setSuggestScore(new BigDecimal(value)).setDelFlag("0");
    }

    private FeOkrBlocker blocker(Long krId, Long deptId, String status) {
        return new FeOkrBlocker().setId(krId + 5000).setKeyResultId(krId).setCycleId(100L)
                .setDeptId(deptId).setTitle("B" + krId).setStatus(status).setDelFlag("0");
    }

    /** 周卡：cycle_week 为真实周次（日卡恒为 0，本组不涉及） */
    private void weekCard(Long krId, int week, String currentValue) {
        checkins.store(new FeOkrCheckin().setId(krId * 100 + week).setKeyResultId(krId)
                .setCycleId(100L).setCycleWeek(week).setGranularity("week")
                .setCurrentValue(new BigDecimal(currentValue))
                .setConfidence("on_track").setDelFlag("0"));
    }

    @Nested
    @Tag("dev")
    @DisplayName("部门受限的登录人")
    class DeptScoped {

        @Test
        @Tag("dev")
        @DisplayName("🔴 radar 只统计本部门的 KR（样本量 = 1，不是 3）")
        void radarShouldOnlyCountVisibleKrs() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            StatApplicationService.RadarData data = service.radar(100L, null);
            assertEquals(1, data.keyResultCount(),
                    "看板必须只统计可见 KR；这里应该是 1 而不是 3");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 distribution 只覆盖可见 KR 的分数")
        void distributionShouldOnlyCoverVisibleKrs() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            Map<String, Integer> dist = service.distribution(100L, null);
            int total = dist.values().stream().mapToInt(Integer::intValue).sum();
            assertEquals(1, total, "分布总数应等于可见 KR 数");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 quality 的未了结阻塞数与可见 KR 同范围（不能出现样本 1 条、阻塞 2 个）")
        void qualityBlockerCountMustMatchVisibleKrs() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            StatApplicationService.QualityData data = service.quality(100L, null);
            assertEquals(1, data.keyResultCount(), "只统计本部门 KR");
            assertEquals(0, data.openBlockerCount(),
                    "本部门 KR 上没有阻塞；他部门的 2 个阻塞不能被算进来");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 export 只导出可见 KR")
        void exportShouldOnlyContainVisibleKrs() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            List<Map<String, Object>> rows = service.exportRows(100L, null);
            assertEquals(1, rows.size(), "导出是越权读的另一个入口，必须与看板同口径");
            assertEquals(101L, rows.get(0).get("keyResultId"));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 指定别人的 deptId：返回空，而不是忽略该参数放大范围")
        void shouldRejectForeignDeptParam() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            assertEquals(0, service.radar(100L, OTHER_DEPT).keyResultCount(),
                    "传一个自己无权看的部门必须得到空结果，而不是「忽略入参看全部」");
            assertTrue(service.exportRows(100L, OTHER_DEPT).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 alignmentTree 不含他部门目标")
        void alignmentTreeShouldExcludeOtherDept() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            List<StatApplicationService.AlignmentNode> tree = service.alignmentTree(100L);
            List<Long> ids = tree.stream().map(StatApplicationService.AlignmentNode::objectiveId).toList();
            assertTrue(ids.contains(1L), "本部门目标应在树里，实际：" + ids);
            assertTrue(!ids.contains(2L), "他部门目标不能出现在对齐树里");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 trend：每个趋势点只含可见 KR（样本 1、阻塞 0，不是 3 和 2）")
        void trendShouldOnlyCountVisibleKrs() {
            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            List<StatApplicationService.CycleTrendRow> rows = service.cycleTrend(null, null);

            assertEquals(1, rows.size(), "库里只有一个周期，趋势就一个点");
            StatApplicationService.CycleTrendRow row = rows.get(0);
            assertEquals(100L, row.cycleId().longValue());
            assertEquals(1, row.krCount(), "趋势点的 KR 样本必须是可见 KR 数 1，不能是全公司的 3");
            assertEquals(0, row.openBlockerCount(), "他部门的 2 个阻塞不能被带进趋势图");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 objectiveTrend：他部门的目标不出曲线，本部门的按可见 KR 出点")
        void objectiveWeeklyTrendShouldNotExposeForeignObjective() {
            // 补全 KR 101 的三值，使第 1 周读数 50/100 能折算成 50%（本文件的 kr() 刻意不带三值）
            FeOkrKeyResult visible = keyResults.selectById(101L);
            visible.setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"));
            weekCard(101L, 1, "50");

            StatApplicationService service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            List<StatApplicationService.WeeklyProgressRow> mine = service.objectiveWeeklyTrend(1L);
            assertFalse(mine.isEmpty(), "本部门目标必须出曲线");
            assertEquals(1, mine.get(0).cycleWeek(), "第 1 周就是曲线首点");
            assertEquals(50, mine.get(0).progress().intValue(),
                    "首点应只由本部门可见的 KR 101 算出");

            assertTrue(service.objectiveWeeklyTrend(2L).isEmpty(),
                    "他部门目标不可见 → 曲线为空，绝不能凭 objectiveId 直接查到就出数");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("deniesAll（账号无部门）")
    class DeniesAll {

        @Test
        @Tag("dev")
        @DisplayName("🔴 五个端点全部返回空，绝不退化成全公司数字")
        void allEndpointsMustReturnEmpty() {
            StatApplicationService service = build(Scopes.deptUnresolvable(MY_USER));

            assertEquals(0, service.radar(100L, null).keyResultCount());
            assertTrue(service.distribution(100L, null).values().stream().allMatch(v -> v == 0));
            assertEquals(0, service.quality(100L, null).keyResultCount());
            assertTrue(service.exportRows(100L, null).isEmpty());
            assertTrue(service.alignmentTree(100L).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 trend 行仍在但数字为空（点数由周期决定，不由权限决定）；objectiveTrend 不出曲线")
        void trendMustNotDegradeIntoCompanyWideNumbers() {
            weekCard(101L, 1, "50");
            StatApplicationService service = build(Scopes.deptUnresolvable(MY_USER));

            List<StatApplicationService.CycleTrendRow> rows = service.cycleTrend(null, null);
            assertEquals(1, rows.size(), "拿不到部门不等于「没有周期」，横轴照常出点");
            StatApplicationService.CycleTrendRow row = rows.get(0);
            assertEquals(0, row.krCount());
            assertNull(row.avgScore(), "无数据必须是 null，补成 0 会被读成「这季度打了 0 分」");
            assertNull(row.achievementRate());
            assertNull(row.checkinRate());
            assertEquals(0, row.openBlockerCount());

            assertTrue(service.objectiveWeeklyTrend(1L).isEmpty(),
                    "无部门账号看不到任何 KR，逐周曲线必须整体为空");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("全公司权限")
    class Permissive {

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位：统计覆盖全部 KR（样本 3）")
        void shouldCoverAllKrs() {
            StatApplicationService service = build(Scopes.permissive());

            assertEquals(3, service.radar(100L, null).keyResultCount());
            assertEquals(3, service.exportRows(100L, null).size());
        }

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位下仍保留「已放弃子树排除」等原有口径")
        void shouldStillExcludeAbandoned() {
            objectives.store(objective(3L, MY_DEPT, "0").setStatus("abandoned"));
            keyResults.store(kr(301L, 3L, MY_DEPT, "50"));
            StatApplicationService service = build(Scopes.permissive());

            assertEquals(3, service.radar(100L, null).keyResultCount(),
                    "放弃的目标整棵子树都要排除，这与数据权限是两条独立规则");
        }

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位：trend 覆盖全部 KR（样本 3、阻塞 2），objectiveTrend 能出曲线")
        void trendShouldCoverAllKrsWhenPermissive() {
            StatApplicationService service = build(Scopes.permissive());

            StatApplicationService.CycleTrendRow row = service.cycleTrend(null, null).get(0);
            assertEquals(3, row.krCount(), "全公司视角的趋势点样本是 3");
            assertEquals(2, row.openBlockerCount(), "全公司视角能看到那两个他部门阻塞");

            List<StatApplicationService.WeeklyProgressRow> weeks = service.objectiveWeeklyTrend(2L);
            assertFalse(weeks.isEmpty(), "ALL 档位应能看到他部门目标的曲线");
            assertTrue(weeks.stream().allMatch(w -> w.progress() == null),
                    "该目标一条周卡都没有 → 逐周进度全程为 null，而不是画一条 0% 平线");
            assertTrue(weeks.stream().noneMatch(w -> w.weekStart().isAfter(LocalDate.now())),
                    "未来周次不出点");
        }
    }

    /** 本文件自带最小桩，避免共享桩偷偷放宽条件 */
    private static final class Stubs {

        private static final class Cycles implements FeOkrCycleRepository {
            private final List<FeOkrCycle> store = new ArrayList<>();
            void store(FeOkrCycle c) { store.add(c); }
            @Override public FeOkrCycle selectById(Long id) {
                return store.stream().filter(c -> id.equals(c.getId())).findFirst().orElse(null);
            }
            @Override public FeOkrCycle selectCurrent() { return null; }
            @Override public PageResult<FeOkrCycle> selectPage(int p, int s, String st, String kw) {
                return PageResult.empty(p, s);
            }
            @Override public List<FeOkrCycle> selectAll() { return List.copyOf(store); }
            @Override public Long insert(FeOkrCycle c) { store.add(c); return c.getId(); }
            @Override public int update(FeOkrCycle c) { return 1; }
            @Override public int deleteById(Long id) { return 1; }
            @Override public int clearCurrentExcept(Long keepId) { return 0; }
        }

        private static final class Objectives implements FeOkrObjectiveRepository {
            private final List<FeOkrObjective> store = new ArrayList<>();
            void store(FeOkrObjective o) { store.add(o); }
            @Override public FeOkrObjective selectById(Long id) {
                return store.stream().filter(o -> id.equals(o.getId())).findFirst().orElse(null);
            }
            @Override public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
                return store.stream().filter(o -> ids.contains(o.getId())).toList();
            }
            @Override public List<FeOkrObjective> selectByCycleId(Long cycleId) {
                return store.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
            }
            @Override public List<FeOkrObjective> selectByCycleAndOwner(Long c, Long o) { return List.of(); }
            @Override public List<FeOkrObjective> selectByCycleAndDept(Long c, Collection<Long> d) { return List.of(); }
            @Override public List<FeOkrObjective> selectByParentId(Long p) { return List.of(); }
            @Override public PageResult<FeOkrObjective> selectPage(int p, int s, Long c, Long ow,
                                                                   Long d, String st, String kw,
                                                                   Long scopeUserId,
                                                                   Collection<Long> collaboratorObjectiveIds) {
                return PageResult.empty(p, s);
            }
            @Override public Long insert(FeOkrObjective o) { return o.getId(); }
            @Override public int update(FeOkrObjective o) { return 1; }
            @Override public int deleteById(Long id) { return 1; }
            @Override public long countByCycleAndOwner(Long c, Long o) { return 0; }
            @Override public List<Long> selectDistinctDeptIds() { return List.of(); }
        }

        private static final class KeyResults implements FeOkrKeyResultRepository {
            private final List<FeOkrKeyResult> store = new ArrayList<>();
            void store(FeOkrKeyResult k) { store.add(k); }
            @Override public FeOkrKeyResult selectById(Long id) {
                return store.stream().filter(k -> id.equals(k.getId())).findFirst().orElse(null);
            }
            @Override public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
                return store.stream().filter(k -> ids.contains(k.getId())).toList();
            }
            @Override public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
                return store.stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
            }
            @Override public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> ids) {
                return store.stream().filter(k -> ids.contains(k.getObjectiveId())).toList();
            }
            @Override public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
                return store.stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
            }
            @Override public PageResult<FeOkrKeyResult> selectPage(int p, int s, Long c, Long o,
                                                                   Long ow, String st, String kw) {
                return PageResult.empty(p, s);
            }
            @Override public Long insert(FeOkrKeyResult k) { return k.getId(); }
            @Override public int update(FeOkrKeyResult k) { return 1; }
            @Override public int deleteById(Long id) { return 1; }
            @Override public long countByObjectiveId(Long o) { return 0; }
        }

        private static final class Scores implements FeOkrScoreRepository {
            private final List<FeOkrScore> store = new ArrayList<>();
            void store(FeOkrScore s) { store.add(s); }
            @Override public FeOkrScore selectById(Long id) {
                return store.stream().filter(s -> id.equals(s.getId())).findFirst().orElse(null);
            }
            @Override public List<FeOkrScore> selectByCycleId(Long cycleId) {
                return store.stream().filter(s -> cycleId.equals(s.getCycleId())).toList();
            }
            @Override public FeOkrScore selectByKeyResultId(Long krId) {
                return store.stream().filter(s -> krId.equals(s.getKeyResultId())).findFirst().orElse(null);
            }
            @Override public List<FeOkrScore> selectByKeyResultIds(Collection<Long> ids) {
                return store.stream().filter(s -> ids.contains(s.getKeyResultId())).toList();
            }
            @Override public PageResult<FeOkrScore> selectPage(int p, int s, Long c, String t, Long d) {
                return PageResult.empty(p, s);
            }
            @Override public Long insert(FeOkrScore s) { return s.getId(); }
            @Override public int update(FeOkrScore s) { return 1; }
            @Override public int deleteById(Long id) { return 1; }
            @Override public int deleteByKeyResultId(Long krId) { return 1; }
        }

        private static final class Blockers implements FeOkrBlockerRepository {
            private final List<FeOkrBlocker> store = new ArrayList<>();
            void store(FeOkrBlocker b) { store.add(b); }
            @Override public FeOkrBlocker selectById(Long id) {
                return store.stream().filter(b -> id.equals(b.getId())).findFirst().orElse(null);
            }
            @Override public List<FeOkrBlocker> selectByKeyResultId(Long krId) {
                return store.stream().filter(b -> krId.equals(b.getKeyResultId())).toList();
            }
            @Override public List<FeOkrBlocker> selectByKeyResultIds(Collection<Long> ids) {
                return store.stream().filter(b -> ids.contains(b.getKeyResultId())).toList();
            }
            @Override public List<FeOkrBlocker> selectOpenByCycle(Long cycleId, Long deptId) {
                return store.stream()
                        .filter(b -> cycleId.equals(b.getCycleId()))
                        .filter(b -> deptId == null || deptId.equals(b.getDeptId()))
                        .filter(b -> "open".equals(b.getStatus()) || "resolving".equals(b.getStatus()))
                        .toList();
            }
            @Override public PageResult<FeOkrBlocker> selectPage(int p, int s, Long c, Long k,
                                                                 String st, String sv) {
                return PageResult.empty(p, s);
            }
            @Override public Long insert(FeOkrBlocker b) { return b.getId(); }
            @Override public int update(FeOkrBlocker b) { return 1; }
            @Override public int deleteById(Long id) { return 1; }
        }

        private static final class Checkins implements FeOkrCheckinRepository {
            private final List<FeOkrCheckin> store = new ArrayList<>();
            void store(FeOkrCheckin c) { store.add(c); }
            @Override public FeOkrCheckin selectById(Long id) { return null; }
            @Override public List<FeOkrCheckin> selectByKeyResultId(Long krId) { return List.of(); }
            @Override public FeOkrCheckin selectByKrAndWeek(Long krId, Integer w) { return null; }
            @Override public List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> ids) {
                return store.stream().filter(c -> ids.contains(c.getKeyResultId())).toList();
            }
            @Override public List<FeOkrCheckin> selectByCycleAndWeek(Long c, Integer w) { return List.of(); }
            @Override public PageResult<FeOkrCheckin> selectPage(int p, int s, Long c, Long k, Long o,
                                                                 Collection<Long> visibleKeyResultIds) {
                return PageResult.empty(p, s);
            }
            @Override public Long insert(FeOkrCheckin c) { return c.getId(); }
            @Override public int update(FeOkrCheckin c) { return 1; }
            @Override public int deleteById(Long id) { return 1; }
        }
    }
}
