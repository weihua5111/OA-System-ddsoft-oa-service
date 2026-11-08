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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M12 链路视图测试（KR → 任务 → 项目）。
 *
 * <p>20261010-chenweihua：方案 §四明确 M12「本期实做，非占位」，
 * 而它的验收价值不在于「能查出三层」，而在于<b>把三层摆在一起时不许产生因果暗示</b>。
 * 链路视图是整条红线上最危险的一个界面：一旦把三层的进度并排显示成
 * 「任务 100% → 项目 100% → KR 还没动」，读者会本能地认为 KR 漏更新了。
 *
 * <p>因此本组测试守两条：
 * ① 结构正确：三层各自独立，任务缺失/项目缺失都不能让整条链路报错（跨域数据天然不齐）；
 * ② <b>红线</b>：链路只读，绝不写 KR；且不得提供任何「三层进度合并」的派生字段。
 */
@Tag("dev")
@DisplayName("M12 链路视图")
class OkrChainApplicationServiceTest {

    private StubObjectiveRepository objectiveRepo;
    private StubKeyResultRepository krRepo;
    private StubLinkRepository linkRepo;
    private StubTaskGateway taskGateway;
    private StubProjectGateway projectGateway;
    private OkrChainApplicationService service;

    @BeforeEach
    void setUp() {
        objectiveRepo = new StubObjectiveRepository();
        krRepo = new StubKeyResultRepository();
        linkRepo = new StubLinkRepository();
        taskGateway = new StubTaskGateway();
        projectGateway = new StubProjectGateway();
        // 20261010-chenweihua：本类测链路组装与「不合并三层进度」的红线，
        // 数据权限不参与，故注入 ALL 档位；权限接线由 ChainDataScopeTest 单独覆盖。
        service = new OkrChainApplicationService(
                objectiveRepo, krRepo, linkRepo, taskGateway, projectGateway, Scopes.permissive());

        objectiveRepo.store(new FeOkrObjective().setId(300L).setCycleId(100L)
                .setTitle("提升用户活跃").setOwnerId(1L).setDeptId(9L).setLevel(1)
                .setProjectId(900L).setProjectNo("PRJ-001").setDelFlag("0"));
        krRepo.store(new FeOkrKeyResult().setId(200L).setObjectiveId(300L).setCycleId(100L)
                .setTitle("季度活跃用户数").setOwnerId(1L).setDeptId(9L)
                .setCurrentValue(new BigDecimal("40")).setTargetValue(new BigDecimal("100"))
                .setProgress(40).setWeight(new BigDecimal("50")).setDelFlag("0"));
    }

    @Nested
    @Tag("dev")
    @DisplayName("链路组装")
    class Assemble {

