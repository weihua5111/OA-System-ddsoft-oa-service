package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.HealthCheckEnum;
import org.flowengine.okr.domain.enums.InterventionTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 中期干预应用服务测试（方案 §4 M5）。
 * 20261010-chenweihua：本测试要钉死的核心约束有三条：
 * <ol>
 *   <li><b>只对 CRITICAL 强制</b>——把 ATTENTION 也纳入强制会让「强制」贬值成形式</li>
 *   <li><b>决策必须留痕且原因必填</b>——中期决策是复盘时最关键的材料（"当时为什么砍掉它"）</li>
 *   <li><b>已决策的 KR 不重复强制</b>——否则每次扫描都会再次弹出，负责人只能反复点同一个选项</li>
 * </ol>
 */
@Tag("dev")
@DisplayName("中期干预应用服务")
class MidTermInterventionServiceTest {

    private StubCycleRepository cycleRepo;
    private StubKeyResultRepository krRepo;
    private StubChangeLogRepository changeLogRepo;
    private MidTermInterventionService service;

    @BeforeEach
    void setUp() {
        cycleRepo = new StubCycleRepository();
        krRepo = new StubKeyResultRepository();
        changeLogRepo = new StubChangeLogRepository();
        // 20261010-chenweihua：本类测健康检查与三选一强制决策，数据权限不参与，
        // 故传空目标仓库 + ALL 档位；权限接线由 InterventionDataScopeTest 覆盖。
        service = new MidTermInterventionService(cycleRepo, krRepo, changeLogRepo,
                Scopes.noObjectives(), Scopes.permissive());

        // 13 周季度，第 6 周为中期干预点
        cycleRepo.store(new FeOkrCycle().setId(100L).setCycleName("2026 Q4")
                .setStartDate(LocalDate.now().minusWeeks(5))
                .setEndDate(LocalDate.now().plusWeeks(8))
                .setWeekCount(13).setStatus("active").setDelFlag("0"));
    }

    private FeOkrKeyResult kr(long id, int progress, String confidence) {
        return new FeOkrKeyResult().setId(id).setObjectiveId(300L).setCycleId(100L)
                .setTitle("KR-" + id).setOwnerId(1L).setDeptId(9L)
                .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                .setCurrentValue(new BigDecimal(progress))
                .setProgress(progress).setConfidence(confidence).setDelFlag("0");
    }

    @Nested
    @DisplayName("健康检查扫描")
    class Scan {

        @Test
        @DisplayName("扫描只返回 CRITICAL 的 KR，ATTENTION 不入强制清单")
        void scanReturnsOnlyCritical() {
            krRepo.store(kr(1L, 20, "on_track"));   // 第6/13周期望46%，落后26点 → critical
            krRepo.store(kr(2L, 35, "on_track"));   // 落后11点 → attention
            krRepo.store(kr(3L, 80, "on_track"));   // 超前 → healthy

            List<MidTermInterventionService.InterventionItem> items = service.scanCritical(100L, 6);

            assertEquals(1, items.size(), "只有 CRITICAL 才入强制清单");
            assertEquals(1L, items.getFirst().keyResultId());
            assertEquals(HealthCheckEnum.CRITICAL, items.getFirst().health());
            assertFalse(items.getFirst().reasons().isEmpty(), "必须带可读原因");
        }

        @Test
        @DisplayName("已决策的 KR 不再出现在强制清单（防重复强制）")
        void alreadyDecidedExcluded() {
            krRepo.store(kr(1L, 20, "on_track"));
            service.decide(1L, InterventionTypeEnum.ADJUST_RESOURCE, "追加两名后端", 1L, "张三");

            List<MidTermInterventionService.InterventionItem> items = service.scanCritical(100L, 6);

            assertTrue(items.isEmpty(), "已决策的 KR 不应重复出现在强制清单");
        }

        @Test
        @DisplayName("扫描不传周次时按当前周次推算")
        void scanUsesCurrentWeekWhenNotGiven() {
            // 周期开始日 = 5 周前 → 当前第 6 周
            krRepo.store(kr(1L, 20, "on_track"));

            List<MidTermInterventionService.InterventionItem> items = service.scanCriticalForCurrentCycle(100L);

            assertEquals(1, items.size());
            assertEquals(6, items.getFirst().cycleWeek());
        }

        @Test
        @DisplayName("归档周期不参与强制（不给历史周期发干预要求）")
        void archivedCycleExcluded() {
            cycleRepo.store(new FeOkrCycle().setId(200L).setCycleName("旧季度")
                    .setStartDate(LocalDate.now().minusWeeks(5))
                    .setEndDate(LocalDate.now().plusWeeks(8))
                    .setWeekCount(13).setStatus("archived").setDelFlag("0"));
            krRepo.store(new FeOkrKeyResult().setId(9L).setObjectiveId(300L).setCycleId(200L)
                    .setTitle("KR-9").setOwnerId(1L).setProgress(10).setConfidence("on_track")
                    .setDelFlag("0"));

            assertTrue(service.scanCritical(200L, 6).isEmpty());
        }

