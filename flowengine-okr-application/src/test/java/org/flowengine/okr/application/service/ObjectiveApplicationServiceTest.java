package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 目标服务测试。
 * 20261010-chenweihua：覆盖方案 §4 M2 的 8 项里最容易写错的三条硬规则——
 * ① 唯一 owner 必填（多人共责等于无人负责，方案明确定稿 NOT NULL）；
 * ② 同级权重合计必须 = 100（不校验则权重形同虚设，加权汇总会系统性偏移）；
 * ③ 放弃必须填原因（不填则「为什么不做」在复盘时无据可查）。
 */
@Tag("dev")
@DisplayName("目标应用服务")
class ObjectiveApplicationServiceTest {

    private StubObjectiveRepository objectiveRepository;
    private StubKeyResultRepository keyResultRepository;
    private StubCycleRepository cycleRepository;
    private ObjectiveApplicationService service;

    @BeforeEach
    void setUp() {
        objectiveRepository = new StubObjectiveRepository();
        keyResultRepository = new StubKeyResultRepository();
        cycleRepository = new StubCycleRepository();
        cycleRepository.insert(newCycle(1L));
        // 20261010-chenweihua：本类测的是写路径（创建/权重/归档只读），
        // 数据权限不该干扰它们，故注入一个 ALL 档位的 Resolver——
        // 相当于「有全公司权限的人」，这是写路径的常规前提。
        // 数据权限自身的接线由 OkrDataScopeWiringTest 单独覆盖。
        service = new ObjectiveApplicationService(objectiveRepository, keyResultRepository,
                cycleRepository, Scopes.permissive());
    }

    private org.flowengine.okr.domain.entity.FeOkrCycle newCycle(Long id) {
        org.flowengine.okr.domain.entity.FeOkrCycle c = new org.flowengine.okr.domain.entity.FeOkrCycle();
        c.setId(id);
        c.setCycleName("2026Q1");
        c.setStatus("active");
        c.setDelFlag("0");
        return c;
    }

    private FeOkrObjective newObjective(String title, Long ownerId, Long parentId, BigDecimal weight) {
        FeOkrObjective o = new FeOkrObjective();
        o.setCycleId(1L);
        o.setTitle(title);
        o.setOwnerId(ownerId);
        o.setParentId(parentId == null ? 0L : parentId);
        o.setWeight(weight);
        o.setDelFlag("0");
        return o;
    }

    @Nested
    @DisplayName("唯一负责人（NOT NULL）")
    class UniqueOwner {

        @Test
        @DisplayName("owner 为空 → 拒绝（多人共责等于无人负责）")
        void ownerRequired() {
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newObjective("提升营收", null, 0L, new BigDecimal("100"))));
            assertTrue(ex.getMessage().contains("负责人"), "提示应指明缺负责人，实际：" + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("权重校验")
    class WeightValidation {

        @Test
        @DisplayName("同级权重合计 100 → 通过")
        void sumIsHundred() {
            Long a = service.create(newObjective("O1", 100L, 0L, new BigDecimal("60")));
            Long b = service.create(newObjective("O2", 100L, 0L, new BigDecimal("40")));
            assertNotNull(a);
            assertNotNull(b);
        }

        @Test
        @DisplayName("单个目标权重超过 100 → 拒绝")
        void singleOverHundred() {
            assertThrows(ServiceException.class, () ->
                    service.create(newObjective("O1", 100L, 0L, new BigDecimal("120"))));
        }

        @Test
        @DisplayName("同级权重合计超 100 → 拒绝并报出当前合计")
        void sumOverHundred() {
            service.create(newObjective("O1", 100L, 0L, new BigDecimal("70")));
            ServiceException ex = assertThrows(ServiceException.class, () ->
                    service.create(newObjective("O2", 100L, 0L, new BigDecimal("50"))));
            assertTrue(ex.getMessage().contains("100"), "提示应说明权重上限，实际：" + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("层级与父目标")
    class Hierarchy {

        @Test
        @DisplayName("顶层目标 level = 1")
        void topLevel() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            assertEquals(1, objectiveRepository.selectById(id).getLevel());
        }

        @Test
        @DisplayName("子目标 level = 父 level + 1")
        void childLevel() {
            Long parent = service.create(newObjective("父", 100L, 0L, new BigDecimal("100")));
            Long child = service.create(newObjective("子", 101L, parent, new BigDecimal("100")));
            assertEquals(2, objectiveRepository.selectById(child).getLevel());
        }

        @Test
        @DisplayName("父目标不存在 → 拒绝")
        void parentNotFound() {
            assertThrows(ServiceException.class, () ->
                    service.create(newObjective("子", 101L, 999L, new BigDecimal("100"))));
        }
    }

    @Nested
    @DisplayName("放弃必填原因")
    class Abandon {

        @Test
        @DisplayName("放弃不填原因 → 拒绝")
        void reasonRequired() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            ServiceException ex = assertThrows(ServiceException.class, () -> service.abandon(id, "  "));
            assertTrue(ex.getMessage().contains("原因"), "提示应说明要填原因，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("放弃填了原因 → 状态置 abandoned 且原因落库")
        void abandonWithReason() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            service.abandon(id, "业务方向调整");
            FeOkrObjective o = objectiveRepository.selectById(id);
            assertEquals("abandoned", o.getStatus());
            assertEquals("业务方向调整", o.getAbandonReason());
        }
    }

    @Nested
    @DisplayName("数量建议（软约束，不阻断）")
    class CountAdvice {

        @Test
        @DisplayName("第 6 个目标仍可创建，但返回数量提示文案")
        void adviceNotBlocking() {
            for (int i = 0; i < 5; i++) {
                service.create(newObjective("O" + i, 100L, 0L, new BigDecimal("0")));
            }
            // 第 6 个仍允许（软约束），只是详情接口会带出建议
            Long id = service.create(newObjective("O5", 100L, 0L, new BigDecimal("0")));
            assertNotNull(id);
            assertTrue(service.countAdvice(1L, 100L).isPresent(), "超过 5 个应给出建议");
        }

        @Test
        @DisplayName("数量在 3-5 之间不给建议")
        void adviceAbsentWithinRange() {
            for (int i = 0; i < 3; i++) {
                service.create(newObjective("O" + i, 100L, 0L, new BigDecimal("0")));
            }
            assertTrue(service.countAdvice(1L, 100L).isEmpty());
        }
    }

    // ---------------- 内存替身 ----------------

    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        private final List<FeOkrObjective> store = new ArrayList<>();
        private long seq = 1;

        @Override public FeOkrObjective selectById(Long id) {
            return store.stream().filter(o -> o.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public List<FeOkrObjective> selectByIds(java.util.Collection<Long> ids) {
            return store.stream().filter(o -> ids.contains(o.getId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId()) && ownerId.equals(o.getOwnerId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, java.util.Collection<Long> deptIds) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId()) && deptIds.contains(o.getDeptId())).toList();
        }
        @Override public List<FeOkrObjective> selectByParentId(Long parentId) {
            return store.stream().filter(o -> parentId.equals(o.getParentId())).toList();
        }
        @Override public org.flowengine.okr.domain.common.PageResult<FeOkrObjective> selectPage(
                int p, int s, Long c, Long ow, Long d, String st, String kw) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(store), store.size(), p, s);
        }
        @Override public Long insert(FeOkrObjective o) {
            o.setId(seq++);
            store.add(o);
            return o.getId();
        }
        @Override public int update(FeOkrObjective o) {
            FeOkrObjective e = selectById(o.getId());
            if (e == null) { return 0; }
            store.set(store.indexOf(e), o);
            return 1;
        }
        @Override public int deleteById(Long id) {
            FeOkrObjective e = selectById(id);
            if (e == null) { return 0; }
            e.setDelFlag("1");
            return 1;
        }
        @Override public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            return selectByCycleAndOwner(cycleId, ownerId).size();
        }
        @Override public List<Long> selectDistinctDeptIds() {
            return store.stream().map(FeOkrObjective::getDeptId).distinct().toList();
        }
    }

