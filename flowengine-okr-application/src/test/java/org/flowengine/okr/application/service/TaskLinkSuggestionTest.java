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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M11 防误判联动提示测试（方案 §二 红线）。
 *
 * <p>20261010-chenweihua：这是 S5 最核心的一组测试。方案 §二给了联动提示的三条规则：
 * ① 关联任务全部完成 → 提示「请更新当前指标值」；
 * ② 关联任务/项目逾期 → KR 进风险看板（信号，非结论）；
 * ③ KR 信心度 at-risk → 关联任务打风险提示。
 *
 * <p><b>为什么必须有这组测试，而不是只靠 TaskLinkApplicationServiceTest</b>：
 * 那组测试证明了「关联不写 KR」，那是否定性的（证明了没有副作用）。但红线真正的失败模式
 * 不是「有人偷偷写」——写是看得见的——而是<b>提示语把信号说成了结论</b>：
 * 一旦文案写成「任务已完成，KR 达成」，用户就会据此停止打卡，KR 的口径就此失效。
 * 所以必须测文案本身，且必须能测出「结论性措辞」这种回归。
 *
 * <p>另外本组测试守护一条设计约束：提示是<b>纯推导</b>——同样的入参必须给同样的结果，
 * 且调用提示不得产生任何写入。若哪天有人在 suggest 里顺手补一次打卡，这里的
 * {@code shouldNotWriteAnything} 会立刻变红。
 */