        @Test
        @DisplayName("周期不存在必须拒绝")
        void missingCycleRejected() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.scanCritical(999L, 6));
            assertTrue(ex.getMessage().contains("周期"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("三选一决策")
    class Decide {

        @Test
        @DisplayName("调整资源：不终止 KR，且必须留痕")
        void adjustResourceKeepsKrAlive() {
            krRepo.store(kr(1L, 20, "on_track"));

            service.decide(1L, InterventionTypeEnum.ADJUST_RESOURCE, "追加两名后端", 1L, "张三");

            FeOkrKeyResult saved = krRepo.byId.get(1L);
            assertEquals("active", saved.getStatus(), "调整资源不应改变 KR 状态");
            assertEquals(1, changeLogRepo.rows.size(), "必须写一条留痕");
            FeOkrChangeLog entry = changeLogRepo.rows.getFirst();
            assertEquals("key_result", entry.getTargetType());
            assertEquals(1L, entry.getTargetId());
            assertEquals("intervention", entry.getFieldName(), "留痕需可被查询识别为干预决策");
            assertTrue(entry.getAfterValue().contains("adjust_resource"));
            assertEquals("追加两名后端", entry.getChangeReason());
        }

        @Test
        @DisplayName("调整目标：不终止 KR，记录目标值变化")
        void adjustTargetRecordsChange() {
            krRepo.store(kr(1L, 20, "on_track"));

            service.decide(1L, InterventionTypeEnum.ADJUST_TARGET, "市场环境变化，目标下调", 1L, "张三");

            assertEquals("active", krRepo.byId.get(1L).getStatus());
            assertTrue(changeLogRepo.rows.getFirst().getAfterValue().contains("adjust_target"));
        }

        @Test
        @DisplayName("放弃：KR 置为 abandoned，且原因必填")
        void abandonTerminatesKr() {
            krRepo.store(kr(1L, 20, "on_track"));

            service.decide(1L, InterventionTypeEnum.ABANDON, "该方向本季不再投入", 1L, "张三");

            assertEquals("abandoned", krRepo.byId.get(1L).getStatus(), "放弃必须终止 KR");
            assertEquals("该方向本季不再投入", changeLogRepo.rows.getFirst().getChangeReason());
        }

        @Test
        @DisplayName("原因必填：空原因必须拒绝")
        void blankReasonRejected() {
            krRepo.store(kr(1L, 20, "on_track"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.decide(1L, InterventionTypeEnum.ADJUST_TARGET, "  ", 1L, "张三"));
            assertTrue(ex.getMessage().contains("原因"), "实际消息：" + ex.getMessage());
            assertTrue(changeLogRepo.rows.isEmpty(), "拒绝时不应写留痕");
        }

        @Test
        @DisplayName("决策类型为空必须拒绝")
        void nullTypeRejected() {
            krRepo.store(kr(1L, 20, "on_track"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.decide(1L, null, "原因", 1L, "张三"));
            assertTrue(ex.getMessage().contains("决策"), "实际消息：" + ex.getMessage());
        }

        @Test
        @DisplayName("KR 不存在必须拒绝")
        void missingKrRejected() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.decide(999L, InterventionTypeEnum.ABANDON, "原因", 1L, "张三"));
            assertTrue(ex.getMessage().contains("关键结果"), "实际消息：" + ex.getMessage());
        }

        @Test
        @DisplayName("同一 KR 重复决策必须拒绝（避免决策被覆盖，丢失第一次的取舍）")
        void duplicateDecideRejected() {
            krRepo.store(kr(1L, 20, "on_track"));
            service.decide(1L, InterventionTypeEnum.ADJUST_RESOURCE, "追加人力", 1L, "张三");

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.decide(1L, InterventionTypeEnum.ABANDON, "改主意了", 1L, "张三"));
            assertTrue(ex.getMessage().contains("已"), "实际消息：" + ex.getMessage());
            assertEquals(1, changeLogRepo.rows.size(), "拒绝的重复决策不应产生第二条留痕");
        }
    }

    @Nested
    @DisplayName("决策查询")
    class Query {

        @Test
        @DisplayName("查某 KR 的干预决策，未决策返回 null")
        void findDecision() {
            krRepo.store(kr(1L, 20, "on_track"));
            assertFalse(service.findDecision(1L).isPresent(), "未决策应返回空");

            service.decide(1L, InterventionTypeEnum.ADJUST_TARGET, "下调目标", 1L, "张三");

            assertTrue(service.findDecision(1L).isPresent());
            assertEquals(InterventionTypeEnum.ADJUST_TARGET, service.findDecision(1L).get().type());
        }

        @Test
        @DisplayName("查某周期的全部干预决策")
        void listByCycle() {
            krRepo.store(kr(1L, 20, "on_track"));
            krRepo.store(kr(2L, 15, "on_track"));
            service.decide(1L, InterventionTypeEnum.ADJUST_TARGET, "下调", 1L, "张三");
            service.decide(2L, InterventionTypeEnum.ABANDON, "放弃", 1L, "张三");

            assertEquals(2, service.listDecisionsByCycle(100L).size());
        }
    }

    // ---------- Stubs ----------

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

    private static class StubChangeLogRepository implements FeOkrChangeLogRepository {
        final List<FeOkrChangeLog> rows = new ArrayList<>();

        @Override
        public List<FeOkrChangeLog> selectByTarget(String targetType, Long targetId) {
            return rows.stream()
                    .filter(r -> targetType.equals(r.getTargetType()) && targetId.equals(r.getTargetId()))
                    .toList();
        }

        @Override
        public List<FeOkrChangeLog> selectByCycleId(Long cycleId) {
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId())).toList();
        }

        @Override
        public PageResult<FeOkrChangeLog> selectPage(int pageNum, int pageSize, Long cycleId,
                                                      String targetType, Long targetId, String action) {
            return PageResult.of(new ArrayList<>(rows), rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrChangeLog changeLog) {
            changeLog.setId((long) (rows.size() + 1));
            rows.add(changeLog);
            return changeLog.getId();
        }
    }
}
