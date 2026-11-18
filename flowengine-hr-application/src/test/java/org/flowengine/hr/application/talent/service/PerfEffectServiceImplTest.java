package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.cmd.HrPerfCalibrateCmd;
import org.flowengine.hr.application.talent.service.impl.PerfEffectServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrRewardPunishmentRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T5 PerfEffectService 联动钉死（前端 talent-effects.ts confirmPerf/
 * perfCoefficientOf + calibration.vue 同语义）：confirmed 幂等短路、calibrated 门、等级限方案集、
 * 系数表、连续优秀调薪建议（定薪真源基数排除绩效建议/幂等键/无基数不臆造/掩码）、处分提示、
 * 校准批量落位 + 分布对照警示不阻断 + 终态冻结 + 同等级幂等跳过。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class PerfEffectServiceImplTest {

    private static final Long PLAN = 1L;
    private static final Long TASK = 500L;
    private static final Long PREV = 499L;
    private static final Long USER = 1001L;
    private static final String RATIOS =
            "[{\"grade\":\"S\",\"ratio\":10},{\"grade\":\"A\",\"ratio\":20},{\"grade\":\"B\",\"ratio\":40},"
                    + "{\"grade\":\"C\",\"ratio\":20},{\"grade\":\"D\",\"ratio\":10}]";

    @Mock private HrPerfTaskRepository perfTaskRepository;
    @Mock private HrPerfPlanRepository perfPlanRepository;
    @Mock private HrSalaryHistoryRepository salaryHistoryRepository;
    @Mock private HrRewardPunishmentRepository rewardPunishmentRepository;
    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock private HrChangeLogService changeLogService;
    @Mock private HrPermissionGate permissionGate;

    @InjectMocks private PerfEffectServiceImpl service;

    @BeforeEach
    void defaults() {
        when(rewardPunishmentRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(), 0, 1, 500));
        when(changeLogService.page(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.<HrChangeLog>of(), 0, 1, 1));
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setNickName("李四");
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp);
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::getNickName).thenReturn("人事专员");
        return login;
    }

    private HrPerfPlan plan() {
        HrPerfPlan p = new HrPerfPlan();
        p.setId(PLAN);
        p.setGradeRatios(RATIOS);
        p.setStatus("active");
        return p;
    }

    private HrPerfTask task(Long id, String status, String grade, String period) {
        HrPerfTask t = new HrPerfTask();
        t.setId(id);
        t.setPlanId(PLAN);
        t.setUserId(USER);
        t.setPeriod(period);
        t.setGrade(grade);
        t.setStatus(status);
        t.setRevision(3);
        return t;
    }

    private HrSalaryHistory salary(long amount, String sourceDoc) {
        HrSalaryHistory h = new HrSalaryHistory();
        h.setUserId(USER);
        h.setSalary(BigDecimal.valueOf(amount));
        h.setSourceDoc(sourceDoc);
        h.setEffectDate(LocalDate.of(2026, 1, 1));
        return h;
    }

    @Test
    void confirm_calibrated_S级_系数12_连续优秀生成建议() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            // 当前周期 S + 上一周期 A 均 confirmed → 连续优秀 ≥2
            when(perfTaskRepository.selectByUserId(USER)).thenReturn(new ArrayList<>(List.of(
                    t, task(PREV, "confirmed", "A", "2026-Q3"))));
            when(salaryHistoryRepository.selectByUserId(USER))
                    .thenReturn(List.of(salary(11000, "入职定薪")));
            when(salaryHistoryRepository.append(any())).thenReturn(800L);
            when(permissionGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            assertEquals("confirmed", t.getStatus());
            assertEquals(new BigDecimal("1.2"), r.coefficient());
            assertNull(r.punishmentTip());
            assertEquals("800", r.suggestion().historyId());
            assertEquals("11000", r.suggestion().before());
            assertEquals("12100", r.suggestion().after(), "11000×1.1 四舍五入到元");
            ArgumentCaptor<HrSalaryHistory> cap = ArgumentCaptor.forClass(HrSalaryHistory.class);
            verify(salaryHistoryRepository).append(cap.capture());
            assertEquals("绩效建议", cap.getValue().getSourceDoc());
            assertEquals(new BigDecimal("12100"), cap.getValue().getSalary());
        }
    }

    @Test
    void confirm_confirmed_幂等短路零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfTaskRepository.selectById(TASK)).thenReturn(task(TASK, "confirmed", "S", "2026-Q4"));
            PerfEffectService.ConfirmResult r = service.confirm(TASK);
            assertEquals(new BigDecimal("1.2"), r.coefficient());
            assertNull(r.suggestion());
            verify(perfTaskRepository, never()).updateById(any());
            verify(salaryHistoryRepository, never()).append(any());
        }
    }

    @Test
    void confirm_非calibrated_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfTaskRepository.selectById(TASK)).thenReturn(task(TASK, "managerDone", "S", "2026-Q4"));
            assertEquals("仅待确认任务可确认",
                    assertThrows(ServiceException.class, () -> service.confirm(TASK)).getMessage());
            verify(perfTaskRepository, never()).updateById(any());
        }
    }

    @Test
    void confirm_等级不在方案集_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfTaskRepository.selectById(TASK)).thenReturn(task(TASK, "calibrated", "X", "2026-Q4"));
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            assertEquals("绩效等级无效，不可确认",
                    assertThrows(ServiceException.class, () -> service.confirm(TASK)).getMessage());
            verify(perfTaskRepository, never()).updateById(any());
        }
    }

    @Test
    void confirm_无定薪沿革_不臆造基数无建议() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            when(perfTaskRepository.selectByUserId(USER)).thenReturn(new ArrayList<>(List.of(
                    t, task(PREV, "confirmed", "A", "2026-Q3"))));
            when(salaryHistoryRepository.selectByUserId(USER)).thenReturn(List.of());

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            assertEquals("confirmed", t.getStatus());
            assertNull(r.suggestion(), "无定薪沿革不生成建议");
            verify(salaryHistoryRepository, never()).append(any());
        }
    }

    @Test
    void confirm_建议幂等键命中_不重复生成() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            when(perfTaskRepository.selectByUserId(USER)).thenReturn(new ArrayList<>(List.of(
                    t, task(PREV, "confirmed", "A", "2026-Q3"))));
            // 已有调薪建议留痕（sourceDoc=任务 id）→ 幂等跳过
            when(changeLogService.page(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(new HrChangeLog()), 1, 1, 1));

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            assertNull(r.suggestion());
            verify(salaryHistoryRepository, never()).append(any());
        }
    }

    @Test
    void confirm_无SALARY_VIEW_建议金额掩码出参() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            when(perfTaskRepository.selectByUserId(USER)).thenReturn(new ArrayList<>(List.of(
                    t, task(PREV, "confirmed", "A", "2026-Q3"))));
            when(salaryHistoryRepository.selectByUserId(USER)).thenReturn(List.of(salary(11000, "入职定薪")));
            when(salaryHistoryRepository.append(any())).thenReturn(800L);
            when(permissionGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(false);

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            assertEquals("****", r.suggestion().before());
            assertEquals("****", r.suggestion().after());
        }
    }

    @Test
    void confirm_单期优秀_不足连续两期无建议() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            // 仅当前一期 confirmed，上一期未确认（不作断档但也不足两期）
            when(perfTaskRepository.selectByUserId(USER)).thenReturn(new ArrayList<>(List.of(t)));

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            assertNull(r.suggestion());
            verify(salaryHistoryRepository, never()).append(any());
        }
    }

    @Test
    void confirm_生效处分_提示计数取total_条件钉死punishment加effected() {
        // R1 Minor-4：rows.size() 封顶 500 计数失真——取 getTotal()；条件仅计生效处分（奖励/未生效不入口径）
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "B", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            HrRewardPunishment p1 = new HrRewardPunishment();
            p1.setCategory("警告");
            HrRewardPunishment p2 = new HrRewardPunishment();
            p2.setCategory("记过");
            when(rewardPunishmentRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(p1, p2), 501, 1, 500));

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            assertTrue(r.punishmentTip().contains("501 条"),
                    "计数取 getTotal() 而非 rows.size()（首页样本 2 行不得报 2 条）：" + r.punishmentTip());
            assertTrue(r.punishmentTip().contains("警告、记过"));
            ArgumentCaptor<HrRewardPunishment> condCap = ArgumentCaptor.forClass(HrRewardPunishment.class);
            verify(rewardPunishmentRepository).selectPage(anyInt(), anyInt(), condCap.capture());
            assertEquals(USER, condCap.getValue().getUserId());
            assertEquals("punishment", condCap.getValue().getKind(), "奖励不入提示口径");
            assertEquals("effected", condCap.getValue().getApprovalStatus(), "仅计生效处分");
        }
    }

    @Test
    void calibrate_批量落位_分布对照() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            HrPerfTask t1 = task(TASK, "managerDone", "B", "2026-Q4");
            HrPerfTask t2 = task(PREV, "managerDone", "B", "2026-Q4");
            when(perfTaskRepository.selectByPlanId(PLAN)).thenReturn(new ArrayList<>(List.of(t1, t2)));
            when(perfTaskRepository.updateById(any())).thenReturn(1);

            HrPerfCalibrateCmd cmd = new HrPerfCalibrateCmd();
            cmd.setPeriod("2026-Q4");
            HrPerfCalibrateCmd.Adjustment adj = new HrPerfCalibrateCmd.Adjustment();
            adj.setTaskId(TASK);
            adj.setGrade("S");
            cmd.setAdjustments(List.of(adj));

            PerfEffectService.CalibrateResult r = service.calibrate(PLAN, cmd);

            assertEquals(1, r.adjusted());
            assertEquals("S", t1.getGrade());
            assertEquals("calibrated", t1.getStatus());
            assertEquals("B", t2.getGrade(), "未调整任务不动");
            assertFalse(r.distribution().isEmpty());
            // S 实际 1 / 上限 0.2（2×10%）→ 超限警示但不阻断
            assertTrue(r.over());
        }
    }

    @Test
    void calibrate_同等级已校准_幂等跳过零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            HrPerfTask t1 = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectByPlanId(PLAN)).thenReturn(new ArrayList<>(List.of(t1)));

            HrPerfCalibrateCmd cmd = new HrPerfCalibrateCmd();
            cmd.setPeriod("2026-Q4");
            HrPerfCalibrateCmd.Adjustment adj = new HrPerfCalibrateCmd.Adjustment();
            adj.setTaskId(TASK);
            adj.setGrade("S");
            cmd.setAdjustments(List.of(adj));

            PerfEffectService.CalibrateResult r = service.calibrate(PLAN, cmd);

            assertEquals(0, r.adjusted());
            verify(perfTaskRepository, never()).updateById(any());
        }
    }

    @Test
    void calibrate_已校准异等级_终态冻结拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            HrPerfTask t1 = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectByPlanId(PLAN)).thenReturn(new ArrayList<>(List.of(t1)));

            HrPerfCalibrateCmd cmd = new HrPerfCalibrateCmd();
            cmd.setPeriod("2026-Q4");
            HrPerfCalibrateCmd.Adjustment adj = new HrPerfCalibrateCmd.Adjustment();
            adj.setTaskId(TASK);
            adj.setGrade("A");
            cmd.setAdjustments(List.of(adj));

            assertEquals("绩效任务已校准/确认，不可编辑",
                    assertThrows(ServiceException.class, () -> service.calibrate(PLAN, cmd)).getMessage());
            verify(perfTaskRepository, never()).updateById(any());
        }
    }

    @Test
    void calibrate_非法等级_整批拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            HrPerfTask t1 = task(TASK, "managerDone", "B", "2026-Q4");
            when(perfTaskRepository.selectByPlanId(PLAN)).thenReturn(new ArrayList<>(List.of(t1)));

            HrPerfCalibrateCmd cmd = new HrPerfCalibrateCmd();
            cmd.setPeriod("2026-Q4");
            HrPerfCalibrateCmd.Adjustment adj = new HrPerfCalibrateCmd.Adjustment();
            adj.setTaskId(TASK);
            adj.setGrade("X");
            cmd.setAdjustments(List.of(adj));

            assertEquals("校准等级无效",
                    assertThrows(ServiceException.class, () -> service.calibrate(PLAN, cmd)).getMessage());
            verify(perfTaskRepository, never()).updateById(any());
        }
    }

    @Test
    void calibrate_空调整_只读分布预检零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            when(perfTaskRepository.selectByPlanId(PLAN))
                    .thenReturn(new ArrayList<>(List.of(task(TASK, "managerDone", "B", "2026-Q4"))));

            HrPerfCalibrateCmd cmd = new HrPerfCalibrateCmd();
            cmd.setPeriod("2026-Q4");

            PerfEffectService.CalibrateResult r = service.calibrate(PLAN, cmd);

            assertEquals(0, r.adjusted());
            assertFalse(r.distribution().isEmpty());
            verify(perfTaskRepository, never()).updateById(any());
        }
    }

    @Test
    void calibrate_周期必填() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan());
            HrPerfCalibrateCmd cmd = new HrPerfCalibrateCmd();
            assertEquals("考核周期必填",
                    assertThrows(ServiceException.class, () -> service.calibrate(PLAN, cmd)).getMessage());
        }
    }
}