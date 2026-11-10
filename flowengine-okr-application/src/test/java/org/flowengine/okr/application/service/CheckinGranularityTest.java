package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestPlanRepos;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.CheckinGranularityEnum;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 打卡粒度（周卡 / 日卡）测试。
 *
 * <p>20261110-chenweihua：本类只盯两件事，因为它们是日打卡唯一会伤到存量的地方：
 * <ol>
 *   <li><b>两套去重口径互不越界</b>——日卡不能占掉某周的周卡名额，周卡也不能挡住日卡；</li>
 *   <li><b>日卡不得把 KR 当前值冲回旧读数</b>——回写判据是打卡日期，不是「谁最后写入」。</li>
 * </ol>
 *
 * <p>桩件自带而不复用 support 包里的共享桩：共享文件同时被多个测试类依赖，
 * 往里加用例会把它们的行为一起改掉。
 */
@Tag("dev")
@DisplayName("打卡粒度（周卡/日卡）")
class CheckinGranularityTest {

    private static final Long KR_ID = 200L;
    private static final Long CYCLE_ID = 100L;

    private StubCheckinRepository checkinRepo;
    private StubKeyResultRepository krRepo;
    private CheckinApplicationService service;

    @BeforeEach
    void setUp() {
        checkinRepo = new StubCheckinRepository();
        krRepo = new StubKeyResultRepository();
        StubCycleRepository cycleRepo = new StubCycleRepository();
        // 数据权限不参与本类用例，注入 ALL 档位；接线由 CheckinTaskInterventionDataScopeTest 覆盖
        // 20261110-chenweihua：计划层空桩，本类不涉及「打卡关联计划」
        service = new CheckinApplicationService(checkinRepo, cycleRepo, krRepo,
                new StubObjectiveRepository(), Scopes.permissive(),
                OkrTestPlanRepos.noPlans(), OkrTestPlanRepos.noLinks(), Scopes.ignoreVisibility());

        cycleRepo.store(new FeOkrCycle().setId(CYCLE_ID)
                .setStartDate(LocalDate.of(2026, 1, 5))
                .setEndDate(LocalDate.of(2026, 3, 29))
                .setWeekCount(12)
                .setStatus("active"));
        krRepo.store(new FeOkrKeyResult().setId(KR_ID)
                .setObjectiveId(300L).setCycleId(CYCLE_ID).setOwnerId(1L)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(new BigDecimal("0"))
                .setTargetValue(new BigDecimal("100"))
                .setCurrentValue(new BigDecimal("30"))
                .setDelFlag("0"));
    }

    private FeOkrCheckin day(LocalDate date, String value) {
        return new FeOkrCheckin().setKeyResultId(KR_ID).setGranularity("day")
                .setCheckinDate(date).setCurrentValue(new BigDecimal(value));
    }

    private FeOkrCheckin week(int cycleWeek, LocalDate date, String value) {
        return new FeOkrCheckin().setKeyResultId(KR_ID).setCycleWeek(cycleWeek)
                .setCheckinDate(date).setCurrentValue(new BigDecimal(value));
    }

    private BigDecimal krValue() {
        return krRepo.byId.get(KR_ID).getCurrentValue();
    }

    @Nested
    @Tag("dev")
    @DisplayName("周卡回归")
    class WeekUnchanged {

        @Test
        @Tag("dev")
        @DisplayName("不传粒度按周卡处理：落库 granularity=week，周次照常生效")
        void nullGranularityMeansWeek() {
            Long id = service.submit(week(3, LocalDate.of(2026, 1, 21), "60"));

            assertEquals(1000L, id);
            FeOkrCheckin stored = checkinRepo.rows.getFirst();
            assertEquals(CheckinGranularityEnum.WEEK.getCode(), stored.getGranularity());
            assertEquals(3, stored.getCycleWeek().intValue());
            assertEquals(0, new BigDecimal("60").compareTo(krValue()));
        }

