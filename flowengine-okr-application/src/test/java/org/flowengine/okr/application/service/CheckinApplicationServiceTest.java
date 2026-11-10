package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestPlanRepos;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 打卡应用服务测试。
 *
 * <p>20261010-chenweihua：打卡是 KR 进度<b>唯一</b>的合法写入口，
 * 因此本测试的重点不是「能存进去」，而是「什么情况下必须存不进去」。
 */
@Tag("dev")
@DisplayName("打卡应用服务")
class CheckinApplicationServiceTest {

    private StubCheckinRepository checkinRepo;
    private StubCycleRepository cycleRepo;
    private StubKeyResultRepository krRepo;
    private CheckinApplicationService service;

    @BeforeEach
    void setUp() {
        checkinRepo = new StubCheckinRepository();
        cycleRepo = new StubCycleRepository();
        krRepo = new StubKeyResultRepository();
        // 20261010-chenweihua：本类测打卡写路径与「任务完成≠KR 达成」红线，
        // 数据权限不参与，注入 ALL 档位；权限接线由 CheckinDataScopeTest 单独覆盖。
        // 20261110-chenweihua：计划层用空桩——本类用例的 KR 都不带计划，
        // 新校验（有计划才要求选计划）保持不触发，老断言一字不改。
        service = new CheckinApplicationService(checkinRepo, cycleRepo, krRepo,
                new StubObjectiveRepository(), Scopes.permissive(),
                OkrTestPlanRepos.noPlans(), OkrTestPlanRepos.noLinks(), Scopes.ignoreVisibility());

        cycleRepo.store(new FeOkrCycle().setId(100L)
                .setStartDate(LocalDate.of(2026, 1, 5))
                .setEndDate(LocalDate.of(2026, 3, 29))
                .setWeekCount(12)
                .setStatus("active"));

        krRepo.store(new FeOkrKeyResult().setId(200L)
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(new BigDecimal("0"))
                .setTargetValue(new BigDecimal("100"))
                .setCurrentValue(new BigDecimal("30"))
                .setDelFlag("0"));
    }

    @Nested
    @Tag("dev")
    @DisplayName("打卡写入")
    class Submit {

        @Test
        @Tag("dev")
        @DisplayName("正常打卡：写入记录并回写 KR 的 currentValue")
        void shouldPersistAndBackfillKr() {
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L)
                    .setCycleWeek(3)
                    .setCheckinDate(LocalDate.of(2026, 1, 21))
                    .setCurrentValue(new BigDecimal("60"))
                    .setConfidence("on_track")
                    .setOwnerId(1L);

            Long id = service.submit(c);

            assertNotNull(id);
            assertEquals(1, checkinRepo.rows.size());
            // 红线：KR 的 currentValue 只能由打卡回写
            assertEquals(0, new BigDecimal("60").compareTo(krRepo.byId.get(200L).getCurrentValue()));
            // progress 随之重算：(60-0)/(100-0) = 60%
            assertEquals(60, krRepo.byId.get(200L).getProgress());
        }

