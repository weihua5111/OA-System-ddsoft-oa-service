package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
import org.flowengine.okr.domain.gateway.OkrProjectGateway;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M12 链路视图的数据权限接线测试。
 *
 * <p>20261010-chenweihua：本类针对一个<b>极易被误判为「已加权限」</b>的场景。
 * {@code ChainController} 上早就写着 {@code @SaCheckPermission("okr:goal:list")}，
 * 看上去守卫齐全——但功能权限回答的是「你能否使用这个接口」，
 * 数据权限回答的是「你能看谁的数据」。两者是正交的两根轴，缺一根就等于没拦：
 * 任何拥有 okr:goal:list 的人，只要换一个 objectiveId 就能读到别人部门
 * 的 KR 标题、当前指标值、关联任务标题与项目名。
 *
 * <p>链路视图泄露的数据尤其完整：它把「目标 → KR 指标 → 任务 → 项目」
 * 整条业务链一次性铺开，比单个详情接口的信息量更大。因此这里的断言是
 * 「换个身份，链路必须取不到」，而不是「字段有没有值」。
 */
@Tag("dev")
@DisplayName("M12 链路视图：数据权限接线")
class ChainDataScopeTest {

    private static final Long CYCLE = 100L;
    private static final Long DEPT_A = 9L;
    private static final Long DEPT_B = 77L;

    /** 本部门目标 */
    private static final Long OBJ_MINE = 300L;
    /** 他部门目标 */
    private static final Long OBJ_FOREIGN = 301L;

    @Nested
    @DisplayName("单条链路 chainOfKeyResult")
    class SingleChain {

        @Test
        @DisplayName("本部门 KR 的链路可见")
        void shouldAllowOwnDeptChain() {
            Fixture f = Fixture.visibleDeptA();
            OkrChainApplicationService.OkrChainView view = f.service.chainOfKeyResult(f.myKrId);
            assertEquals(f.myKrId, view.keyResult().keyResultId());
        }

        @Test
        @DisplayName("他部门 KR 的链路必须拒绝，且不得泄露任务与项目")
        void shouldRejectForeignKrChain() {
            Fixture f = Fixture.visibleDeptA();
            // 这条 KR 挂在 DEPT_B 的目标下，且带关联任务与项目——一旦放行，
            // 泄露的不只是 KR 标题，还有任务标题、任务负责人、项目名称
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> f.service.chainOfKeyResult(f.foreignKrId));
            assertTrue(ex.getMessage().contains("无权"),
                    "应明确告知无权，而不是让调用方以为 KR 不存在。实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("拿不到可见范围时，任何链路都取不到")
        void shouldRejectWhenDeniesAll() {
            Fixture f = Fixture.deniesAll();
            assertThrows(ServiceException.class, () -> f.service.chainOfKeyResult(f.myKrId));
        }
    }

    @Nested
    @DisplayName("目标下全部链路 chainOfObjective")
    class ObjectiveChains {

        @Test
        @DisplayName("本部门目标的链路列表可见")
        void shouldAllowOwnObjective() {
            Fixture f = Fixture.visibleDeptA();
            List<OkrChainApplicationService.OkrChainView> views =
                    f.service.chainOfObjective(OBJ_MINE);
            assertEquals(1, views.size());
        }

        @Test
        @DisplayName("他部门目标：整批拒绝，不能只过滤掉其中几条")
        void shouldRejectForeignObjective() {
            Fixture f = Fixture.visibleDeptA();
            // 拒绝而不是返回空列表：空列表会让调用方以为「这个目标下没有 KR」，
            // 而真相是「这个目标不属于你」，两者的界面表现与排查方向完全不同
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> f.service.chainOfObjective(OBJ_FOREIGN));
            assertTrue(ex.getMessage().contains("无权"), "实际：" + ex.getMessage());
        }
    }

    @Nested
    @DisplayName("可见范围内的多 KR 收窄")
    class MixedVisibility {

        @Test
        @DisplayName("同目标内跨部门的 KR 也要逐条收窄")
        void shouldNarrowKrLevelWithinVisibleObjective() {
            Fixture f = Fixture.visibleDeptA();
            // 同一个（本部门可见的）目标下，有一条 KR 被单独指定到别的部门。
            // 只判目标会导致这条 KR 跟着目标一起放行——这正是「先判父再判子」的必要性
            Long foreignKrUnderMyObjective = f.krOn(OBJ_MINE, DEPT_B, 999L);
            assertThrows(ServiceException.class,
                    () -> f.service.chainOfKeyResult(foreignKrUnderMyObjective),
                    "目标可见不等于其下所有 KR 可见，KR 自身部门必须再判一次");
        }

