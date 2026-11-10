package org.flowengine.okr.application.service;

import org.flowengine.okr.application.support.OkrTestPlanRepos;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M11 支撑度 / 里程碑 / 逾期联动 / 周期任务测试。
 *
 * <p>20261010-chenweihua：M11 剩下这四项的共同点是「<b>都是口径问题，不是功能问题</b>」。
 * 字段早就在表里（link_type / milestone_flag），缺的是「这个字段到底意味着什么」的定义，
 * 而定义错的方式非常微妙：
 *
 * <ul>
 *   <li><b>支撑度</b>：若把支撑任务数当成 KR 的「完成度」，就回到了「任务完成 = KR 达成」的红线。
 *       支撑度只能回答「这个 KR 有几条腿在走」，不能回答「走了多远」。</li>
 *   <li><b>里程碑型</b>：里程碑的价值在于「它必须被跨过」。若把普通任务的完成方式
 *       （progress=100）当成里程碑达成，那么一个标记为里程碑但根本没走到位的任务
 *       会被算作已跨过，KR 的叙事就断了。里程碑只认 finished，不认 progress。</li>
 *   <li><b>逾期联动</b>：逾期要按<b>里程碑优先</b>暴露——一个逾期的里程碑比十个逾期的
 *       普通任务更值得注意，因为它是路径上的断点。混在一个计数里会让最该看到的东西被淹没。</li>
 *   <li><b>周期任务</b>：跨周期挂载必须拒绝。KR 属于某周期，挂上别的周期的任务会让
 *       周期统计凭空多出不属于它的工作量，且双向跳转会指向一个用户在当期看不到的任务。</li>
 * </ul>
 */
@Tag("dev")
@DisplayName("M11 支撑度/里程碑/逾期/周期任务")
class TaskLinkSemanticsTest {

    private StubLinkRepository linkRepo;
    private StubKeyResultRepository krRepo;
    private StubTaskGateway taskGateway;
    private TaskLinkApplicationService service;

    @BeforeEach
    void setUp() {
        linkRepo = new StubLinkRepository();
        krRepo = new StubKeyResultRepository();
        taskGateway = new StubTaskGateway();
        // 20261010-chenweihua：本类测关联语义与红线（任务完成率不得回流 KR），
        // 数据权限不参与，故传空目标仓库 + ALL 档位；权限接线由 TaskLinkDataScopeTest 覆盖。
        // 末位是目标服务：KR 可见性统一走「目标六档可读 ⇒ KR 可读」，本类是 ALL 档位，不参与命题
        service = new TaskLinkApplicationService(linkRepo, krRepo, taskGateway,
                Scopes.noObjectives(), Scopes.permissive(), OkrTestPlanRepos.noPlans(), Scopes.ignoreVisibility());

        // 周期 100 的两个 KR
        krRepo.store(kr(200L, 300L, 100L));
        krRepo.store(kr(201L, 300L, 100L));
    }

    private FeOkrKeyResult kr(Long id, Long objectiveId, Long cycleId) {
        return new FeOkrKeyResult().setId(id)
                .setObjectiveId(objectiveId).setCycleId(cycleId).setOwnerId(1L).setDeptId(9L)
                .setTitle("KR-" + id)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                .setCurrentValue(new BigDecimal("40")).setProgress(40)
                .setDelFlag("0");
    }

    private void link(Long krId, Long taskId, String linkType, String milestone) {
        linkRepo.rows.add(new FeOkrTaskLink().setId(taskId).setKeyResultId(krId)
                .setObjectiveId(300L).setCycleId(100L).setTaskId(taskId)
                .setLinkType(linkType).setMilestoneFlag(milestone).setDelFlag("0"));
    }

    @Nested
    @Tag("dev")
    @DisplayName("支撑度")
    class Support {

        @Test
        @Tag("dev")
        @DisplayName("支撑度只数「有几条腿在走」，绝不含任何比例/进度语义")
        void shouldCountSupportNodesWithoutRatio() {
            link(200L, 7001L, "support", "0");
            link(200L, 7002L, "support", "0");
            link(200L, 7003L, "support", "0");
            taskGateway.store(7001L, "任务A", 6, 100);
            taskGateway.store(7002L, "任务B", 3, 50);
            taskGateway.store(7003L, "任务C", 3, 10);

            TaskLinkApplicationService.LinkProfile p = service.profile(200L);

            assertEquals(3, p.supportCount(), "支撑任务数");
            assertEquals(0, p.milestoneCount());
            // 3 个任务里完成 1 个 —— 若这里出现 0.33 之类的比例，就埋下了「用它当 KR 进度」的祸根
            assertEquals(1, p.finishedCount());
        }

