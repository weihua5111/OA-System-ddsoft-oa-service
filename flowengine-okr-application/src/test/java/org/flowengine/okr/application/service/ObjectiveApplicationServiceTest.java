package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.application.support.OkrTestRelationRepos;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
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
import static org.junit.jupiter.api.Assertions.assertNull;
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
    private OkrTestChangeRecorder changeTrace;
    private ObjectiveApplicationService service;

    @BeforeEach
    void setUp() {
        objectiveRepository = new StubObjectiveRepository();
        keyResultRepository = new StubKeyResultRepository();
        cycleRepository = new StubCycleRepository();
        cycleRepository.insert(newCycle(1L));
        changeTrace = new OkrTestChangeRecorder();
        // 20261010-chenweihua：本类测的是写路径（创建/权重/归档只读），
        // 数据权限不该干扰它们，故注入一个 ALL 档位的 Resolver——
        // 相当于「有全公司权限的人」，这是写路径的常规前提。
        // 数据权限自身的接线由 OkrDataScopeWiringTest 单独覆盖。
        // 20261107-chenweihua：写路径不涉及协作人与回复两张关联表，注入空实现即可。
        service = new ObjectiveApplicationService(objectiveRepository, keyResultRepository,
                cycleRepository, OkrTestRelationRepos.emptyCollaborators(),
                OkrTestRelationRepos.emptyReplies(), Scopes.permissive(), changeTrace.recorder());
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
    @DisplayName("修改对齐（updateParent）")
    class UpdateParent {

        /** A(顶层) → B → C：三层链，用来验证子树层级跟着变 */
        private Long[] chain() {
            Long a = service.create(newObjective("A", 100L, 0L, new BigDecimal("50")));
            Long b = service.create(newObjective("B", 101L, a, new BigDecimal("50")));
            Long c = service.create(newObjective("C", 102L, b, new BigDecimal("100")));
            return new Long[] {a, b, c};
        }

        @Test
        @DisplayName("解除对齐 → 该目标变顶层，整棵子树的 level 一起降下来")
        void unlinkRecomputesSubtreeLevel() {
            Long[] ids = chain();
            service.updateParent(ids[1], null);

            FeOkrObjective b = objectiveRepository.selectById(ids[1]);
            assertEquals(0L, b.getParentId().longValue());
            assertEquals(1, b.getLevel());
            assertEquals(2, objectiveRepository.selectById(ids[2]).getLevel(),
                    "C 是 B 的下级，B 升为顶层后 C 必须是第 2 层，否则组织下钻按旧层级漏掉整段分支");
        }

        @Test
        @DisplayName("挂到别的顶层 → parentId 与整棵子树 level 一起重算")
        void reparentRecomputesSubtree() {
            Long[] ids = chain();
            Long d = service.create(newObjective("D", 103L, 0L, new BigDecimal("50")));
            service.updateParent(ids[0], d);

            assertEquals(d, objectiveRepository.selectById(ids[0]).getParentId());
            assertEquals(2, objectiveRepository.selectById(ids[0]).getLevel());
            assertEquals(3, objectiveRepository.selectById(ids[1]).getLevel());
            assertEquals(4, objectiveRepository.selectById(ids[2]).getLevel());
        }

        @Test
        @DisplayName("父目标不存在 → 拒绝且不动原父子关系")
        void parentNotFound() {
            Long[] ids = chain();
            changeTrace.clear();

            assertThrows(ServiceException.class, () -> service.updateParent(ids[2], 9_999L));
            assertEquals(ids[1], objectiveRepository.selectById(ids[2]).getParentId());
            assertEquals(0, changeTrace.rowsFor("objective", ids[2]).size(), "被拒的写操作不留痕");
        }

        @Test
        @DisplayName("跨周期的父目标 → 拒绝（一条目标不能同时进两个周期的汇总口径）")
        void parentMustBeSameCycle() {
            cycleRepository.insert(newCycle(2L));
            Long other = service.create(newObjective("别的周期", 100L, 0L, new BigDecimal("0")));
            // 手工把这条挪到周期 2：helper 固定写周期 1，这里要的是「父在另一个周期」的前提
            FeOkrObjective moved = objectiveRepository.selectById(other);
            moved.setCycleId(2L);
            objectiveRepository.update(moved);
            Long[] ids = chain();

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.updateParent(ids[2], other));
            assertTrue(ex.getMessage().contains("周期"), "提示应说明周期不一致，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("挂到自己下面 → 拒绝")
        void cannotAlignToSelf() {
            Long[] ids = chain();
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.updateParent(ids[0], ids[0]));
            assertTrue(ex.getMessage().contains("自己"), "提示应说明不能挂到自己，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("挂到自己的下级 → 拒绝（成环，下钻递归永不返回）")
        void cannotAlignToDescendant() {
            Long[] ids = chain();
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.updateParent(ids[0], ids[2]));
            assertTrue(ex.getMessage().contains("下级"), "提示应说明目标是自己的下级，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("移入后同级权重合计超 100 → 拒绝（换父也要守权重不变式）")
        void weightStillValidatedOnNewSiblings() {
            Long a = service.create(newObjective("A", 100L, 0L, new BigDecimal("60")));
            service.create(newObjective("D", 103L, 0L, new BigDecimal("40")));
            Long c = service.create(newObjective("C", 101L, a, new BigDecimal("100")));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.updateParent(c, 0L));
            assertTrue(ex.getMessage().contains("权重"), "提示应说明权重合计超限，实际：" + ex.getMessage());
            assertEquals(a, objectiveRepository.selectById(c).getParentId(), "校验失败不能让目标挪了位置");
        }

        @Test
        @DisplayName("已放弃的目标 → 拒绝改对齐（放弃是终态）")
        void abandonedIsLocked() {
            Long[] ids = chain();
            service.abandon(ids[1], "方向取消");

            assertThrows(ServiceException.class, () -> service.updateParent(ids[1], 0L));
        }

        @Test
        @DisplayName("归档周期里的目标 → 拒绝（周期归档后整条只读）")
        void archivedCycleIsReadOnly() {
            org.flowengine.okr.domain.entity.FeOkrCycle archived = newCycle(3L);
            archived.setStatus("archived");
            cycleRepository.insert(archived);
            FeOkrObjective objective = newObjective("归档周期里的目标", 100L, 0L, new BigDecimal("100"));
            objective.setCycleId(3L);
            Long id = objectiveRepository.insert(objective);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.updateParent(id, 0L));
            assertTrue(ex.getMessage().contains("归档"), "提示应说明周期已归档，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("父目标没变 → 幂等：不写库也不留痕")
        void sameParentIsNoOp() {
            Long[] ids = chain();
            changeTrace.clear();

            service.updateParent(ids[1], ids[0]);

            assertEquals(0, changeTrace.rowsFor("objective", ids[1]).size(),
                    "「从 A 改成 A」记进时间线就是噪音");
        }

        @Test
        @DisplayName("解除对齐留 parentId + level 两行，下级各留一行 level")
        void reparentIsTraced() {
            Long[] ids = chain();
            changeTrace.clear();

            service.updateParent(ids[1], null);

            assertEquals(List.of("parentId", "level"), changeTrace.fields("objective", ids[1]));
            assertEquals(List.of("level"), changeTrace.fields("objective", ids[2]),
                    "下级的层级是被动跟着变的，也要单独留一行，否则「这条为什么从第 3 层变成第 2 层」无据可查");
            FeOkrChangeLog reason = changeTrace.rowsFor("objective", ids[1]).getFirst();
            assertEquals("解除对齐", reason.getChangeReason());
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

    @Nested
    @DisplayName("自动留痕（M7）")
    class ChangeTrace {

        @Test
        @DisplayName("新建目标留 create 一行，cycle_id 带上便于周期级审计一次查全")
        void createTraced() {
            Long id = service.create(newObjective("提升营收", 100L, 0L, new BigDecimal("100")));

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("objective", id);
            assertEquals(1, rows.size());
            assertEquals("create", rows.getFirst().getAction());
            assertEquals(1L, rows.getFirst().getCycleId().longValue());
            assertTrue(rows.getFirst().getAfterValue().contains("提升营收"));
        }

        @Test
        @DisplayName("改标题只留 title 一行，前后值都是合法 JSON")
        void updateTracedPerField() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            changeTrace.clear();

            FeOkrObjective form = formOf(id);
            form.setTitle("O1 改成提升营收");
            service.update(form);

            assertEquals(List.of("title"), changeTrace.fields("objective", id));
            FeOkrChangeLog row = changeTrace.rowsFor("objective", id).getFirst();
            assertEquals("\"O1\"", row.getBeforeValue());
            assertEquals("\"O1 改成提升营收\"", row.getAfterValue());
            assertEquals("title：O1 → O1 改成提升营收", row.getChangeReason(),
                    "没有业务原因时退化成字段级描述，绝不留空");
        }

        @Test
        @DisplayName("换负责人同时留 owner_id 一行：谁在做这件事必须能追溯")
        void ownerChangeTraced() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            changeTrace.clear();

            FeOkrObjective form = formOf(id);
            form.setOwnerId(200L);
            service.update(form);

            assertEquals(List.of("ownerId"), changeTrace.fields("objective", id));
        }

        @Test
        @DisplayName("放弃留 abandon 一行并带上原因，动作不能混进 update")
        void abandonTracedAsEvent() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            changeTrace.clear();

            service.abandon(id, "业务方向调整");

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("objective", id);
            assertEquals(1, rows.size());
            assertEquals("abandon", rows.getFirst().getAction());
            assertEquals("业务方向调整", rows.getFirst().getChangeReason());
            assertEquals("\"abandoned\"", rows.getFirst().getAfterValue());
        }

        @Test
        @DisplayName("删除留 delete 一行，只有改动前快照")
        void deleteTraced() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("100")));
            changeTrace.clear();

            service.remove(id);

            List<FeOkrChangeLog> rows = changeTrace.rowsFor("objective", id);
            assertEquals(1, rows.size());
            assertEquals("delete", rows.getFirst().getAction());
            assertNotNull(rows.getFirst().getBeforeValue());
            assertNull(rows.getFirst().getAfterValue());
        }

        @Test
        @DisplayName("被校验拦下（权重不合法）的写操作不留痕")
        void rejectedWriteLeavesNoTrace() {
            Long id = service.create(newObjective("O1", 100L, 0L, new BigDecimal("60")));
            changeTrace.clear();

            FeOkrObjective form = formOf(id);
            form.setWeight(new BigDecimal("120"));
            assertThrows(ServiceException.class, () -> service.update(form));

            assertEquals(0, changeTrace.rowsFor("objective", id).size());
        }
    }

    /**
     * 按更新入参的契约拼一份「表单」实体。
     *
     * <p>20261106-chenweihua：不能直接改仓储里取出的实例——本测试的替身仓储返回同一个对象，
     * 改它等于把「改动前」一起改了，留痕器的 diff 永远为空，留痕测试会假绿。
     * 真实仓储每次 select 都新建对象，所以必须传副本。
     */
    private FeOkrObjective formOf(Long id) {
        FeOkrObjective exist = objectiveRepository.selectById(id);
        FeOkrObjective form = new FeOkrObjective();
        form.setId(exist.getId());
        form.setTitle(exist.getTitle());
        form.setDescription(exist.getDescription());
        form.setOwnerId(exist.getOwnerId());
        form.setDeptId(exist.getDeptId());
        form.setWeight(exist.getWeight());
        form.setObjectiveType(exist.getObjectiveType());
        form.setProjectId(exist.getProjectId());
        form.setProjectNo(exist.getProjectNo());
        form.setIsPublic(exist.getIsPublic());
        form.setSortOrder(exist.getSortOrder());
        return form;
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
                int p, int s, Long c, Long ow, Long d, String st, String kw,
                Long scopeUserId, java.util.Collection<Long> collaboratorObjectiveIds) {
            // 本类只测写路径，分页不看过滤条件（与原实现一致），两个范围参数不参与计算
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