    private static class StubKeyResultRepository implements FeOkrKeyResultRepository {
        private final List<FeOkrKeyResult> store = new ArrayList<>();
        private long seq = 100;

        @Override public FeOkrKeyResult selectById(Long id) {
            return store.stream().filter(k -> k.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public List<FeOkrKeyResult> selectByIds(java.util.Collection<Long> ids) {
            return store.stream().filter(k -> ids.contains(k.getId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return store.stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveIds(java.util.Collection<Long> ids) {
            return store.stream().filter(k -> ids.contains(k.getObjectiveId())).toList();
        }
        @Override public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return store.stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }
        @Override public org.flowengine.okr.domain.common.PageResult<FeOkrKeyResult> selectPage(
                int p, int s, Long c, Long o, Long ow, String st, String kw) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(store), store.size(), p, s);
        }
        @Override public Long insert(FeOkrKeyResult k) {
            k.setId(seq++);
            store.add(k);
            return k.getId();
        }
        @Override public int update(FeOkrKeyResult k) {
            FeOkrKeyResult e = selectById(k.getId());
            if (e == null) { return 0; }
            store.set(store.indexOf(e), k);
            return 1;
        }
        @Override public int deleteById(Long id) {
            FeOkrKeyResult e = selectById(id);
            if (e == null) { return 0; }
            e.setDelFlag("1");
            return 1;
        }
        @Override public long countByObjectiveId(Long objectiveId) {
            return selectByObjectiveId(objectiveId).size();
        }
    }

    private static class StubCycleRepository implements FeOkrCycleRepository {
        private final List<org.flowengine.okr.domain.entity.FeOkrCycle> store = new ArrayList<>();

        @Override public org.flowengine.okr.domain.entity.FeOkrCycle selectById(Long id) {
            return store.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public org.flowengine.okr.domain.entity.FeOkrCycle selectCurrent() { return null; }
        @Override public org.flowengine.okr.domain.common.PageResult<org.flowengine.okr.domain.entity.FeOkrCycle> selectPage(
                int p, int s, String st, String kw) {
            return org.flowengine.okr.domain.common.PageResult.empty(p, s);
        }
        @Override public List<org.flowengine.okr.domain.entity.FeOkrCycle> selectAll() { return List.copyOf(store); }
        @Override public Long insert(org.flowengine.okr.domain.entity.FeOkrCycle c) { store.add(c); return c.getId(); }
        @Override public int update(org.flowengine.okr.domain.entity.FeOkrCycle c) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public int clearCurrentExcept(Long keepId) { return 0; }
    }
}
