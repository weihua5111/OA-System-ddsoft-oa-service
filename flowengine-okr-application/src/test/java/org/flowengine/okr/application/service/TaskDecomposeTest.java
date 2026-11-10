package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M11 一键拆解测试（方案 §5.5）。
 *
 * <p>20261010-chenweihua：一键拆解是 M11 里唯一一处 OKR <b>向任务域写入</b>的能力，
 * 也是跨域风险最集中的地方。本组测试守三件事：
 * ① 拆解出的任务必须自动挂回原 KR（否则用户拆完还得手动挂一遍，功能等于没做）；
 * ② 拆解过程绝不改 KR 的任何指标字段（红线在「建任务」这条路径上同样成立）；
 * ③ 任一条任务创建失败必须整批失败——半截数据比不拆更糟，因为用户无法判断
 *    「已创建的那些要不要删」。
 */
@Tag("dev")
@DisplayName("M11 一键拆解")
class TaskDecomposeTest {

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

        krRepo.store(new FeOkrKeyResult().setId(200L)
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L).setDeptId(9L)
                .setTitle("季度活跃用户数")
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                .setCurrentValue(new BigDecimal("40")).setProgress(40)
                .setDelFlag("0"));
    }

    private OkrTaskCreateCmd cmd(String title) {
        OkrTaskCreateCmd cmd = new OkrTaskCreateCmd();
        cmd.setTitle(title);
        cmd.setOwnerId(1L);
        cmd.setDeptId(9L);
        return cmd;
    }

    @Nested
    @Tag("dev")
    @DisplayName("拆解并回挂")
    class Decompose {

        @Test
        @Tag("dev")
        @DisplayName("一键拆解：任务建在任务域，且自动挂回原 KR")
        void shouldCreateAndLink() {
            List<Long> linkIds = service.decompose(200L,
                    List.of(cmd("任务一"), cmd("任务二"), cmd("任务三")));

            assertEquals(3, linkIds.size());
            assertEquals(3, taskGateway.created.size(), "任务必须真的建在任务域");

            List<FeOkrTaskLink> rows = linkRepo.rows;
            assertEquals(3, rows.size(), "拆解出的任务必须自动挂回 KR");
            assertTrue(rows.stream().allMatch(r -> 200L == r.getKeyResultId()),
                    "所有关联必须指向原 KR");
            assertTrue(rows.stream().allMatch(r -> 300L == r.getObjectiveId()),
                    "关联行必须继承 KR 的目标，否则统计漏掉");
            assertTrue(rows.stream().allMatch(r -> 100L == r.getCycleId()),
                    "关联行必须继承 KR 的周期");
        }

        @Test
        @Tag("dev")
        @DisplayName("一键拆解：任务标题为空必须整批拒绝")
        void shouldRejectBlankTitle() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.decompose(200L, List.of(cmd("任务一"), cmd("  "))));
            assertTrue(ex.getMessage().contains("标题"), "实际消息：" + ex.getMessage());
            assertEquals(0, linkRepo.rows.size(), "校验失败不得留下半截关联");
        }

        @Test
        @Tag("dev")
        @DisplayName("一键拆解：命令列表为空必须拒绝")
        void shouldRejectEmptyCmds() {
            assertThrows(ServiceException.class, () -> service.decompose(200L, List.of()));
            assertThrows(ServiceException.class, () -> service.decompose(200L, null));
        }

        @Test
        @Tag("dev")
        @DisplayName("一键拆解：KR 不存在必须拒绝，且不得建任何任务")
        void shouldRejectMissingKr() {
            assertThrows(ServiceException.class,
                    () -> service.decompose(999L, List.of(cmd("任务一"))));
            assertEquals(0, taskGateway.created.size(), "KR 不存在时不得向任务域写入");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 一键拆解绝不改变 KR 的进度/当前值/目标值")
        void shouldNotTouchKrMetrics() {
            service.decompose(200L, List.of(cmd("任务一"), cmd("任务二")));

            FeOkrKeyResult kr = krRepo.byId.get(200L);
            assertEquals(40, kr.getProgress(), "拆解任务不得改 KR 进度");
            assertEquals(0, new BigDecimal("40").compareTo(kr.getCurrentValue()),
                    "拆解任务不得改 KR 当前值");
            assertEquals(0, new BigDecimal("100").compareTo(kr.getTargetValue()),
                    "拆解任务不得改 KR 目标值");
        }

        @Test
        @Tag("dev")
        @DisplayName("任务创建中途失败时不得继续挂载后续任务（整批失败）")
        void shouldFailWholeBatchWhenGatewayFails() {
            taskGateway.failAtTitle = "任务二";

            assertThrows(RuntimeException.class,
                    () -> service.decompose(200L, List.of(cmd("任务一"), cmd("任务二"), cmd("任务三"))));

            // 事务回滚由 Spring 保证（本单测无事务上下文，故不断言回滚本身）。
            // 这里断言的是「失败点之后不再继续」——第三个任务根本没被提交给任务域。
            // 若实现里对异常吞掉再 continue，就会多挂上第三个任务，这条断言会变红。
            assertTrue(taskGateway.created.size() < 3, "失败后不得继续创建后续任务，实际创建数："
                    + taskGateway.created.size());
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
        final List<OkrTaskCreateCmd> created = new ArrayList<>();
        String failAtTitle;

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
            Map<Integer, Long> result = new HashMap<>();
            for (int i = 0; i < cmds.size(); i++) {
                OkrTaskCreateCmd c = cmds.get(i);
                if (c.getTitle() != null && c.getTitle().equals(failAtTitle)) {
                    throw new IllegalStateException("任务域拒绝创建：" + c.getTitle());
                }
                created.add(c);
                result.put(i, 8000L + created.size());
            }
            return result;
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
