package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrPlanRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 打卡关联计划/任务的归属校验。
 *
 * <p>开发时间：2026-11-10 作者：chenweihua
 *
 * <p>产品规则「kr 有打卡要关联计划任务」的三条判据，加上<b>向后兼容</b>这一条同样重要的命题：
 * 没有计划的历史 KR 打卡必须一字不变地成功——老页面还不认识 planId，
 * 一旦给它加了必填，全部存量打卡入口当场报 500。
 *
 * <p>四条拒绝路径都在 {@code assertPlanTaskMatched} 内抛出，所以桩只需铺到 KR 取回为止；
 * 两条放行路径走完整 {@code submit}，用里程碑型 KR（无指标值）把回写挡在门外，
 * 免得把打卡测试变成进度算法的第二次覆盖。
 */
@Tag("dev")
@Tag("local")
@DisplayName("OKR 打卡关联计划任务")
class CheckinPlanTaskTest {

    private static final Long KR_ID = 300L;
    private static final Long CYCLE_ID = 100L;
    private static final Long PLAN_ID = 11L;
    private static final Long OTHER_PLAN_ID = 12L;
    private static final Long OWNER_ID = 100L;
    private static final Long TASK_ID = 1L;

    private FeOkrCheckinRepository checkinRepository;
    private FeOkrCycleRepository cycleRepository;
    private FeOkrKeyResultRepository keyResultRepository;
    private FeOkrPlanRepository planRepository;
    private FeOkrTaskLinkRepository taskLinkRepository;
    private CheckinApplicationService service;

    @BeforeEach
    void setUp() {
        checkinRepository = mock(FeOkrCheckinRepository.class);
        cycleRepository = mock(FeOkrCycleRepository.class);
        keyResultRepository = mock(FeOkrKeyResultRepository.class);
        planRepository = mock(FeOkrPlanRepository.class);
        taskLinkRepository = mock(FeOkrTaskLinkRepository.class);
        service = new CheckinApplicationService(checkinRepository, cycleRepository, keyResultRepository,
                // 六档可见性不是本类命题，且放行路径在读计划之前就过了周期校验，这里用不到它
                Scopes.noObjectives(), Scopes.permissive(), planRepository, taskLinkRepository,
                Scopes.ignoreVisibility());

        when(keyResultRepository.selectById(KR_ID)).thenReturn(milestoneKr());
        when(checkinRepository.insert(any())).thenReturn(99L);
    }

    // ==================== 拒绝路径 ====================

    @Test
    @DisplayName("该 KR 已有计划却不选计划 → 拒绝")
    void requiresPlanWhenKrHasPlans() {
        when(planRepository.countByKrId(KR_ID)).thenReturn(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(weekCard()));

        assertEquals("本次打卡请选择对应的计划", ex.getMessage());
        verify(checkinRepository, never()).insert(any());
    }

    @Test
    @DisplayName("计划不存在或已删除 → 拒绝")
    void rejectsRemovedPlan() {
        when(planRepository.findById(PLAN_ID)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(weekCard().setPlanId(PLAN_ID)));

        assertEquals("计划不存在或已删除", ex.getMessage());
    }

    @Test
    @DisplayName("计划挂在别的 KR 下 → 拒绝（否则周报把进展记到别人的分支）")
    void rejectsPlanOfAnotherKr() {
        when(planRepository.findById(PLAN_ID)).thenReturn(plan(PLAN_ID, 999L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(weekCard().setPlanId(PLAN_ID)));

        assertEquals("计划不属于该关键结果，请重新选择", ex.getMessage());
    }

    @Test
    @DisplayName("任务没关联到这个 KR → 拒绝")
    void rejectsUnlinkedTask() {
        when(planRepository.findById(PLAN_ID)).thenReturn(plan(PLAN_ID, KR_ID));
        when(taskLinkRepository.selectByKrAndTask(KR_ID, TASK_ID)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(weekCard().setPlanId(PLAN_ID).setTaskId(TASK_ID)));

        assertEquals("打卡关联的任务未挂在该关键结果下，请重新选择", ex.getMessage());
    }

    @Test
    @DisplayName("任务挂在同 KR 的另一条计划下 → 拒绝（选的计划和任务对不上）")
    void rejectsTaskOfAnotherPlan() {
        when(planRepository.findById(PLAN_ID)).thenReturn(plan(PLAN_ID, KR_ID));
        when(taskLinkRepository.selectByKrAndTask(KR_ID, TASK_ID)).thenReturn(link(OTHER_PLAN_ID));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(weekCard().setPlanId(PLAN_ID).setTaskId(TASK_ID)));

        assertEquals("所选任务不属于该计划，请重新选择", ex.getMessage());
    }