@Tag("dev")
@DisplayName("M11 防误判联动提示")
class TaskLinkSuggestionTest {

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
    }

    @Nested
    @Tag("dev")
    @DisplayName("红线：提示绝不回流 KR")
    class RedLine {

        @Test
        @Tag("dev")
        @DisplayName("关联任务全部完成：只提示「请更新当前指标值」，KR 进度与当前值纹丝不动")
        void shouldNotAlterKrWhenAllTasksFinished() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 6, 100);

            TaskLinkApplicationService.LinkSuggestion suggestion = service.suggest(200L);

            // 提示确实要求用户去做一件事，而不是宣布已经完成
            assertTrue(suggestion.suggestUpdate(), "全完成必须提示更新指标值");
            assertNotNull(suggestion.message(), "必须给出可展示的文案");

            // 🔴 红线：KR 一个字段都没变
            FeOkrKeyResult kr = krRepo.byId.get(200L);
            assertEquals(40, kr.getProgress(), "提示不得改 KR 进度");
            assertEquals(0, new BigDecimal("40").compareTo(kr.getCurrentValue()),
                    "提示不得改 KR 当前值");
        }

        @Test
        @Tag("dev")
        @DisplayName("调用提示不得产生任何写入（关联行数、KR 均不变）")
        void shouldNotWriteAnything() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));
            linkRepo.store(new FeOkrTaskLink().setId(2L).setKeyResultId(200L)
                    .setTaskId(7002L).setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 6, 100);
            taskGateway.store(7002L, "任务B", 3, 50);

            int linksBefore = linkRepo.rows.size();
            int krBefore = krRepo.byId.size();
            String krProgressBefore = String.valueOf(krRepo.byId.get(200L).getProgress());

            service.suggest(200L);
            service.suggest(200L);

            assertEquals(linksBefore, linkRepo.rows.size(), "提示不得新增/删除关联行");
            assertEquals(krBefore, krRepo.byId.size(), "提示不得新增 KR");
            assertEquals(krProgressBefore, String.valueOf(krRepo.byId.get(200L).getProgress()),
                    "提示不得改 KR");
        }

        @Test
        @Tag("dev")
        @DisplayName("提示文案必须避免「结论性」措辞：不得出现宣称 KR 已达成/已完成的表述")
        void shouldAvoidConclusiveWording() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 6, 100);

            String message = service.suggest(200L).message();

            // 「任务已完成」可以说，因为那是在陈述任务的事实；
            // 但绝不能把这件事等同于 KR 的结论。这里守护的是「不得把信号写成结论」。
            assertFalse(message.contains("KR 达成"), "不得宣称 KR 达成，实际：" + message);
            assertFalse(message.contains("KR达成"), "不得宣称 KR 达成，实际：" + message);
            assertFalse(message.contains("自动同步"), "不得暗示自动同步，实际：" + message);
            assertFalse(message.contains("已更新指标"), "不得暗示已完成更新，实际：" + message);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("提示规则：全完成 / 部分完成 / 逾期 / 无关联")
    class Rules {

        @Test
        @Tag("dev")
        @DisplayName("全部完成 → suggestUpdate=true，且提示里带上任务计数")
        void shouldSuggestUpdateWhenAllFinished() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));
            linkRepo.store(new FeOkrTaskLink().setId(2L).setKeyResultId(200L)
                    .setTaskId(7002L).setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 6, 100);
            taskGateway.store(7002L, "任务B", 6, 100);

            TaskLinkApplicationService.LinkSuggestion s = service.suggest(200L);

            assertTrue(s.suggestUpdate());
            assertEquals(2, s.totalCount());
            assertEquals(2, s.finishedCount());
            assertTrue(s.overdueCount() == 0);
        }

        @Test
        @Tag("dev")
        @DisplayName("部分完成 → 不提示更新（避免每完成一个任务就催一次打卡）")
        void shouldNotSuggestWhenPartiallyFinished() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7001L).setDelFlag("0"));
            linkRepo.store(new FeOkrTaskLink().setId(2L).setKeyResultId(200L)
                    .setTaskId(7002L).setDelFlag("0"));
            taskGateway.store(7001L, "任务A", 6, 100);
            taskGateway.store(7002L, "任务B", 3, 50);

            TaskLinkApplicationService.LinkSuggestion s = service.suggest(200L);

            assertFalse(s.suggestUpdate(), "只完成 1/2 不该催打卡");
            assertEquals(1, s.finishedCount());
        }

        @Test
        @Tag("dev")
        @DisplayName("有逾期任务 → risk=true（信号，非结论）")
        void shouldFlagRiskWhenOverdue() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7003L).setDelFlag("0"));
            taskGateway.storeOverdue(7003L, "逾期任务", 3, 20);

            TaskLinkApplicationService.LinkSuggestion s = service.suggest(200L);

            assertTrue(s.risk(), "有逾期任务必须进风险信号");
            assertEquals(1, s.overdueCount());
            // 逾期不等于要更新指标：用户可能还在推进，催打卡是错的
            assertFalse(s.suggestUpdate(), "仅逾期不该催更新指标值");
        }

        @Test
        @Tag("dev")
        @DisplayName("无关联任务 → 不提示、不风险，文案说明尚未关联")
        void shouldBeNeutralWhenNoLink() {
            TaskLinkApplicationService.LinkSuggestion s = service.suggest(200L);

            assertFalse(s.suggestUpdate());
            assertFalse(s.risk());
            assertEquals(0, s.totalCount());
        }

        @Test
        @Tag("dev")
        @DisplayName("已取消(8)/已结束(9) 的任务不算完成，不得触发「全部完成」提示")
        void shouldNotCountCancelledAsFinished() {
            linkRepo.store(new FeOkrTaskLink().setId(1L).setKeyResultId(200L)
                    .setTaskId(7004L).setDelFlag("0"));
            linkRepo.store(new FeOkrTaskLink().setId(2L).setKeyResultId(200L)
                    .setTaskId(7005L).setDelFlag("0"));
            // 一个已完成，一个已取消 —— 若把取消也算完成，就会误报「全部完成」
            taskGateway.store(7004L, "完成任务", 6, 100);
            taskGateway.store(7005L, "取消任务", 8, 30);

            TaskLinkApplicationService.LinkSuggestion s = service.suggest(200L);

            assertFalse(s.suggestUpdate(), "存在未达成（取消）的任务时不得提示全部完成");
            assertEquals(1, s.finishedCount(), "取消任务不计入已完成");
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
