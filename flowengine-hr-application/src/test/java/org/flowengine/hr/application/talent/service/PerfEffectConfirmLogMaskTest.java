package org.flowengine.hr.application.talent.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.service.impl.PerfEffectServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T6 confirmPerf 调薪建议留痕写入侧掩码钉死（R49，补 T5 缺口）。
 * 既有 PerfEffectServiceImplTest 覆盖了出参建议金额按 SALARY_VIEW 掩码，但未钉死 changeLog
 * 写入侧掩码——台账对 CHANGELOG_VIEW 可见而 SALARY_VIEW 未必持有，建议薪资金段必须在写入侧即掩码。
 * 本类持 SALARY_VIEW（出参明文）仍断言留痕 before/after 恒「****」不含明文，且 DB 建议行薪资为明文真源
 * （掩码只作用于留痕/出参，不污染 salaryHistory 定薪建议投影）。删掉 suggestRaise 留痕掩码本用例必红。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class PerfEffectConfirmLogMaskTest {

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

    @Test
    void confirm_连续优秀建议_留痕薪资金段写入侧掩码_DB建议行明文真源() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPerfTask t = task(TASK, "calibrated", "S", "2026-Q4");
            when(perfTaskRepository.selectById(TASK)).thenReturn(t);
            HrPerfPlan plan = new HrPerfPlan();
            plan.setId(PLAN);
            plan.setGradeRatios(RATIOS);
            plan.setStatus("active");
            when(perfPlanRepository.selectById(PLAN)).thenReturn(plan);
            when(perfTaskRepository.updateById(any())).thenReturn(1);
            when(perfTaskRepository.selectByUserId(USER)).thenReturn(new ArrayList<>(List.of(
                    t, task(PREV, "confirmed", "A", "2026-Q3"))));
            HrSalaryHistory base = new HrSalaryHistory();
            base.setUserId(USER);
            base.setSalary(new BigDecimal("11000"));
            base.setSourceDoc("入职定薪");
            base.setEffectDate(LocalDate.of(2026, 1, 1));
            when(salaryHistoryRepository.selectByUserId(USER)).thenReturn(List.of(base));
            when(salaryHistoryRepository.append(any())).thenReturn(800L);
            // 持 SALARY_VIEW：出参明文，但留痕写入侧仍须掩码（掩码与查看权解耦）
            when(permissionGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);

            PerfEffectService.ConfirmResult r = service.confirm(TASK);

            // 出参明文（持码）
            assertEquals("11000", r.suggestion().before());
            assertEquals("12100", r.suggestion().after());
            // DB 建议行：明文真源 + sourceDoc=绩效建议（掩码不污染定薪建议投影）
            ArgumentCaptor<HrSalaryHistory> shCap = ArgumentCaptor.forClass(HrSalaryHistory.class);
            verify(salaryHistoryRepository).append(shCap.capture());
            assertEquals(new BigDecimal("12100"), shCap.getValue().getSalary(), "DB 建议行薪资明文真源");
            assertEquals("绩效建议", shCap.getValue().getSourceDoc());
            // 留痕写入侧掩码：调薪建议 before/after 恒 **** 不含明文 11000/12100
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, atLeastOnce()).append(logCap.capture());
            List<HrChangeLogCmd> suggestionLogs = logCap.getAllValues().stream()
                    .filter(l -> "调薪建议".equals(l.getField())).toList();
            assertFalse(suggestionLogs.isEmpty(), "连续优秀须写调薪建议留痕");
            for (HrChangeLogCmd log : suggestionLogs) {
                assertEquals("****", log.getBefore(), "留痕前值写入侧掩码");
                assertTrue(log.getAfter().startsWith("****→****"), "留痕后值薪资金段掩码：" + log.getAfter());
                assertFalse(log.getAfter().contains("11000"), "留痕不得入明文基数");
                assertFalse(log.getAfter().contains("12100"), "留痕不得入明文建议额");
                assertEquals(String.valueOf(TASK), log.getSourceDoc(), "幂等键 sourceDoc=任务 id");
            }
        }
    }
}