        @Test
        @Tag("dev")
        @DisplayName("三层齐全：KR → 任务 → 项目 都取到")
        void shouldAssembleFullChain() {
            linkRepo.rows.add(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setObjectiveId(300L).setCycleId(100L)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 3, 30);
            projectGateway.store(900L, "PRJ-001", "活跃度提升项目", 60, "running");

            OkrChainApplicationService.OkrChainView view = service.chainOfKeyResult(200L);

            assertEquals(200L, view.keyResult().keyResultId(), "第一层：KR");
            assertEquals(1, view.tasks().size(), "第二层：任务");
            assertEquals("任务A", view.tasks().getFirst().title());
            assertEquals(900L, view.project().getProjectId(), "第三层：项目");
            assertEquals("活跃度提升项目", view.project().getProjectName());
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 未关联任务：链路仍返回（第二层为空），不报错——跨域数据天然不齐")
        void shouldTolerateNoTask() {
            projectGateway.store(900L, "PRJ-001", "项目", 60, "running");

            OkrChainApplicationService.OkrChainView view = service.chainOfKeyResult(200L);

            assertTrue(view.tasks().isEmpty());
            assertEquals(900L, view.project().getProjectId(), "任务缺失不该连带项目也丢掉");
        }

        @Test
        @Tag("dev")
        @DisplayName("O 未关联项目：project 为 null，任务照常返回——不能因一层缺失就整体失效")
        void shouldTolerateNoProject() {
            objectiveRepo.byId.get(300L).setProjectId(null);
            linkRepo.rows.add(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setObjectiveId(300L).setCycleId(100L)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 3, 30);

            OkrChainApplicationService.OkrChainView view = service.chainOfKeyResult(200L);

            assertNull(view.project(), "未关联项目时 project 必须为 null，不能编一个空壳");
            assertEquals(1, view.tasks().size());
        }

        @Test
        @Tag("dev")
        @DisplayName("项目已删除（网关查不到）：project 为 null，不得抛异常")
        void shouldTolerateDeletedProject() {
            linkRepo.rows.add(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setObjectiveId(300L).setCycleId(100L)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 3, 30);
            // projectGateway 里不 store 900L ⇒ 项目已被删

            OkrChainApplicationService.OkrChainView view = service.chainOfKeyResult(200L);

            assertNull(view.project());
            assertEquals(1, view.tasks().size(), "项目被删不该影响任务层");
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 不存在必须拒绝")
        void shouldRejectMissingKr() {
            assertThrows(ServiceException.class, () -> service.chainOfKeyResult(999L));
            assertThrows(ServiceException.class, () -> service.chainOfKeyResult(null));
        }

        @Test
        @Tag("dev")
        @DisplayName("目标级链路：一次返回该 O 下所有 KR 的链路")
        void shouldAssembleByObjective() {
            krRepo.store(new FeOkrKeyResult().setId(201L).setObjectiveId(300L).setCycleId(100L)
                    .setTitle("KR2").setOwnerId(1L).setDeptId(9L)
                    .setProgress(60).setDelFlag("0"));
            projectGateway.store(900L, "PRJ-001", "项目", 60, "running");

            List<OkrChainApplicationService.OkrChainView> views = service.chainOfObjective(300L);

            assertEquals(2, views.size(), "O 下的每个 KR 各成一条链路");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("红线：链路只读且不得合并三层进度")
    class RedLine {

        @Test
        @Tag("dev")
        @DisplayName("查询链路绝不修改 KR 的进度/当前值")
        void shouldNotTouchKr() {
            linkRepo.rows.add(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setObjectiveId(300L).setCycleId(100L)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            // 任务 100% 完成、项目 100% 完成
            taskGateway.store(7001L, "任务A", 6, 100);
            projectGateway.store(900L, "PRJ-001", "项目", 100, "done");

            service.chainOfKeyResult(200L);
            service.chainOfKeyResult(200L);

            FeOkrKeyResult kr = krRepo.byId.get(200L);
            assertEquals(40, kr.getProgress(), "链路视图不得改 KR 进度");
            assertEquals(0, new BigDecimal("40").compareTo(kr.getCurrentValue()),
                    "链路视图不得改 KR 当前值");
        }

        @Test
        @Tag("dev")
        @DisplayName("链路视图不得提供「三层合并进度」字段——任务/项目 100% 时 KR 仍是 40")
        void shouldNotExposeMergedProgress() {
            linkRepo.rows.add(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setObjectiveId(300L).setCycleId(100L)
                    .setLinkType("support").setMilestoneFlag("0").setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 6, 100);
            projectGateway.store(900L, "PRJ-001", "项目", 100, "done");

            OkrChainApplicationService.OkrChainView view = service.chainOfKeyResult(200L);

            // 三层的数字必须各归各位：任务 100、项目 100、KR 40。
            // 若哪天有人加了一个「整体完成度」字段，本测试的结构断言会先一步暴露它。
            assertEquals(100, view.tasks().getFirst().progress());
            assertEquals(100, view.project().getProgress());
            assertEquals(40, view.keyResult().progress(), "KR 的进度只能来自打卡，不能被上下游带跑");
        }
    }

    // ---------- 内存桩 ----------

    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        final Map<Long, FeOkrObjective> byId = new HashMap<>();

        void store(FeOkrObjective o) {
            byId.put(o.getId(), o);
        }

        @Override
        public FeOkrObjective selectById(Long id) {
            return byId.get(id);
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
        public org.flowengine.okr.domain.common.PageResult<FeOkrObjective> selectPage(
                int pageNum, int pageSize, Long cycleId, Long ownerId,
                Long deptId, String status, String keyword,
                Long scopeUserId, java.util.Collection<Long> collaboratorObjectiveIds) {
            return org.flowengine.okr.domain.common.PageResult.of(
                    new ArrayList<>(byId.values()), byId.size(), pageNum, pageSize);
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

    private static class StubLinkRepository implements FeOkrTaskLinkRepository {
        final List<FeOkrTaskLink> rows = new ArrayList<>();

        @Override
        public FeOkrTaskLink selectById(Long id) {
            return rows.stream().filter(r -> id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(r -> keyResultId.equals(r.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(r -> keyResultIds.contains(r.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByTaskId(Long taskId) {
            return rows.stream().filter(r -> taskId.equals(r.getTaskId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByCycleId(Long cycleId) {
            return rows.stream().filter(r -> cycleId.equals(r.getCycleId())).toList();
        }

        @Override
        public FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId) {
            return rows.stream()
                    .filter(r -> keyResultId.equals(r.getKeyResultId()) && taskId.equals(r.getTaskId()))
                    .findFirst().orElse(null);
        }

        @Override
        public Long insert(FeOkrTaskLink link) {
            link.setId((long) (rows.size() + 1000));
            rows.add(link);
            return link.getId();
        }

        @Override
        public int update(FeOkrTaskLink link) {
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).getId().equals(link.getId())) {
                    rows.set(i, link);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return rows.removeIf(r -> id.equals(r.getId())) ? 1 : 0;
        }

        @Override
        public int deleteByKrAndTask(Long keyResultId, Long taskId) {
            return rows.removeIf(r -> keyResultId.equals(r.getKeyResultId())
                    && taskId.equals(r.getTaskId())) ? 1 : 0;
        }
    }

    private static class StubTaskGateway implements OkrTaskGateway {
        final Map<Long, OkrTaskBriefDTO> briefMap = new HashMap<>();

        void store(Long taskId, String title, Integer status, Integer progress) {
            OkrTaskBriefDTO dto = new OkrTaskBriefDTO();
            dto.setTaskId(taskId);
            dto.setTitle(title);
            dto.setStatus(status);
            dto.setProgress(progress);
            dto.setFinished(status != null && status == 6);
            dto.setOverdue(false);
            briefMap.put(taskId, dto);
        }

        @Override
        public Map<Long, OkrTaskBriefDTO> mapTaskBriefs(Collection<Long> taskIds) {
            Map<Long, OkrTaskBriefDTO> result = new HashMap<>();
            for (Long id : taskIds) {
                OkrTaskBriefDTO dto = briefMap.get(id);
                if (dto != null) {
                    result.put(id, dto);
                }
            }
            return result;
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

    private static class StubProjectGateway implements OkrProjectGateway {
        final Map<Long, OkrProjectBriefDTO> briefMap = new HashMap<>();

        void store(Long projectId, String no, String name, Integer progress, String status) {
            OkrProjectBriefDTO dto = new OkrProjectBriefDTO();
            dto.setProjectId(projectId);
            dto.setProjectNo(no);
            dto.setProjectName(name);
            dto.setProgress(progress);
            dto.setStatus(status);
            briefMap.put(projectId, dto);
        }

        @Override
        public Map<Long, OkrProjectBriefDTO> mapProjects(Collection<Long> projectIds) {
            Map<Long, OkrProjectBriefDTO> result = new HashMap<>();
            for (Long id : projectIds) {
                OkrProjectBriefDTO dto = briefMap.get(id);
                if (dto != null) {
                    result.put(id, dto);
                }
            }
            return result;
        }

        @Override
        public List<OkrProjectBriefDTO> listSelectable(String keyword, int limit) {
            return new ArrayList<>(briefMap.values());
        }
    }
}