        @Test
        @Tag("dev")
        @DisplayName("无关联任务时支撑度为 0，不得返回 null 或除零异常")
        void shouldHandleEmpty() {
            TaskLinkApplicationService.LinkProfile p = service.profile(200L);
            assertEquals(0, p.supportCount());
            assertEquals(0, p.milestoneCount());
            assertFalse(p.hasMilestone());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("里程碑型")
    class Milestone {

        @Test
        @Tag("dev")
        @DisplayName("进度 100% 但未走状态机的里程碑不算跨过——里程碑只认 finished")
        void milestoneRequiresFinishedNotProgress() {
            link(200L, 7001L, "milestone", "1");
            // 进度已 100 但状态仍是「进行中」：还在走，没被跨过
            taskGateway.store(7001L, "里程碑任务", 3, 100);

            TaskLinkApplicationService.LinkProfile p = service.profile(200L);

            assertEquals(1, p.milestoneCount());
            assertTrue(p.hasMilestone());
            assertFalse(p.milestonesAllReached(), "progress=100 不等于里程碑达成");
            assertEquals(0, p.reachedMilestoneCount());
        }

        @Test
        @Tag("dev")
        @DisplayName("全部里程碑被跨过时 milestonesAllReached=true（这是提示「该看指标了」的最佳时机）")
        void shouldDetectAllMilestonesReached() {
            link(200L, 7001L, "milestone", "1");
            link(200L, 7002L, "milestone", "1");
            taskGateway.store(7001L, "里程碑1", 6, 100);
            taskGateway.store(7002L, "里程碑2", 6, 100);

            TaskLinkApplicationService.LinkProfile p = service.profile(200L);

            assertEquals(2, p.milestoneCount());
            assertEquals(2, p.reachedMilestoneCount());
            assertTrue(p.milestonesAllReached());
            // 有里程碑时，里程碑跨完就是「请更新指标值」的触发点
            assertTrue(p.suggestUpdate());
        }

        @Test
        @Tag("dev")
        @DisplayName("有里程碑时，里程碑未跨完即使用普通任务全完成也不催更新指标")
        void shouldNotSuggestWhenMilestoneOutstanding() {
            link(200L, 7001L, "support", "0");
            link(200L, 7002L, "milestone", "1");
            taskGateway.store(7001L, "普通任务", 6, 100);
            taskGateway.store(7002L, "里程碑", 3, 60);

            TaskLinkApplicationService.LinkProfile p = service.profile(200L);

            assertTrue(p.finishedCount() == p.supportCount(), "普通任务确实都完成了");
            assertFalse(p.suggestUpdate(), "存在未跨过的里程碑时不该催更新指标");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("逾期联动")
    class OverdueLink {

        @Test
        @Tag("dev")
        @DisplayName("逾期按里程碑优先暴露：分别给出逾期里程碑数与逾期普通任务数")
        void shouldSeparateOverdueMilestones() {
            link(200L, 7001L, "milestone", "1");
            link(200L, 7002L, "support", "0");
            link(200L, 7003L, "support", "0");
            taskGateway.storeOverdue(7001L, "逾期里程碑", 3, 30);
            taskGateway.storeOverdue(7002L, "逾期任务1", 3, 20);
            taskGateway.store(7003L, "正常任务", 3, 20);

            TaskLinkApplicationService.LinkProfile p = service.profile(200L);

            assertEquals(2, p.overdueCount());
            assertEquals(1, p.overdueMilestoneCount(), "逾期里程碑必须单独可见");
            assertTrue(p.risk());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("周期任务校验")
    class CycleGuard {

        @Test
        @Tag("dev")
        @DisplayName("挂载时必须显式声明任务所属周期；周期不一致直接拒绝")
        void shouldRejectCrossCycleTask() {
            // 这是「周期任务」项的落实：任务域的任务本就属于某个周期，
            // 挂到别的周期的 KR 上会让周期统计凭空多出工作量
            org.flowengine.common.core.exception.ServiceException ex =
                    org.junit.jupiter.api.Assertions.assertThrows(
                            org.flowengine.common.core.exception.ServiceException.class,
                            () -> service.linkWithCycleCheck(200L, 7001L, 999L));
            assertTrue(ex.getMessage().contains("周期"), "实际消息：" + ex.getMessage());
            assertEquals(0, linkRepo.rows.size(), "校验失败不得写入关联行");
        }

        @Test
        @Tag("dev")
        @DisplayName("周期一致时正常挂载")
        void shouldAllowSameCycle() {
            taskGateway.store(7001L, "任务A", 3, 30);
            Long id = service.linkWithCycleCheck(200L, 7001L, 100L);
            assertEquals(1, linkRepo.rows.size());
            assertEquals(100L, linkRepo.rows.getFirst().getCycleId());
        }

        @Test
        @Tag("dev")
        @DisplayName("任务未声明周期时放行（任务域不一定有周期概念，不能因缺失就拒绝）")
        void shouldAllowNullTaskCycle() {
            taskGateway.store(7001L, "任务A", 3, 30);
            service.linkWithCycleCheck(200L, 7001L, null);
            assertEquals(1, linkRepo.rows.size());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("双向跳转")
    class Bidirectional {

        @Test
        @Tag("dev")
        @DisplayName("KR 侧可拿到跳转任务所需的最小字段（id + 编号 + 标题）")
        void shouldExposeJumpFields() {
            link(200L, 7001L, "support", "0");
            taskGateway.store(7001L, "任务A", 3, 30);
            taskGateway.briefMap.get(7001L).setTaskNo("TASK-0001");

            List<OkrTaskBriefDTO> rows = service.listTaskBriefs(200L);

            assertEquals("TASK-0001", rows.getFirst().getTaskNo(), "跳转需要任务编号");
            assertEquals(7001L, rows.getFirst().getTaskId(), "跳转需要任务 id");
            assertEquals("任务A", rows.getFirst().getTitle(), "跳转需要标题");
        }
    }

    // ---------- 内存桩 ----------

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
            storeInternal(taskId, title, status, progress, false);
        }

        void storeOverdue(Long taskId, String title, Integer status, Integer progress) {
            storeInternal(taskId, title, status, progress, true);
        }

        private void storeInternal(Long taskId, String title, Integer status,
                                   Integer progress, boolean overdue) {
            OkrTaskBriefDTO dto = new OkrTaskBriefDTO();
            dto.setTaskId(taskId);
            dto.setTitle(title);
            dto.setStatus(status);
            dto.setProgress(progress);
            dto.setFinished(status != null && status == 6);
            dto.setOverdue(overdue);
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
}
