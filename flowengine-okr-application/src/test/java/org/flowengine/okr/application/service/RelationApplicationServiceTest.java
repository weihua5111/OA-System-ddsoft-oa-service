package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrRelation;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrRelationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OKR 通用关联应用服务测试。
 *
 * <p>20261110-chenweihua：关联本身没有业务字段，值得测的全在「拦什么」上：
 * 重复、自关联、类型越界、成环，以及软删后列表口径。
 * 数据权限用 {@link Scopes#permissive()}（ALL 档位）放行，只有一条用例专门验证收窄档位被拒。
 */
@Tag("dev")
@DisplayName("OKR 通用关联应用服务")
class RelationApplicationServiceTest {

    private StubRelationRepository relationRepo;
    private StubObjectiveRepository objectiveRepo;
    private StubKeyResultRepository krRepo;
    private RelationApplicationService service;

    @BeforeEach
    void setUp() {
        relationRepo = new StubRelationRepository();
        objectiveRepo = new StubObjectiveRepository();
        krRepo = new StubKeyResultRepository();
        service = new RelationApplicationService(relationRepo, objectiveRepo, krRepo, Scopes.permissive());

        // 300 顶层目标；301 是 300 的直接子目标；200 是挂在 300 下的 KR
        objectiveRepo.store(new FeOkrObjective().setId(300L).setParentId(0L)
                .setOwnerId(1L).setDeptId(10L).setIsPublic("0").setDelFlag("0"));
        objectiveRepo.store(new FeOkrObjective().setId(301L).setParentId(300L)
                .setOwnerId(1L).setDeptId(10L).setIsPublic("0").setDelFlag("0"));
        // 302 是与 300 平级的另一个顶层目标：它和 300 没有父子关系，用来单独验「直接互指」这条环
        objectiveRepo.store(new FeOkrObjective().setId(302L).setParentId(0L)
                .setOwnerId(1L).setDeptId(10L).setIsPublic("0").setDelFlag("0"));
        krRepo.store(new FeOkrKeyResult().setId(200L).setObjectiveId(300L)
                .setOwnerId(1L).setDeptId(10L).setDelFlag("0"));
    }

    private FeOkrRelation relation(String sourceType, Long sourceId, String targetType, Long targetId) {
        return new FeOkrRelation().setSourceType(sourceType).setSourceId(sourceId)
                .setTargetType(targetType).setTargetId(targetId);
    }

    @Nested
    @Tag("dev")
    @DisplayName("新增关联")
    class Add {

        @Test
        @Tag("dev")
        @DisplayName("正常新增：跨域对象只落类型与 id，del_flag 置 0")
        void shouldPersistCrossDomainTarget() {
            Long id = service.add(relation("objective", 300L, "project", 900L));

            assertNotNull(id);
            assertEquals(1, relationRepo.rows.size());
            FeOkrRelation saved = relationRepo.rows.getFirst();
            assertEquals("objective", saved.getSourceType());
            assertEquals(300L, saved.getSourceId());
            assertEquals("project", saved.getTargetType());
            assertEquals(900L, saved.getTargetId());
            assertEquals("0", saved.getDelFlag());
        }

        @Test
        @Tag("dev")
        @DisplayName("类型大小写归一化：Objective / KEY_RESULT 落库都是小写 code，且混写不会绕过查重")
        void shouldNormalizeTypeCode() {
            service.add(relation("Objective", 300L, "PROJECT", 900L));
            service.add(relation("KEY_RESULT", 200L, "FLOW_INSTANCE", 400L));

            assertEquals("objective", relationRepo.rows.get(0).getSourceType());
            assertEquals("project", relationRepo.rows.get(0).getTargetType());
            assertEquals("key_result", relationRepo.rows.get(1).getSourceType());
            assertEquals("flow_instance", relationRepo.rows.get(1).getTargetType());

            // 归一化真正的用处：唯一索引建在字符串列上，若不归一，"Objective" 与 "objective" 会被当成两条不同记录
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("OBJECTIVE", 300L, "project", 900L)));
            assertTrue(ex.getMessage().contains("已存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("重复关联必须拦住，不能把数据库唯一约束异常抛给前端")
        void shouldRejectDuplicate() {
            service.add(relation("objective", 300L, "contract", 700L));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("objective", 300L, "contract", 700L)));
            assertTrue(ex.getMessage().contains("已存在"), "实际消息：" + ex.getMessage());
            assertEquals(1, relationRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("自关联必须拦住")
        void shouldRejectSelfRelation() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("key_result", 200L, "key_result", 200L)));
            assertTrue(ex.getMessage().contains("自身"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("源类型越界必须拦住：任务/项目不能当源")
        void shouldRejectIllegalSourceType() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("task", 300L, "project", 900L)));
            assertTrue(ex.getMessage().contains("源类型"), "实际消息：" + ex.getMessage());

            ServiceException blankEx = assertThrows(ServiceException.class,
                    () -> service.add(relation(null, 300L, "project", 900L)));
            assertTrue(blankEx.getMessage().contains("源类型"), "实际消息：" + blankEx.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("目标类型越界必须拦住：只认白名单里的八种")
        void shouldRejectIllegalTargetType() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("objective", 300L, "wiki", 500L)));
            assertTrue(ex.getMessage().contains("目标类型"), "实际消息：" + ex.getMessage());
            assertTrue(relationRepo.rows.isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象不存在必须拦住，避免留下指向空气的关联")
        void shouldRejectMissingSource() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("objective", 999L, "project", 900L)));
            assertTrue(ex.getMessage().contains("不存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("OKR 侧目标对象不存在必须拦住")
        void shouldRejectMissingOkrTarget() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("objective", 300L, "key_result", 999L)));
            assertTrue(ex.getMessage().contains("不存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("直接互指成环必须拦住：A→B 已存在时不能再建 B→A")
        void shouldRejectReverseRelation() {
            // 300 与 302 都是顶层目标，彼此没有父子关系，这条建成功
            service.add(relation("objective", 300L, "objective", 302L));
            assertEquals(1, relationRepo.rows.size());

            // 再反向建 302→300：两条箭头互为指向，任一侧展开都会跳回来，必须拦
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(relation("objective", 302L, "objective", 300L)));
            assertTrue(ex.getMessage().contains("反向关联"), "实际消息：" + ex.getMessage());
            assertEquals(1, relationRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("对齐树父子必须拦住：目标挂回自己的子目标、KR 挂回所属目标")
        void shouldRejectTreeParentChild() {
            // 300 → 301：301 是 300 的直接子目标，对齐树已表达这条边
            ServiceException down = assertThrows(ServiceException.class,
                    () -> service.add(relation("objective", 300L, "objective", 301L)));
            assertTrue(down.getMessage().contains("上下级"), "实际消息：" + down.getMessage());

            // 200(KR) → 300(其所属目标)：同一棵树反向再指一次
            ServiceException up = assertThrows(ServiceException.class,
                    () -> service.add(relation("key_result", 200L, "objective", 300L)));
            assertTrue(up.getMessage().contains("上下级"), "实际消息：" + up.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象超出可见范围必须拦住：光知道 id 不能往别人私有目标上挂关联")
        void shouldRejectInvisibleSource() {
            // 300 属于 user 1 / dept 10，当前身份换成 999 且档位是 SELF：对象存在，但读不到
            RelationApplicationService other = new RelationApplicationService(
                    relationRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> other.add(relation("objective", 300L, "project", 900L)));
            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
            assertTrue(relationRepo.rows.isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("同一目标下的兄弟 KR 互指是合法关联，不该被成环规则误伤")
        void shouldAllowSiblingKeyResult() {
            krRepo.store(new FeOkrKeyResult().setId(201L).setObjectiveId(300L)
                    .setOwnerId(1L).setDeptId(10L).setDelFlag("0"));

            service.add(relation("key_result", 200L, "key_result", 201L));

            assertEquals(1, relationRepo.rows.size());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("批量新增")
    class AddBatch {

        @Test
        @Tag("dev")
        @DisplayName("一次勾选多条：全部落库并返回同数量 id")
        void shouldAddAll() {
            List<Long> ids = service.addBatch(List.of(
                    relation("objective", 300L, "project", 900L),
                    relation("objective", 300L, "contract", 700L),
                    relation("objective", 300L, "customer", 800L)));

            assertEquals(3, ids.size());
            assertEquals(3, relationRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("批次内含重复项：第二条被去重拦下，整批失败而不是静默丢一条")
        void shouldRejectDuplicatedItemInBatch() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.addBatch(List.of(
                    relation("objective", 300L, "schedule", 600L),
                    relation("objective", 300L, "schedule", 600L))));

            assertTrue(ex.getMessage().contains("已存在"), "实际消息：" + ex.getMessage());
            // 桩件没有真实事务，第一条已落内存；生产环境整批回滚由 @Transactional 保证
            assertEquals(1, relationRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("空批次必须拒绝")
        void shouldRejectEmptyBatch() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.addBatch(List.of()));
            assertTrue(ex.getMessage().contains("至少"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("列表与删除")
    class ListAndRemove {

        @Test
        @Tag("dev")
        @DisplayName("按源查列表：只返回该源的关联")
        void shouldListBySource() {
            service.add(relation("objective", 300L, "project", 900L));
            service.add(relation("objective", 300L, "flow_instance", 400L));
            service.add(relation("objective", 301L, "project", 901L));

            List<FeOkrRelation> list = service.listBySource("objective", 300L);
            assertEquals(2, list.size());
            assertTrue(list.stream().allMatch(r -> r.getSourceId().equals(300L)));
        }

        @Test
        @Tag("dev")
        @DisplayName("软删后列表不再返回该条")
        void shouldHideAfterRemove() {
            Long keepId = service.add(relation("objective", 300L, "project", 900L));
            Long dropId = service.add(relation("objective", 300L, "project", 901L));

            service.remove(dropId);

            List<FeOkrRelation> list = service.listBySource("objective", 300L);
            assertEquals(1, list.size());
            assertEquals(keepId, list.getFirst().getId());
            // 行仍在表里，只是 del_flag=1：关联历史不能物理抹掉
            assertEquals("1", relationRepo.byId.get(dropId).getDelFlag());
        }

        @Test
        @Tag("dev")
        @DisplayName("软删过的同一对关联允许重建：唯一约束只认未删除的行")
        void shouldReAddAfterRemove() {
            Long id = service.add(relation("objective", 300L, "customer", 800L));
            service.remove(id);

            assertNotNull(service.add(relation("objective", 300L, "customer", 800L)));
            // 列表只有重建后的这一条可见，旧行留在表里作为历史
            assertEquals(1, service.listBySource("objective", 300L).size());
            assertEquals(2, relationRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("删除不存在的关联必须拒绝")
        void shouldRejectRemoveMissing() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.remove(12345L));
            assertTrue(ex.getMessage().contains("不存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象不可见时不能删它挂的关联：拿到关联 id 也摘不掉别人目标上的条目")
        void shouldRejectRemoveWhenSourceInvisible() {
            Long id = service.add(relation("objective", 300L, "project", 900L));
            RelationApplicationService other = new RelationApplicationService(
                    relationRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            ServiceException ex = assertThrows(ServiceException.class, () -> other.remove(id));
            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
            assertEquals("0", relationRepo.byId.get(id).getDelFlag(), "越权删除不能真的把行标记成已删");
        }

        @Test
        @Tag("dev")
        @DisplayName("列表按源校验可见性：仅本人档位下看不到别人的目标关联")
        void shouldRejectListWhenNotVisible() {
            service.add(relation("objective", 300L, "project", 900L));
            // 300 属于 user 1 / dept 10，当前身份换成 999 且档位是 SELF
            RelationApplicationService other = new RelationApplicationService(
                    relationRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> other.listBySource("objective", 300L));
            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
        }
    }

    // ==================== 桩件 ====================

    /** 内存关联表：与真实仓储同口径——读只认 del_flag='0'，删除是软删。 */
    private static class StubRelationRepository implements FeOkrRelationRepository {
        final List<FeOkrRelation> rows = new ArrayList<>();
        final Map<Long, FeOkrRelation> byId = new HashMap<>();
        private long seq = 1L;

        @Override
        public FeOkrRelation selectById(Long id) {
            FeOkrRelation row = byId.get(id);
            return row != null && "0".equals(row.getDelFlag()) ? row : null;
        }

        @Override
        public List<FeOkrRelation> selectBySource(String sourceType, Long sourceId) {
            return rows.stream()
                    .filter(r -> "0".equals(r.getDelFlag()))
                    .filter(r -> r.getSourceType().equals(sourceType) && r.getSourceId().equals(sourceId))
                    .toList();
        }

        @Override
        public boolean existsByPair(String sourceType, Long sourceId, String targetType, Long targetId) {
            return rows.stream().anyMatch(r -> "0".equals(r.getDelFlag())
                    && r.getSourceType().equals(sourceType) && r.getSourceId().equals(sourceId)
                    && r.getTargetType().equals(targetType) && r.getTargetId().equals(targetId));
        }

        @Override
        public Long insert(FeOkrRelation relation) {
            relation.setId(seq++);
            rows.add(relation);
            byId.put(relation.getId(), relation);
            return relation.getId();
        }

        @Override
        public int deleteById(Long id) {
            FeOkrRelation row = byId.get(id);
            if (row == null || !"0".equals(row.getDelFlag())) {
                return 0;
            }
            row.setDelFlag("1");
            return 1;
        }
    }

    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        final Map<Long, FeOkrObjective> byId = new HashMap<>();

        void store(FeOkrObjective objective) {
            byId.put(objective.getId(), objective);
        }

        @Override
        public FeOkrObjective selectById(Long id) {
            FeOkrObjective o = byId.get(id);
            return o != null && "0".equals(o.getDelFlag()) ? o : null;
        }

        @Override
        public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return byId.values().stream().filter(o -> ids.contains(o.getId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return byId.values().stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return byId.values().stream()
                    .filter(o -> cycleId.equals(o.getCycleId()) && ownerId.equals(o.getOwnerId()))
                    .toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return byId.values().stream()
                    .filter(o -> cycleId.equals(o.getCycleId()) && deptIds.contains(o.getDeptId()))
                    .toList();
        }

        @Override
        public List<FeOkrObjective> selectByParentId(Long parentId) {
            return byId.values().stream().filter(o -> parentId.equals(o.getParentId())).toList();
        }

        @Override
        public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                                     Long deptId, String status, String keyword,
                                                     Long scopeUserId, Collection<Long> collaboratorObjectiveIds) {
            return PageResult.of(new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrObjective objective) {
            byId.put(objective.getId(), objective);
            return objective.getId();
        }

        @Override
        public int update(FeOkrObjective objective) {
            byId.put(objective.getId(), objective);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return byId.remove(id) != null ? 1 : 0;
        }

        @Override
        public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            return byId.values().stream()
                    .filter(o -> cycleId.equals(o.getCycleId()) && ownerId.equals(o.getOwnerId()))
                    .count();
        }

        @Override
        public List<Long> selectDistinctDeptIds() {
            return byId.values().stream().map(FeOkrObjective::getDeptId).distinct().toList();
        }
    }

    private static class StubKeyResultRepository implements FeOkrKeyResultRepository {
        final Map<Long, FeOkrKeyResult> byId = new HashMap<>();

        void store(FeOkrKeyResult kr) {
            byId.put(kr.getId(), kr);
        }

        @Override
        public FeOkrKeyResult selectById(Long id) {
            FeOkrKeyResult kr = byId.get(id);
            return kr != null && "0".equals(kr.getDelFlag()) ? kr : null;
        }

        @Override
        public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return byId.values().stream().filter(kr -> ids.contains(kr.getId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return byId.values().stream().filter(kr -> objectiveId.equals(kr.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
            return byId.values().stream().filter(kr -> objectiveIds.contains(kr.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return byId.values().stream().filter(kr -> cycleId.equals(kr.getCycleId())).toList();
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
            return byId.values().stream().filter(kr -> objectiveId.equals(kr.getObjectiveId())).count();
        }
    }
}
