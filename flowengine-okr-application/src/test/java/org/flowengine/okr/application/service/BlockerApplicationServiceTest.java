package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.BlockerStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrBlockerRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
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
 * 阻塞项应用服务测试。
 *
 * <p>20261010-chenweihua：阻塞项是「负面事件」，测试重点是状态流转是否被约束住，
 * 以及升级语义是否保留历史（撤回升级不能抹掉曾经升级过的事实）。
 */
@Tag("dev")
@DisplayName("阻塞项应用服务")
class BlockerApplicationServiceTest {

    private StubBlockerRepository blockerRepo;
    private StubKeyResultRepository krRepo;
    private StubCycleRepository cycleRepo;
    private OkrTestChangeRecorder changeTrace;
    private BlockerApplicationService service;

    @BeforeEach
    void setUp() {
        blockerRepo = new StubBlockerRepository();
        krRepo = new StubKeyResultRepository();
        cycleRepo = new StubCycleRepository();
        changeTrace = new OkrTestChangeRecorder();
        // 20261010-chenweihua：本类测阻塞项状态流转与升级历史，数据权限不参与；
        // 注入 ALL 档位保持原有断言口径不变。
        service = new BlockerApplicationService(blockerRepo, krRepo, cycleRepo, Scopes.permissive(),
                changeTrace.recorder());

        krRepo.store(new FeOkrKeyResult().setId(200L)
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                .setDelFlag("0"));
        cycleRepo.store(new FeOkrCycle().setId(100L).setCycleName("2026 Q4")
                .setStatus("active").setDelFlag("0"));
    }

    private void archiveCycle() {
        cycleRepo.byId.get(100L).setStatus("archived");
    }

    @Nested
    @Tag("dev")
    @DisplayName("登记阻塞")
    class Raise {

        @Test
        @Tag("dev")
        @DisplayName("正常登记：继承 KR 的目标与周期，初始状态为 open")
        void shouldInheritFromKr() {
            FeOkrBlocker b = new FeOkrBlocker()
                    .setKeyResultId(200L)
                    .setTitle("依赖的第三方接口未就绪")
                    .setSeverity("high")
                    .setOwnerId(1L);

            Long id = service.raise(b);

            assertNotNull(id);
            FeOkrBlocker saved = blockerRepo.rows.getFirst();
            assertEquals(300L, saved.getObjectiveId());
            assertEquals(100L, saved.getCycleId());
            assertEquals("open", saved.getStatus());
            assertEquals("0", saved.getEscalated());
        }