        @Test
        @DisplayName("SELF 档位：同部门他人 KR 也不可见")
        void selfShouldNotWidenByDept() {
            Fixture f = Fixture.selfOnly();
            Long colleague = f.krOn(OBJ_MINE, DEPT_A, 2L);
            assertThrows(ServiceException.class, () -> f.service.chainOfKeyResult(colleague));
        }
    }

    // ------------------------------------------------------------------

    /**
     * 20261010-chenweihua：自成一体的夹具，刻意不复用 OkrChainApplicationServiceTest 的桩。
     * 复用会把「别人关心什么过滤条件」一并继承；权限用例一旦继承到放宽的桩，
     * 会静默变成假绿——而假绿的权限测试比没有权限测试更危险。
     */
    private static final class Fixture {

        final OkrChainApplicationService service;
        final Long myKrId;
        final Long foreignKrId;

        private final KrStub krRepo;

        private long krSeq = 500L;

        private Fixture(org.flowengine.okr.application.support.OkrDataScopeResolver resolver,
                        boolean denyAll) {
            ObjStub objRepo = new ObjStub();
            this.krRepo = new KrStub();
            LinkStub linkRepo = new LinkStub();
            TaskStub taskGateway = new TaskStub();
            ProjectStub projectGateway = new ProjectStub();

            objRepo.store(obj(OBJ_MINE, DEPT_A, 1L));
            objRepo.store(obj(OBJ_FOREIGN, DEPT_B, 999L));

            this.myKrId = 501L;
            this.foreignKrId = 502L;
            krRepo.store(kr(myKrId, OBJ_MINE, DEPT_A, 1L));
            krRepo.store(kr(foreignKrId, OBJ_FOREIGN, DEPT_B, 999L));

            // 给两条 KR 都挂上任务与项目：用于证明「拒绝时确实什么都没漏出去」
            linkRepo.rows.add(new FeOkrTaskLink().setId(1L).setKeyResultId(myKrId)
                    .setTaskId(7001L).setObjectiveId(OBJ_MINE).setCycleId(CYCLE)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            linkRepo.rows.add(new FeOkrTaskLink().setId(2L).setKeyResultId(foreignKrId)
                    .setTaskId(7002L).setObjectiveId(OBJ_FOREIGN).setCycleId(CYCLE)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            taskGateway.store(7001L, "本部门任务");
            taskGateway.store(7002L, "他部门机密任务");
            projectGateway.store(900L, "PRJ-A", "本部门项目", 50, "running");
            projectGateway.store(901L, "PRJ-B", "他部门项目", 50, "running");

            this.service = new OkrChainApplicationService(objRepo, krRepo, linkRepo,
                    taskGateway, projectGateway, resolver);
        }

        static Fixture visibleDeptA() {
            return new Fixture(Scopes.forDept(List.of(DEPT_A), 1L, DEPT_A), false);
        }

        static Fixture selfOnly() {
            return new Fixture(Scopes.forUser(1L), false);
        }

        static Fixture deniesAll() {
            return new Fixture(Scopes.deptUnresolvable(1L), true);
        }

        Long krOn(Long objectiveId, Long deptId, Long ownerId) {
            Long id = krSeq++;
            krRepo.store(kr(id, objectiveId, deptId, ownerId));
            return id;
        }

        private static FeOkrObjective obj(Long id, Long deptId, Long ownerId) {
            return new FeOkrObjective().setId(id).setCycleId(CYCLE).setTitle("目标-" + id)
                    .setOwnerId(ownerId).setDeptId(deptId).setLevel(1)
                    .setProjectId(id.equals(OBJ_MINE) ? 900L : 901L)
                    .setProjectNo("PRJ").setDelFlag("0");
        }

        private static FeOkrKeyResult kr(Long id, Long objectiveId, Long deptId, Long ownerId) {
            return new FeOkrKeyResult().setId(id).setObjectiveId(objectiveId).setCycleId(CYCLE)
                    .setTitle("KR-" + id).setOwnerId(ownerId).setDeptId(deptId)
                    .setCurrentValue(new BigDecimal("40")).setTargetValue(new BigDecimal("100"))
                    .setProgress(40).setWeight(BigDecimal.ONE).setDelFlag("0");
        }
    }

    // --- 桩 ---

    private static final class ObjStub implements FeOkrObjectiveRepository {
        private final List<FeOkrObjective> rows = new ArrayList<>();

        void store(FeOkrObjective o) {
            rows.add(o);
        }

        @Override
        public FeOkrObjective selectById(Long id) {
            return rows.stream().filter(o -> id.equals(o.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return rows.stream().filter(o -> ids.contains(o.getId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return rows.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return rows.stream().filter(o -> cycleId.equals(o.getCycleId())
                    && ownerId.equals(o.getOwnerId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return rows.stream().filter(o -> cycleId.equals(o.getCycleId())
                    && deptIds.contains(o.getDeptId())).toList();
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
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(rows),
                    (long) rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrObjective objective) {
            rows.add(objective);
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

    private static final class KrStub implements FeOkrKeyResultRepository {
        private final List<FeOkrKeyResult> rows = new ArrayList<>();

        void store(FeOkrKeyResult k) {
            rows.add(k);
        }

        @Override
        public FeOkrKeyResult selectById(Long id) {
            return rows.stream().filter(k -> id.equals(k.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return rows.stream().filter(k -> ids.contains(k.getId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return rows.stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
            return rows.stream().filter(k -> objectiveIds.contains(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return rows.stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }

        @Override
        public org.flowengine.okr.domain.common.PageResult<FeOkrKeyResult> selectPage(
                int pageNum, int pageSize, Long cycleId, Long objectiveId, Long ownerId,
                String status, String keyword) {
            return org.flowengine.okr.domain.common.PageResult.of(List.copyOf(rows),
                    (long) rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrKeyResult keyResult) {
            rows.add(keyResult);
            return keyResult.getId();
        }

        @Override
        public int update(FeOkrKeyResult keyResult) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public long countByObjectiveId(Long objectiveId) {
            return 0;
        }
    }

    private static final class LinkStub implements FeOkrTaskLinkRepository {
        final List<FeOkrTaskLink> rows = new ArrayList<>();

        @Override
        public FeOkrTaskLink selectById(Long id) {
            return rows.stream().filter(l -> id.equals(l.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(l -> keyResultId.equals(l.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(l -> keyResultIds.contains(l.getKeyResultId())).toList();
        }

        @Override
        public FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId) {
            return rows.stream().filter(l -> keyResultId.equals(l.getKeyResultId())
                    && taskId.equals(l.getTaskId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrTaskLink> selectByTaskId(Long taskId) {
            return rows.stream().filter(l -> taskId.equals(l.getTaskId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByCycleId(Long cycleId) {
            return rows.stream().filter(l -> cycleId.equals(l.getCycleId())).toList();
        }

        @Override
        public Long insert(FeOkrTaskLink link) {
            rows.add(link);
            return link.getId();
        }

        @Override
        public int update(FeOkrTaskLink link) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public int deleteByKrAndTask(Long keyResultId, Long taskId) {
            return 1;
        }
    }

    private static final class TaskStub implements OkrTaskGateway {
        private final java.util.Map<Long, OkrTaskBriefDTO> store = new java.util.HashMap<>();

        void store(Long id, String title) {
            OkrTaskBriefDTO dto = new OkrTaskBriefDTO();
            dto.setTaskId(id);
            dto.setTitle(title);
            dto.setStatus(3);
            dto.setStatusLabel("进行中");
            dto.setProgress(50);
            dto.setFinished(false);
            dto.setOverdue(false);
            store.put(id, dto);
        }

        @Override
        public Map<Long, OkrTaskBriefDTO> mapTaskBriefs(Collection<Long> taskIds) {
            java.util.Map<Long, OkrTaskBriefDTO> r = new java.util.HashMap<>();
            for (Long id : taskIds) {
                OkrTaskBriefDTO d = store.get(id);
                if (d != null) {
                    r.put(id, d);
                }
            }
            return r;
        }

        @Override
        public Map<Integer, Long> createTasksBatch(List<OkrTaskCreateCmd> cmds) {
            return Map.of();
        }

        @Override
        public int unlink(Long keyResultId, Long taskId) {
            return 0;
        }
    }

    private static final class ProjectStub implements OkrProjectGateway {
        private final java.util.Map<Long, OkrProjectBriefDTO> store = new java.util.HashMap<>();

        void store(Long id, String no, String name, Integer progress, String status) {
            OkrProjectBriefDTO dto = new OkrProjectBriefDTO();
            dto.setProjectId(id);
            dto.setProjectNo(no);
            dto.setProjectName(name);
            dto.setProgress(progress);
            dto.setStatus(status);
            store.put(id, dto);
        }

        @Override
        public Map<Long, OkrProjectBriefDTO> mapProjects(Collection<Long> projectIds) {
            java.util.Map<Long, OkrProjectBriefDTO> r = new java.util.HashMap<>();
            for (Long id : projectIds) {
                OkrProjectBriefDTO d = store.get(id);
                if (d != null) {
                    r.put(id, d);
                }
            }
            return r;
        }

        @Override
        public List<OkrProjectBriefDTO> listSelectable(String keyword, int limit) {
            return List.copyOf(store.values());
        }
    }
}