        @Test
        @Tag("dev")
        @DisplayName("同一 KR 同一周重复打卡必须拒绝")
        void shouldRejectDuplicateWeek() {
            FeOkrCheckin exist = new FeOkrCheckin().setId(1L).setKeyResultId(200L)
                    .setCycleWeek(3).setDelFlag("0");
            checkinRepo.store(exist);

            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L).setCycleWeek(3)
                    .setCurrentValue(new BigDecimal("60"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("本周已打卡"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("补卡：允许为过去的周次打卡，且周次落库不被反算成当前周")
        void shouldAllowBackfillForPastWeek() {
            // 当前是第 5 周，补第 2 周的卡
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L)
                    .setCycleWeek(2)
                    .setCheckinDate(LocalDate.of(2026, 1, 14))
                    .setCurrentValue(new BigDecimal("40"));

            service.submit(c);

            assertEquals(2, checkinRepo.rows.getFirst().getCycleWeek());
        }

        @Test
        @Tag("dev")
        @DisplayName("周次超出周期范围必须拒绝")
        void shouldRejectWeekOutOfRange() {
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L).setCycleWeek(99)
                    .setCurrentValue(new BigDecimal("60"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("周期"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("周次小于 1 必须拒绝")
        void shouldRejectWeekBelowOne() {
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L).setCycleWeek(0)
                    .setCurrentValue(new BigDecimal("60"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("周次"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 不存在必须拒绝")
        void shouldRejectMissingKr() {
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(999L).setCycleWeek(3)
                    .setCurrentValue(new BigDecimal("60"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("关键结果"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("数值型 KR 未填本次指标值必须拒绝")
        void shouldRejectMissingValueForNumeric() {
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L).setCycleWeek(3);

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("指标值"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("信心度非法必须拒绝")
        void shouldRejectInvalidConfidence() {
            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L).setCycleWeek(3)
                    .setCurrentValue(new BigDecimal("60"))
                    .setConfidence("very_good");

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("信心度"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("周期归档后不允许再打卡")
        void shouldRejectCheckinOnArchivedCycle() {
            cycleRepo.byId.get(100L).setStatus("archived");

            FeOkrCheckin c = new FeOkrCheckin()
                    .setKeyResultId(200L).setCycleWeek(3)
                    .setCurrentValue(new BigDecimal("60"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(c));
            assertTrue(ex.getMessage().contains("归档"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("打卡更新")
    class Update {

        @Test
        @Tag("dev")
        @DisplayName("更新打卡：KR 的 currentValue 随最新打卡重新回写")
        void shouldRecomputeKrOnUpdate() {
            checkinRepo.store(new FeOkrCheckin().setId(500L).setKeyResultId(200L)
                    .setObjectiveId(300L).setCycleId(100L).setCycleWeek(3)
                    .setCurrentValue(new BigDecimal("60")).setOwnerId(1L).setDelFlag("0"));

            service.updateCurrentValue(500L, new BigDecimal("80"));

            assertEquals(0, new BigDecimal("80").compareTo(krRepo.byId.get(200L).getCurrentValue()));
            assertEquals(80, krRepo.byId.get(200L).getProgress());
        }

        @Test
        @Tag("dev")
        @DisplayName("更新不存在的打卡必须拒绝")
        void shouldRejectUpdateMissing() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.updateCurrentValue(999L, new BigDecimal("80")));
            assertTrue(ex.getMessage().contains("打卡"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("最新信心度")
    class LatestConfidence {

        @Test
        @Tag("dev")
        @DisplayName("取周次最大的那条信心度作为最新")
        void shouldTakeLatestByWeek() {
            checkinRepo.store(new FeOkrCheckin().setId(1L).setKeyResultId(200L)
                    .setCycleWeek(2).setConfidence("at_risk").setDelFlag("0"));
            checkinRepo.store(new FeOkrCheckin().setId(2L).setKeyResultId(200L)
                    .setCycleWeek(5).setConfidence("on_track").setDelFlag("0"));

            assertEquals("on_track", service.latestConfidence(200L).orElse(null));
        }

        @Test
        @Tag("dev")
        @DisplayName("无打卡记录时返回空 Optional 而不是抛异常")
        void shouldReturnEmptyWhenNoCheckin() {
            assertTrue(service.latestConfidence(888L).isEmpty());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("打卡日历")
    class Calendar {

        @Test
        @Tag("dev")
        @DisplayName("未打卡的周次也必须占位，否则日历会缺格")
        void missingWeeksAreStillListed() {
            // 周期共 12 周，只在第 2、5 周打过卡
            checkinRepo.store(new FeOkrCheckin().setId(1L).setKeyResultId(200L).setCycleId(100L)
                    .setCycleWeek(2).setCurrentValue(new BigDecimal("20")).setConfidence("on_track"));
            checkinRepo.store(new FeOkrCheckin().setId(2L).setKeyResultId(200L).setCycleId(100L)
                    .setCycleWeek(5).setCurrentValue(new BigDecimal("45")).setConfidence("at_risk"));

            List<CheckinApplicationService.CalendarCell> cells = service.calendar(200L);

            assertEquals(12, cells.size(), "日历必须铺满周期全部周次");
            // 列表按周次升序，下标 0 = 第 1 周
            assertFalse(cells.get(0).checked(), "第 1 周未打卡");
            assertTrue(cells.get(1).checked(), "第 2 周已打卡");
            assertFalse(cells.get(2).checked(), "第 3 周未打卡");
            assertEquals(1, cells.get(0).cycleWeek());
            assertEquals(2, cells.get(1).cycleWeek());
            assertEquals(5, cells.get(4).cycleWeek());
        }

        @Test
        @Tag("dev")
        @DisplayName("单元格带上当周指标值与信心度")
        void cellCarriesValueAndConfidence() {
            checkinRepo.store(new FeOkrCheckin().setId(1L).setKeyResultId(200L).setCycleId(100L)
                    .setCycleWeek(1).setCurrentValue(new BigDecimal("20")).setConfidence("on_track"));

            CheckinApplicationService.CalendarCell first = service.calendar(200L).getFirst();

            assertTrue(first.checked());
            assertEquals(0, new BigDecimal("20").compareTo(first.currentValue()));
            assertEquals("on_track", first.confidence());
        }

        @Test
        @Tag("dev")
        @DisplayName("未打卡单元格的指标值为 null，不是 0（0 会被误读为「本期做到 0」）")
        void uncheckedCellHasNullValue() {
            CheckinApplicationService.CalendarCell cell = service.calendar(200L).getFirst();

            assertFalse(cell.checked());
            assertNull(cell.currentValue(), "未打卡不能给 0，否则与「本期达成 0」混淆");
            assertNull(cell.confidence());
        }

        @Test
        @Tag("dev")
        @DisplayName("周次区间可由调用方收窄（只看前 6 周）")
        void weekRangeCanBeNarrowed() {
            List<CheckinApplicationService.CalendarCell> cells = service.calendar(200L, 1, 6);

            assertEquals(6, cells.size());
            assertEquals(1, cells.getFirst().cycleWeek());
            assertEquals(6, cells.getLast().cycleWeek());
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 不存在必须拒绝")
        void missingKrRejected() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.calendar(999L));
            assertTrue(ex.getMessage().contains("关键结果"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("周期未设总周数时按已有打卡的最大周次铺格，不返回空日历")
        void noWeekCountFallsBackToMaxCheckinWeek() {
            cycleRepo.store(new FeOkrCycle().setId(101L)
                    .setStartDate(LocalDate.of(2026, 1, 5))
                    .setEndDate(LocalDate.of(2026, 3, 29))
                    .setWeekCount(0).setStatus("active"));
            krRepo.store(new FeOkrKeyResult().setId(201L).setObjectiveId(300L).setCycleId(101L)
                    .setOwnerId(1L).setMetricType("numeric").setDirection("increase")
                    .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                    .setDelFlag("0"));
            checkinRepo.store(new FeOkrCheckin().setId(9L).setKeyResultId(201L).setCycleId(101L)
                    .setCycleWeek(4).setCurrentValue(new BigDecimal("30")).setConfidence("on_track"));

            List<CheckinApplicationService.CalendarCell> cells = service.calendar(201L);

            assertEquals(4, cells.size(), "无总周数时按最大已打卡周次铺格");
            assertTrue(cells.getLast().checked());
        }
    }

    // ---------- 内存桩 ----------

    private static class StubCheckinRepository implements FeOkrCheckinRepository {
        final List<FeOkrCheckin> rows = new ArrayList<>();

        void store(FeOkrCheckin c) {
            rows.add(c);
        }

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

    /**
     * 20261010-chenweihua：打卡服务在 M10 接线后需要目标仓库（KR 无 dept 时回退判目标部门）。
     * 本类用例的 KR 都自带 dept 或走 ALL 档位，此桩只需「查不到就返回 null」这一行为，
     * 权限本身由 CheckinDataScopeTest 覆盖。
     */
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
        public org.flowengine.okr.domain.common.PageResult<FeOkrObjective> selectPage(
                int pageNum, int pageSize, Long cycleId, Long ownerId, Long deptId,
                String status, String keyword,
                Long scopeUserId, java.util.Collection<Long> collaboratorObjectiveIds) {
            return org.flowengine.okr.domain.common.PageResult.empty(pageNum, pageSize);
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
