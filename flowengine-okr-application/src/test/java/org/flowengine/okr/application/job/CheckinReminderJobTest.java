package org.flowengine.okr.application.job;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 打卡漏填提醒测试。
 *
 * <p>20261010-chenweihua：本测试的重点是「谁是漏填者」的判定口径——
 * 算错会让提醒发错人（漏发 = 该催的没催，多发 = 已经填了还被催）。
 */
@Tag("dev")
@DisplayName("打卡漏填提醒")
class CheckinReminderJobTest {

    private StubCycleRepository cycleRepo;
    private StubKeyResultRepository krRepo;
    private StubCheckinRepository checkinRepo;
    private CheckinReminderJob job;

    @BeforeEach
    void setUp() {
        cycleRepo = new StubCycleRepository();
        krRepo = new StubKeyResultRepository();
        checkinRepo = new StubCheckinRepository();
        job = new CheckinReminderJob(cycleRepo, krRepo, checkinRepo);

        cycleRepo.store(new FeOkrCycle().setId(100L)
                .setStartDate(LocalDate.of(2026, 1, 5))
                .setEndDate(LocalDate.of(2026, 3, 29))
                .setWeekCount(12)
                .setStatus("active"));

        krRepo.store(new FeOkrKeyResult().setId(201L).setTitle("KR-甲")
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(11L).setDeptId(10L).setDelFlag("0"));
        krRepo.store(new FeOkrKeyResult().setId(202L).setTitle("KR-乙")
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(12L).setDeptId(10L).setDelFlag("0"));
    }

    @Nested
    @Tag("dev")
    @DisplayName("漏填判定")
    class Missing {

        @Test
        @Tag("dev")
        @DisplayName("都已打卡时漏填名单为空")
        void shouldReturnEmptyWhenAllChecked() {
            checkinRepo.store(new FeOkrCheckin().setId(1L).setCycleId(100L)
                    .setKeyResultId(201L).setCycleWeek(3).setDelFlag("0"));
            checkinRepo.store(new FeOkrCheckin().setId(2L).setCycleId(100L)
                    .setKeyResultId(202L).setCycleWeek(3).setDelFlag("0"));

            assertTrue(job.findMissing(100L, 3).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("只提醒未打卡的那个 KR，已打卡的不能出现")
        void shouldOnlyReturnMissingKr() {
            checkinRepo.store(new FeOkrCheckin().setId(1L).setCycleId(100L)
                    .setKeyResultId(201L).setCycleWeek(3).setDelFlag("0"));

            List<CheckinReminderJob.ReminderItem> missing = job.findMissing(100L, 3);

            assertEquals(1, missing.size());
            assertEquals(202L, missing.getFirst().keyResultId());
            assertEquals(12L, missing.getFirst().ownerId());
        }

        @Test
        @Tag("dev")
        @DisplayName("其他周次的打卡不算本周已填")
        void shouldNotCountOtherWeeks() {
            checkinRepo.store(new FeOkrCheckin().setId(1L).setCycleId(100L)
                    .setKeyResultId(201L).setCycleWeek(2).setDelFlag("0"));

            List<CheckinReminderJob.ReminderItem> missing = job.findMissing(100L, 3);

            // 第 2 周填过不代表第 3 周填了
            assertEquals(2, missing.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("无负责人的 KR 不进提醒名单（不知道该催谁）")
        void shouldSkipKrWithoutOwner() {
            krRepo.store(new FeOkrKeyResult().setId(203L).setTitle("KR-丙")
                    .setObjectiveId(300L).setCycleId(100L).setDelFlag("0"));

            List<CheckinReminderJob.ReminderItem> missing = job.findMissing(100L, 3);

            assertEquals(2, missing.size(), "203 无负责人，不应出现在名单里");
            assertTrue(missing.stream().noneMatch(m -> m.keyResultId() == 203L));
        }

        @Test
        @Tag("dev")
        @DisplayName("归档周期不再提醒")
        void shouldSkipArchivedCycle() {
            cycleRepo.byId.get(100L).setStatus("archived");

            assertTrue(job.findMissing(100L, 3).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("重复打卡记录不会把同一个 KR 算成两个人")
        void shouldDedupeByKr() {
            checkinRepo.store(new FeOkrCheckin().setId(1L).setCycleId(100L)
                    .setKeyResultId(201L).setCycleWeek(3).setDelFlag("0"));
            checkinRepo.store(new FeOkrCheckin().setId(2L).setCycleId(100L)
                    .setKeyResultId(201L).setCycleWeek(3).setDelFlag("0"));

            List<CheckinReminderJob.ReminderItem> missing = job.findMissing(100L, 3);

            assertEquals(1, missing.size());
            assertEquals(202L, missing.getFirst().keyResultId());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("当前周期提醒")
    class CurrentCycle {

        @Test
        @Tag("dev")
        @DisplayName("未设置当前周期时不提醒（也不抛异常）")
        void shouldNotThrowWhenNoCurrentCycle() {
            assertTrue(job.findMissingForCurrentCycle().isEmpty());
        }
    }

    // ---------- 内存桩 ----------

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
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return rows.removeIf(r -> id.equals(r.getId())) ? 1 : 0;
        }
    }
}
