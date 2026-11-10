package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestPlanRepos;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务关联应用服务测试（方案 §4 M9，最易出错的一块）。
 *
 * <p>20261010-chenweihua：本测试重点守住 M9 的两条红线：
 * ① 关联绝不改变 KR 的 currentValue / progress（否则退化成「任务完成即 KR 达成」）；
 * ② 重复关联必须被挡住（唯一索引在库层，应用层也要给出可读错误）。
 */
@Tag("dev")
@DisplayName("任务关联应用服务")
class TaskLinkApplicationServiceTest {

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
                .setObjectiveId(300L).setCycleId(100L).setOwnerId(1L)
                .setMetricType("numeric").setDirection("increase")
                .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                .setCurrentValue(new BigDecimal("40")).setProgress(40)
                .setDelFlag("0"));

        taskGateway.store(7001L, "任务A", 6, 100);
        taskGateway.store(7002L, "任务B", 3, 50);
    }

    @Nested
    @Tag("dev")
    @DisplayName("关联任务")
    class Link {

        @Test
        @Tag("dev")
        @DisplayName("关联任务：写入关联行，且绝不改变 KR 的 currentValue / progress")
        void shouldNotTouchKrProgress() {
            FeOkrTaskLink link = new FeOkrTaskLink()
                    .setKeyResultId(200L).setTaskId(7001L).setLinkType("support");

            service.link(link);

            assertEquals(1, linkRepo.rows.size());
            FeOkrTaskLink saved = linkRepo.rows.getFirst();
            assertEquals(300L, saved.getObjectiveId());
            assertEquals(100L, saved.getCycleId());

            // M9 红线：任务已 100% 完成，但 KR 的 progress 必须还是 40
            FeOkrKeyResult kr = krRepo.byId.get(200L);
            assertEquals(40, kr.getProgress(), "关联任务绝不能改 KR 进度");
            assertEquals(0, new BigDecimal("40").compareTo(kr.getCurrentValue()),
                    "关联任务绝不能改 KR 当前值");
        }

        @Test
        @Tag("dev")
        @DisplayName("重复关联同一任务必须拒绝")
        void shouldRejectDuplicateLink() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));

            FeOkrTaskLink link = new FeOkrTaskLink().setKeyResultId(200L).setTaskId(7001L);

            ServiceException ex = assertThrows(ServiceException.class, () -> service.link(link));
            assertTrue(ex.getMessage().contains("已关联"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("关联不存在的任务必须拒绝（经网关校验）")
        void shouldRejectMissingTask() {
            FeOkrTaskLink link = new FeOkrTaskLink().setKeyResultId(200L).setTaskId(9999L);

            ServiceException ex = assertThrows(ServiceException.class, () -> service.link(link));
            assertTrue(ex.getMessage().contains("任务"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("KR 不存在必须拒绝")
        void shouldRejectMissingKr() {
            FeOkrTaskLink link = new FeOkrTaskLink().setKeyResultId(999L).setTaskId(7001L);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.link(link));
            assertTrue(ex.getMessage().contains("关键结果"), "实际消息：" + ex.getMessage());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("展示关联任务")
    class Display {

        @Test
        @Tag("dev")
        @DisplayName("查 KR 关联任务：经网关补全任务信息，已删除的任务直接跳过")
        void shouldEnrichViaGateway() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));
            linkRepo.store(new FeOkrTaskLink().setId(2L).setKeyResultId(200L)
                    .setTaskId(8888L).setDelFlag("0"));

            List<OkrTaskBriefDTO> rows = service.listTaskBriefs(200L);

            // 8888 在后端不存在，不应出现在结果里（返回带 null 的 entry 会让前端每处取值都要判空）
            assertEquals(1, rows.size());
            assertEquals("任务A", rows.getFirst().getTitle());
        }

        @Test
        @Tag("dev")
        @DisplayName("关联任务全部完成也不改变 KR 进度——仅作为信号返回")
        void shouldExposeFinishedSignal() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));

            List<OkrTaskBriefDTO> rows = service.listTaskBriefs(200L);

            assertEquals(Boolean.TRUE, rows.getFirst().getFinished());
            assertEquals(40, krRepo.byId.get(200L).getProgress(), "任务完成信号不得回流到 KR 进度");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("解绑")
    class Unlink {

        @Test
        @Tag("dev")
        @DisplayName("解绑：删除关联行，任务本身不受影响")
        void shouldRemoveLinkOnly() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));

            service.unlink(200L, 7001L);

            assertTrue(linkRepo.rows.isEmpty());
            // 任务仍存在于任务域（解绑 ≠ 删任务）
            assertEquals("任务A", taskGateway.briefMap.get(7001L).getTitle());
        }

        @Test
        @Tag("dev")
        @DisplayName("解绑不存在的关联必须拒绝")
        void shouldRejectUnlinkMissing() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.unlink(200L, 7001L));
            assertTrue(ex.getMessage().contains("未关联") || ex.getMessage().contains("不存在"),
                    "实际消息：" + ex.getMessage());
        }
    }

    // ---------- 内存桩 ----------

    private static class StubLinkRepository implements FeOkrTaskLinkRepository {
        final List<FeOkrTaskLink> rows = new ArrayList<>();

        void store(FeOkrTaskLink l) {
            rows.add(l);
        }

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
            // 状态语义由网关解释：只有 6 才算完成
            dto.setFinished(status != null && status == 6);
            dto.setOverdue(false);
            briefMap.put(taskId, dto);
        }

        @Override
        public Map<Long, OkrTaskBriefDTO> mapTaskBriefs(Collection<Long> taskIds) {
            Map<Long, OkrTaskBriefDTO> result = new HashMap<>();
            for (Long id : taskIds) {
                OkrTaskBriefDTO dto = briefMap.get(id);
                // 缺失的任务不出现在结果里
                if (dto != null) {
                    result.put(id, dto);
                }
            }
            return result;
        }

        @Override
        public Map<Integer, Long> createTasksBatch(List<org.flowengine.okr.domain.gateway.OkrTaskCreateCmd> cmds) {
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