    // ==================== 放行路径 ====================

    @Test
    @DisplayName("计划与任务都匹配 → 照常落库，planId/taskId 原样写入")
    void submitPersistsPlanAndTaskIds() {
        when(planRepository.findById(PLAN_ID)).thenReturn(plan(PLAN_ID, KR_ID));
        when(taskLinkRepository.selectByKrAndTask(KR_ID, TASK_ID)).thenReturn(link(PLAN_ID));
        stubActiveCycle();

        Long id = service.submit(weekCard().setPlanId(PLAN_ID).setTaskId(TASK_ID));

        assertEquals(99L, id);
        ArgumentCaptor<FeOkrCheckin> saved = ArgumentCaptor.forClass(FeOkrCheckin.class);
        verify(checkinRepository).insert(saved.capture());
        assertEquals(PLAN_ID, saved.getValue().getPlanId());
        assertEquals(TASK_ID, saved.getValue().getTaskId());
        // 归属关系由 KR 决定，不接受调用方传入
        assertEquals(CYCLE_ID, saved.getValue().getCycleId());
    }

    @Test
    @DisplayName("该 KR 还没有计划 → 不选计划也放行（存量打卡行为不变）")
    void legacyKrWithoutPlansStillWorks() {
        when(planRepository.countByKrId(KR_ID)).thenReturn(0);
        stubActiveCycle();

        service.submit(weekCard());

        verify(checkinRepository).insert(any());
        // 老入口根本不传这两个字段：既不能补默认值，也不该去查关联表
        verify(taskLinkRepository, never()).selectByKrAndTask(any(), any());
    }

    // ==================== 夹具 ====================

    /** 未选计划的周卡：校验顺序里最先被触发的一段 */
    private FeOkrCheckin weekCard() {
        return new FeOkrCheckin()
                .setKeyResultId(KR_ID)
                .setCycleWeek(5)
                .setCheckinDate(LocalDate.of(2026, 11, 10));
    }

    /** 里程碑型 KR：没有指标值，打卡不回写进度，放行路径因此只验归属 */
    private FeOkrKeyResult milestoneKr() {
        return new FeOkrKeyResult()
                .setId(KR_ID)
                .setObjectiveId(200L)
                .setCycleId(CYCLE_ID)
                .setTitle("营收翻番")
                .setOwnerId(OWNER_ID)
                .setMetricType("milestone")
                .setStatus("active")
                .setDelFlag("0");
    }

    private FeOkrPlan plan(Long id, Long krId) {
        return new FeOkrPlan().setId(id).setKrId(krId).setTitle("计划" + id).setDelFlag("0");
    }

    private FeOkrTaskLink link(Long planId) {
        FeOkrTaskLink l = new FeOkrTaskLink();
        l.setPlanId(planId);
        l.setKeyResultId(KR_ID);
        l.setTaskId(TASK_ID);
        l.setDelFlag("0");
        return l;
    }

    private void stubActiveCycle() {
        FeOkrCycle cycle = new FeOkrCycle()
                .setId(CYCLE_ID)
                .setCycleName("2026 Q4")
                .setStartDate(LocalDate.of(2026, 10, 1))
                .setEndDate(LocalDate.of(2026, 12, 31))
                .setWeekCount(13)
                .setStatus("active")
                .setDelFlag("0");
        when(cycleRepository.selectById(CYCLE_ID)).thenReturn(cycle);
    }
}