        @Test
        @Tag("dev")
        @DisplayName("标题为空必须拒绝")
        void shouldRejectBlankTitle() {
            FeOkrBlocker b = new FeOkrBlocker().setKeyResultId(200L).setTitle("  ");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.raise(b));
            assertTrue(ex.getMessage().contains("标题"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 不存在必须拒绝")
        void shouldRejectMissingKr() {
            FeOkrBlocker b = new FeOkrBlocker().setKeyResultId(999L).setTitle("阻塞");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.raise(b));
            assertTrue(ex.getMessage().contains("关键结果"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("严重程度非法必须拒绝")
        void shouldRejectInvalidSeverity() {
            FeOkrBlocker b = new FeOkrBlocker().setKeyResultId(200L)
                    .setTitle("阻塞").setSeverity("super_high");
            ServiceException ex = assertThrows(ServiceException.class, () -> service.raise(b));
            assertTrue(ex.getMessage().contains("严重"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("升级")
    class Escalate {

        @Test
        @Tag("dev")
        @DisplayName("升级到上级：置 escalated 并记录升级对象与时间")
        void shouldMarkEscalated() {
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));

            service.escalate(1L, 88L);

            FeOkrBlocker b = blockerRepo.rows.getFirst();
            assertEquals("1", b.getEscalated());
            assertEquals(88L, b.getEscalateTo());
            assertNotNull(b.getEscalateTime());
        }

        @Test
        @Tag("dev")
        @DisplayName("已解决的阻塞不能再升级")
        void shouldRejectEscalateResolved() {
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L)
                    .setStatus("resolved").setEscalated("0").setDelFlag("0"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.escalate(1L, 88L));
            assertTrue(ex.getMessage().contains("已解决"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("撤回升级：escalateTo 清空但 escalated 历史标记保留")
        void shouldKeepEscalatedHistoryOnWithdraw() {
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L)
                    .setStatus("open").setEscalated("1").setEscalateTo(88L).setDelFlag("0"));

            service.withdrawEscalation(1L);

            FeOkrBlocker b = blockerRepo.rows.getFirst();
            // 这条断言是本测试的重点：撤回后仍能看出「曾经升级过」
            assertEquals("1", b.getEscalated());
            assertEquals(null, b.getEscalateTo());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("解决与关闭")
    class Resolve {

        @Test
        @Tag("dev")
        @DisplayName("解决阻塞必须填写解决说明")
        void shouldRequireResolveDesc() {
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.resolve(1L, "  "));
            assertTrue(ex.getMessage().contains("解决说明"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("正常解决：状态转 resolved 并记录说明")
        void shouldResolve() {
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));

            service.resolve(1L, "已与三方团队对齐，接口本周上线");

            FeOkrBlocker b = blockerRepo.rows.getFirst();
            assertEquals("resolved", b.getStatus());
            assertTrue(b.getResolveDesc().contains("三方"));
        }

        @Test
        @Tag("dev")
        @DisplayName("已关闭的阻塞不能再解决")
        void shouldRejectResolveClosed() {
            blockerRepo.store(new FeOkrBlocker().setId(1L).setKeyResultId(200L)
                    .setStatus("closed").setEscalated("0").setDelFlag("0"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.resolve(1L, "说明"));
            assertTrue(ex.getMessage().contains("已关闭"), "实际消息：" + ex.getMessage());
        }
    }

    /**
     * 归档只读收口（方案 §4 M1）。
     *
     * <p>20261010-chenweihua：与 KR 一样，阻塞项的 raise/escalate/withdrawEscalation/
     * resolve/markResolving/close/remove 七个写方法原先一个归档守卫都没有。
     * 归档季度下还能「新登记一个阻塞」「把已了结的阻塞改回处理中」，
     * 等于归档周期内的执行轨迹仍可被重写。
     *
     * <p>这里只钉住最危险的 raise（无中生有）与 resolve/markResolving（改写已了结的事实），
     * 其余写方法共用同一个守卫，不逐条重复。
     */
    @Nested
    @Tag("dev")
    @DisplayName("归档只读收口")
    class ArchiveReadOnly {

        @Test
        @Tag("dev")
        @DisplayName("归档周期下新登记阻塞 → 拒绝")
        void shouldRejectRaiseWhenArchived() {
            archiveCycle();
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.raise(new FeOkrBlocker().setKeyResultId(200L).setTitle("新问题")));
            assertTrue(ex.getMessage().contains("归档"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("归档周期下解决阻塞 → 拒绝")
        void shouldRejectResolveWhenArchived() {
            blockerRepo.store(new FeOkrBlocker().setId(9L).setKeyResultId(200L).setCycleId(100L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));
            archiveCycle();
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.resolve(9L, "归档后补登的说明"));
            assertTrue(ex.getMessage().contains("归档"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("归档周期下把阻塞标回处理中 → 拒绝（改写已了结的事实）")
        void shouldRejectMarkResolvingWhenArchived() {
            blockerRepo.store(new FeOkrBlocker().setId(9L).setKeyResultId(200L).setCycleId(100L)
                    .setStatus("resolved").setEscalated("0").setDelFlag("0"));
            archiveCycle();
            assertThrows(ServiceException.class, () -> service.markResolving(9L));
        }

        @Test
        @Tag("dev")
        @DisplayName("归档周期下删除阻塞 → 拒绝")
        void shouldRejectRemoveWhenArchived() {
            blockerRepo.store(new FeOkrBlocker().setId(9L).setKeyResultId(200L).setCycleId(100L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));
            archiveCycle();
            assertThrows(ServiceException.class, () -> service.remove(9L));
        }

        @Test
        @Tag("dev")
        @DisplayName("归档周期下只读查询仍放行（归档只挡写，不挡看）")
        void shouldAllowReadWhenArchived() {
            blockerRepo.store(new FeOkrBlocker().setId(9L).setKeyResultId(200L).setCycleId(100L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));
            archiveCycle();
            assertEquals(1, service.listByKeyResult(200L).size());
        }

        @Test
        @Tag("dev")
        @DisplayName("周期不存在 → 拒绝（不能因为取不到状态就默认放行）")
        void shouldRejectRaiseWhenCycleMissing() {
            cycleRepo.byId.clear();
            assertThrows(ServiceException.class, () ->
                    service.raise(new FeOkrBlocker().setKeyResultId(200L).setTitle("新问题")));
        }

        /**
         * 20261106-chenweihua：升级原先是七个写方法里唯一漏掉归档守卫的一个，
         * 结果是已归档季度的阻塞还能被推给上级（上级看到也无法处理）。补守卫的同时补这条钉子。
         */
        @Test
        @Tag("dev")
        @DisplayName("归档周期下升级阻塞 → 拒绝")
        void shouldRejectEscalateWhenArchived() {
            blockerRepo.store(new FeOkrBlocker().setId(9L).setKeyResultId(200L).setCycleId(100L)
                    .setStatus("open").setEscalated("0").setDelFlag("0"));
            archiveCycle();
            ServiceException ex = assertThrows(ServiceException.class, () -> service.escalate(9L, 88L));
            assertTrue(ex.getMessage().contains("归档"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("自动留痕（M7）")
    class ChangeTrace {

        /** 预置一条未解决的阻塞项，返回其 id */
        private Long openBlocker(long id) {
            blockerRepo.store(new FeOkrBlocker().setId(id).setKeyResultId(200L).setCycleId(100L)
                    .setTitle("联调环境未就绪").setStatus("open").setEscalated("0").setDelFlag("0"));
            return id;
        }

        @Test
        @Tag("dev")
        @DisplayName("登记阻塞留 create 一行，cycle_id 由 KR 推导")
        void raiseTraced() {
            Long id = service.raise(new FeOkrBlocker().setKeyResultId(200L).setTitle("缺测试机"));

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("blocker", id);
            assertEquals(1, rows.size());
            assertEquals("create", rows.getFirst().getAction());
            assertEquals(100L, rows.getFirst().getCycleId().longValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("升级只留 escalate_to 一行：升级是一件事，拆成三行反而看不出推给了谁")
        void escalateTracedAsOneEvent() {
            Long id = openBlocker(9L);
            changeTrace.clear();

            service.escalate(id, 88L);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("blocker", id);
            assertEquals(1, rows.size());
            assertEquals("escalateTo", rows.getFirst().getFieldName());
            assertEquals("升级阻塞项至上级", rows.getFirst().getChangeReason());
            assertEquals("88", rows.getFirst().getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("撤回升级留一行且后值为空：撤回的是一条挂着的升级，历史标记仍在数据里")
        void withdrawTraced() {
            Long id = openBlocker(9L);
            service.escalate(id, 88L);
            changeTrace.clear();

            service.withdrawEscalation(id);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("blocker", id);
            assertEquals(1, rows.size());
            assertEquals("撤回升级", rows.getFirst().getChangeReason());
            assertNull(rows.getFirst().getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("解决阻塞的状态行原因直接用解决说明：复盘读到的就是当时的原话")
        void resolveTracedWithDescription() {
            Long id = openBlocker(9L);
            changeTrace.clear();

            service.resolve(id, "借用其他项目组环境完成联调");

            FeOkrChangeLog row = changeTrace.rowsFor("blocker", id).getFirst();
            assertEquals("status_change", row.getAction());
            assertEquals("借用其他项目组环境完成联调", row.getChangeReason());
            assertEquals("\"resolved\"", row.getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("关闭阻塞留一行并带上「为什么不解决」的原因")
        void closeTracedWithReason() {
            Long id = openBlocker(9L);
            changeTrace.clear();

            service.close(id, "该依赖已随上游模块下线");

            FeOkrChangeLog row = changeTrace.rowsFor("blocker", id).getFirst();
            assertEquals("status_change", row.getAction());
            assertEquals("该依赖已随上游模块下线", row.getChangeReason());
            assertEquals("\"closed\"", row.getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("标为处理中留一行，原因是固定动作描述")
        void markResolvingTraced() {
            Long id = openBlocker(9L);
            changeTrace.clear();

            service.markResolving(id);

            FeOkrChangeLog row = changeTrace.rowsFor("blocker", id).getFirst();
            assertEquals("status_change", row.getAction());
            assertEquals("标记为处理中", row.getChangeReason());
            assertEquals("\"resolving\"", row.getAfterValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("删除阻塞留 delete 一行")
        void removeTraced() {
            Long id = openBlocker(9L);
            changeTrace.clear();

            service.remove(id);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("blocker", id);
            assertEquals(1, rows.size());
            assertEquals("delete", rows.getFirst().getAction());
            assertNotNull(rows.getFirst().getBeforeValue());
        }

        @Test
        @Tag("dev")
        @DisplayName("被拦下的登记不留痕")
        void rejectedRaiseLeavesNoTrace() {
            assertThrows(ServiceException.class, () ->
                    service.raise(new FeOkrBlocker().setKeyResultId(999L).setTitle("挂在不存在的 KR")));

            assertEquals(0, changeTrace.rows().size());
        }
    }

    // ---------- 内存桩 ----------

    private static class StubBlockerRepository implements FeOkrBlockerRepository {        final List<FeOkrBlocker> rows = new ArrayList<>();

        void store(FeOkrBlocker b) {
            rows.add(b);
        }

        @Override
        public FeOkrBlocker selectById(Long id) {
            return rows.stream().filter(r -> id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrBlocker> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(r -> keyResultId.equals(r.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrBlocker> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(r -> keyResultIds.contains(r.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrBlocker> selectOpenByCycle(Long cycleId, Long deptId) {
            return rows.stream()
                    .filter(r -> cycleId.equals(r.getCycleId()))
                    .filter(r -> !BlockerStatusEnum.RESOLVED.getCode().equals(r.getStatus())
                            && !BlockerStatusEnum.CLOSED.getCode().equals(r.getStatus()))
                    .toList();
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrBlocker> selectPage(
                int pageNum, int pageSize, Long cycleId, Long keyResultId, String status, String severity) {
            return org.flowengine.okr.domain.common.PageResult.of(rows, rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrBlocker blocker) {
            blocker.setId((long) (rows.size() + 1000));
            rows.add(blocker);
            return blocker.getId();
        }

        @Override
        public int update(FeOkrBlocker blocker) {
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).getId().equals(blocker.getId())) {
                    rows.set(i, blocker);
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
        public org.flowengine.okr.domain.common.PageResult<FeOkrKeyResult> selectPage(
                int pageNum, int pageSize, Long cycleId, Long objectiveId,
                Long ownerId, String status, String keyword) {
            return org.flowengine.okr.domain.common.PageResult.of(
                    new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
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

    private static class StubCycleRepository implements FeOkrCycleRepository {
        final Map<Long, FeOkrCycle> byId = new HashMap<>();

        void store(FeOkrCycle cycle) {
            byId.put(cycle.getId(), cycle);
        }

        @Override
        public FeOkrCycle selectById(Long id) {
            return byId.get(id);
        }

        @Override
        public FeOkrCycle selectCurrent() {
            return null;
        }

        @Override
        public List<FeOkrCycle> selectAll() {
            return new ArrayList<>(byId.values());
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrCycle> selectPage(
                int pageNum, int pageSize, String status, String keyword) {
            return org.flowengine.okr.domain.common.PageResult.of(
                    new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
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
            return 1;
        }
    }
}