        @Test
        @Tag("dev")
        @DisplayName("显式传 week 时同周重复仍然拦住（存量语义不变）")
        void sameWeekRejected() {
            service.submit(week(3, LocalDate.of(2026, 1, 21), "60"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.submit(week(3, LocalDate.of(2026, 1, 22), "70")));
            assertTrue(ex.getMessage().contains("本周已打卡"), "实际消息：" + ex.getMessage());
            assertEquals(1, checkinRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("同周已有日卡不算重复：日卡不占周卡名额")
        void dayCardDoesNotBlockWeekCard() {
            service.submit(day(LocalDate.of(2026, 1, 21), "40"));
            // 该日卡落在第 3 周，但周卡必须还能提——否则「日打卡」会把周汇报挤掉
            service.submit(week(3, LocalDate.of(2026, 1, 22), "60"));

            assertEquals(2, checkinRepo.rows.size());
            assertEquals(0, new BigDecimal("60").compareTo(krValue()));
        }

        @Test
        @Tag("dev")
        @DisplayName("非法粒度必须拒绝并给中文提示，不能静默按周卡收下")
        void illegalGranularityRejected() {
            FeOkrCheckin c = week(3, LocalDate.of(2026, 1, 21), "60").setGranularity("daily");

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("非法打卡粒度"), "实际消息：" + ex.getMessage());
            assertTrue(ex.getMessage().contains("daily"), "提示要带上非法值本身");
            assertTrue(checkinRepo.rows.isEmpty());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("日卡去重")
    class DayDedup {

        @Test
        @Tag("dev")
        @DisplayName("同 KR 同一天重复必须拒绝")
        void sameDayRejected() {
            service.submit(day(LocalDate.of(2026, 2, 3), "40"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.submit(day(LocalDate.of(2026, 2, 3), "55")));
            assertTrue(ex.getMessage().contains("当天已打卡"), "实际消息：" + ex.getMessage());
            assertEquals(1, checkinRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("同一周不同天可以有多条日卡（这正是日打卡的意义）")
        void differentDaysInSameWeekAllowed() {
            // 2026-02-02 与 2026-02-03 同属一周
            service.submit(day(LocalDate.of(2026, 2, 2), "40"));
            service.submit(day(LocalDate.of(2026, 2, 3), "45"));

            assertEquals(2, checkinRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("日卡查重只认日期：同一天即使前端带了别的周次也算重复")
        void weekIsIgnoredForDayDedup() {
            service.submit(new FeOkrCheckin().setKeyResultId(KR_ID).setGranularity("day")
                    .setCycleWeek(5).setCheckinDate(LocalDate.of(2026, 2, 3))
                    .setCurrentValue(new BigDecimal("40")));

            // 周次不同（前端把 2/3 算成了第 4 周）但日期相同——按日粒度判重，必须拦住
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.submit(new FeOkrCheckin().setKeyResultId(KR_ID).setGranularity("day")
                            .setCycleWeek(4).setCheckinDate(LocalDate.of(2026, 2, 3))
                            .setCurrentValue(new BigDecimal("70"))));
            assertTrue(ex.getMessage().contains("当天已打卡"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("日卡不写周次格子：cycle_week 落 0，日历该周仍显示未打卡")
        void dayCardLeavesWeekCellEmpty() {
            // 连打三天日卡：漏填提醒与日历都不能因此认为「这一周已经汇报过」
            service.submit(day(LocalDate.of(2026, 2, 2), "40"));
            service.submit(day(LocalDate.of(2026, 2, 3), "45"));
            service.submit(day(LocalDate.of(2026, 2, 4), "50"));

            assertTrue(checkinRepo.rows.stream().allMatch(c -> c.getCycleWeek() == 0));
            assertFalse(service.calendar(KR_ID, 4, 4).getFirst().checked(),
                    "日卡不得占住周次格子，否则第 4 周的周卡永远打不进去、漏填提醒也会静默");
        }

        @Test
        @Tag("dev")
        @DisplayName("大小写脏值统一落成小写 code，库里取值不发散")
        void canonicalCodeStored() {
            service.submit(day(LocalDate.of(2026, 2, 2), "40").setGranularity("DAY"));

            assertEquals(CheckinGranularityEnum.DAY.getCode(), checkinRepo.rows.getFirst().getGranularity());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("日卡回写 KR 当前值")
    class DayBackfill {

        @Test
        @Tag("dev")
        @DisplayName("今天的日卡是最新读数，照常回写（覆盖本周周卡值）")
        void fresherDayCardBackfills() {
            service.submit(week(3, LocalDate.of(2026, 1, 21), "60"));

            service.submit(day(LocalDate.of(2026, 1, 22), "70"));

            assertEquals(0, new BigDecimal("70").compareTo(krValue()), "日卡比周卡读数更新，必须回写");
            assertEquals(70, krRepo.byId.get(KR_ID).getProgress());
        }

        @Test
        @Tag("dev")
        @DisplayName("补记过去的日卡不回写：不能把周卡报的当前值冲回旧读数")
        void pastDayCardDoesNotBackfill() {
            service.submit(week(3, LocalDate.of(2026, 1, 21), "60"));

            // 周一想起补上周三的日卡，读数 40 是过去的值
            service.submit(day(LocalDate.of(2026, 1, 19), "40"));

            assertEquals(0, new BigDecimal("60").compareTo(krValue()), "过期日卡只进历史，不改当前值");
            assertEquals(2, checkinRepo.rows.size(), "但日卡本身必须落库");
            assertEquals(0, new BigDecimal("40").compareTo(checkinRepo.rows.stream()
                    .filter(c -> CheckinGranularityEnum.DAY.getCode().equals(c.getGranularity()))
                    .findFirst().orElseThrow().getCurrentValue()));
        }

        @Test
        @Tag("dev")
        @DisplayName("同一天连续多张日卡：后一张读数更新，逐张回写")
        void laterDayCardOverwritesEarlierDay() {
            service.submit(day(LocalDate.of(2026, 2, 2), "40"));
            service.submit(day(LocalDate.of(2026, 2, 3), "45"));

            assertEquals(0, new BigDecimal("45").compareTo(krValue()));
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 首次打卡就是日卡也必须回写（无历史视为最新）")
        void firstEverDayCardBackfills() {
            service.submit(day(LocalDate.of(2026, 2, 2), "55"));

            assertEquals(0, new BigDecimal("55").compareTo(krValue()));
        }

        @Test
        @Tag("dev")
        @DisplayName("日卡之后交的周卡照常回写：判据只约束日卡，不动周卡口径")
        void weekCardStillBackfillsAfterDay() {
            service.submit(day(LocalDate.of(2026, 2, 3), "45"));
            // 该周卡读数日期早于日卡，仍要回写——周卡是本周的正式汇报，存量语义不改
            service.submit(week(4, LocalDate.of(2026, 2, 2), "80"));

            assertEquals(0, new BigDecimal("80").compareTo(krValue()));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("修正读数后的回写守卫")
    class CorrectionBackfill {

        /** 按打卡日期找回那条记录的 id（日卡不落周次，只能按日期定位）。 */
        private Long idOf(LocalDate date) {
            return checkinRepo.rows.stream()
                    .filter(c -> date.equals(c.getCheckinDate()))
                    .findFirst().orElseThrow().getId();
        }

        @Test
        @Tag("dev")
        @DisplayName("修正过去的读数不回写：管理员改旧数不能把 KR 当前值冲回去")
        void correctingStaleReadingDoesNotBackfill() {
            service.submit(day(LocalDate.of(2026, 1, 10), "20"));
            service.submit(day(LocalDate.of(2026, 1, 21), "60"));
            Long stale = idOf(LocalDate.of(2026, 1, 10));

            service.updateCurrentValue(stale, new BigDecimal("55"));

            assertEquals(0, new BigDecimal("60").compareTo(krValue()), "修正旧读数不该动 KR 当前值");
            assertEquals(0, new BigDecimal("55").compareTo(checkinRepo.selectById(stale).getCurrentValue()),
                    "但修正本身要落库");
        }

        @Test
        @Tag("dev")
        @DisplayName("修正最新那条读数照常回写")
        void correctingNewestReadingBackfills() {
            Long newest = service.submit(day(LocalDate.of(2026, 1, 21), "60"));
            service.submit(day(LocalDate.of(2026, 1, 10), "20"));

            service.updateCurrentValue(newest, new BigDecimal("75"));

            assertEquals(0, new BigDecimal("75").compareTo(krValue()));
        }

        @Test
        @Tag("dev")
        @DisplayName("存量行没有打卡日期时照常回写：判据缺行不能把修正功能一起废掉")
        void legacyRowWithoutDateBackfills() {
            // 日粒度上线前的周卡：checkin_date 为空，无从判断它是不是最新读数
            checkinRepo.rows.add(new FeOkrCheckin().setId(777L).setKeyResultId(KR_ID)
                    .setObjectiveId(300L).setCycleId(CYCLE_ID).setCycleWeek(3)
                    .setGranularity(CheckinGranularityEnum.WEEK.getCode())
                    .setCurrentValue(new BigDecimal("40")).setOwnerId(1L).setDelFlag("0"));

            service.updateCurrentValue(777L, new BigDecimal("50"));

            assertEquals(0, new BigDecimal("50").compareTo(krValue()));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("按粒度查历史")
    class HistoryFilter {

        @BeforeEach
        void seed() {
            service.submit(week(3, LocalDate.of(2026, 1, 21), "60"));
            service.submit(day(LocalDate.of(2026, 1, 20), "50"));
            service.submit(day(LocalDate.of(2026, 1, 21), "55"));
        }

        @Test
        @Tag("dev")
        @DisplayName("不传粒度返回全部（老页面不受影响）")
        void nullFilterReturnsAll() {
            assertEquals(3, service.history(KR_ID, null).size());
            assertEquals(3, service.history(KR_ID).size());
        }

        @Test
        @Tag("dev")
        @DisplayName("day 只回日卡，week 只回周卡")
        void filterByGranularity() {
            List<FeOkrCheckin> days = service.history(KR_ID, "day");
            List<FeOkrCheckin> weeks = service.history(KR_ID, "week");

            assertEquals(2, days.size());
            assertTrue(days.stream().allMatch(c -> CheckinGranularityEnum.DAY.getCode().equals(c.getGranularity())));
            assertEquals(1, weeks.size());
            assertEquals(3, weeks.getFirst().getCycleWeek().intValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("非法粒度给中文异常")
        void illegalFilterRejected() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.history(KR_ID, "monthly"));
            assertTrue(ex.getMessage().contains("非法打卡粒度"), "实际消息：" + ex.getMessage());
        }
    }

    // ---------- 内存桩 ----------

    /**
     * 打卡桩。20261110-chenweihua：selectByKrAndWeek 刻意与生产实现同口径——
     * 只在周卡行里找，日卡行永远不参与按周查重。桩若照单全收，
     * 「日卡挤占周卡名额」这个真正的缺陷就测不出来。
     */
    private static class StubCheckinRepository implements FeOkrCheckinRepository {
        final List<FeOkrCheckin> rows = new ArrayList<>();

        @Override
        public FeOkrCheckin selectById(Long id) {
            return rows.stream().filter(r -> id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrCheckin> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(r -> keyResultId.equals(r.getKeyResultId())).toList();
        }

        @Override
        public FeOkrCheckin selectByKrAndWeek(Long keyResultId, Integer cycleWeek) {
            return rows.stream()
                    .filter(r -> keyResultId.equals(r.getKeyResultId()) && cycleWeek.equals(r.getCycleWeek()))
                    .filter(r -> CheckinGranularityEnum.ofCode(r.getGranularity()) == CheckinGranularityEnum.WEEK)
                    .findFirst().orElse(null);
        }

        @Override
        public List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(r -> keyResultIds.contains(r.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrCheckin> selectByCycleAndWeek(Long cycleId, Integer cycleWeek) {
            return rows.stream()
                    .filter(r -> cycleId.equals(r.getCycleId()) && cycleWeek.equals(r.getCycleWeek()))
                    .toList();
        }

        @Override
        public PageResult<FeOkrCheckin> selectPage(int pageNum, int pageSize, Long cycleId,
                                                   Long keyResultId, Long ownerId,
                                                   Collection<Long> visibleKeyResultIds) {
            return PageResult.of(rows, rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrCheckin checkin) {
            checkin.setId((long) (rows.size() + 1000));
            rows.add(checkin);
            return checkin.getId();
        }

        @Override
        public int update(FeOkrCheckin checkin) {
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).getId().equals(checkin.getId())) {
                    rows.set(i, checkin);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return rows.removeIf(r -> id.equals(r.getId())) ? 1 : 0;
        }
    }

    private static class StubCycleRepository implements FeOkrCycleRepository {
        final Map<Long, FeOkrCycle> byId = new HashMap<>();

        void store(FeOkrCycle c) {
            byId.put(c.getId(), c);
        }

        @Override
        public FeOkrCycle selectById(Long id) {
            return byId.get(id);
        }

        @Override
        public FeOkrCycle selectCurrent() {
            return byId.values().stream().filter(c -> "1".equals(c.getIsCurrent())).findFirst().orElse(null);
        }

        @Override
        public PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize, String status, String keyword) {
            return PageResult.of(new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
        }

        @Override
        public List<FeOkrCycle> selectAll() {
            return new ArrayList<>(byId.values());
        }

        @Override
        public Long insert(FeOkrCycle cycle) {
            byId.put(cycle.getId(), cycle);
            return cycle.getId();
        }

        @Override
        public int update(FeOkrCycle cycle) {
            byId.put(cycle.getId(), cycle);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return byId.remove(id) != null ? 1 : 0;
        }

        @Override
        public int clearCurrentExcept(Long keepId) {
            return 0;
        }
    }

    private static class StubKeyResultRepository implements FeOkrKeyResultRepository {
        final Map<Long, FeOkrKeyResult> byId = new HashMap<>();

        void store(FeOkrKeyResult kr) {
            byId.put(kr.getId(), kr);
        }

        @Override
        public FeOkrKeyResult selectById(Long id) {
            return byId.get(id);
        }

        @Override
        public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return byId.values().stream().filter(k -> ids.contains(k.getId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
            return byId.values().stream().filter(k -> objectiveIds.contains(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return byId.values().stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }

        @Override
        public PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                                     Long ownerId, String status, String keyword) {
            return PageResult.of(new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrKeyResult keyResult) {
            byId.put(keyResult.getId(), keyResult);
            return keyResult.getId();
        }

        @Override
        public int update(FeOkrKeyResult keyResult) {
            byId.put(keyResult.getId(), keyResult);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return byId.remove(id) != null ? 1 : 0;
        }

        @Override
        public long countByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(k -> objectiveId.equals(k.getObjectiveId())).count();
        }
    }

    /** 本类用例的 KR 不带 dept 也不涉及越权断言，此桩只需「查不到」 */
    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        @Override
        public FeOkrObjective selectById(Long id) {
            return null;
        }

        @Override
        public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByParentId(Long parentId) {
            return List.of();
        }

        @Override
        public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                                     Long deptId, String status, String keyword,
                                                     Long scopeUserId, Collection<Long> collaboratorObjectiveIds) {
            return PageResult.empty(pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrObjective objective) {
            return objective.getId();
        }

        @Override
        public int update(FeOkrObjective objective) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            return 0;
        }

        @Override
        public List<Long> selectDistinctDeptIds() {
            return List.of();
        }
    }
}
