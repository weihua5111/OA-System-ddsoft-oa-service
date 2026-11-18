package org.flowengine.hr.application.analysis.service;

import org.flowengine.hr.application.analysis.support.AnalysisScope;
import org.flowengine.hr.application.analysis.service.impl.DashboardServiceImpl;
import org.flowengine.hr.application.analysis.support.DashboardRules;
import org.flowengine.hr.application.analysis.vo.DashboardVo;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceDailyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrCertificateRepository;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrHeadcountRepository;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrReminderRepository;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B4-T1 DashboardService 编排钉死（dashboard.vue 口径）：
 * 成本卡/成本图 SALARY_VIEW 掩码（固定串与 null，量级不外泄）、deptManager 本部门子树
 * （activeCount/考勤/预警按子树归口）、预警现算+台账已处理按 id 合并（雪花 id 与
 * 确定性键不同域不命中——前端后台态同行为，见 b4-t1-report 疑虑节）。
 * 仓储 mock 不连真实库；AnalysisScope 真实实例+mock 门（子树口径 AnalysisScopeTest 钉死）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class DashboardServiceImplTest {

    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock private HrJobLevelRepository jobLevelRepository;
    @Mock private HrHeadcountRepository headcountRepository;
    @Mock private HrAttendanceDailyRepository attendanceDailyRepository;
    @Mock private HrPayrollRunRepository payrollRunRepository;
    @Mock private HrPayrollDetailRepository payrollDetailRepository;
    @Mock private HrPerfTaskRepository perfTaskRepository;
    @Mock private HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    @Mock private HrRecruitDemandRepository recruitDemandRepository;
    @Mock private HrJobPostingRepository jobPostingRepository;
    @Mock private HrInterviewRepository interviewRepository;
    @Mock private HrOfferRepository offerRepository;
    @Mock private HrOnboardingRepository onboardingRepository;
    @Mock private HrCandidateRepository candidateRepository;
    @Mock private HrContractRepository contractRepository;
    @Mock private HrCertificateRepository certificateRepository;
    @Mock private HrReminderRepository reminderRepository;
    @Mock private HrPermissionGate gate;

    private DashboardServiceImpl service() {
        return new DashboardServiceImpl(employeeProjectionRepository, jobLevelRepository, headcountRepository,
                attendanceDailyRepository, payrollRunRepository, payrollDetailRepository, perfTaskRepository,
                trainingEnrollmentRepository, recruitDemandRepository, jobPostingRepository, interviewRepository,
                offerRepository, onboardingRepository, candidateRepository, contractRepository,
                certificateRepository, reminderRepository, gate, new AnalysisScope(gate));
    }

    /** 全部实体仓储默认空表（summary 全量触达，LENIENT 避免分支未触达 stub 误报） */
    private void stubEmptyRepositories() {
        when(jobLevelRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(headcountRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(attendanceDailyRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(payrollRunRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(payrollDetailRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(perfTaskRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(trainingEnrollmentRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(recruitDemandRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(jobPostingRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(interviewRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(offerRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(onboardingRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(candidateRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(contractRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(certificateRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(reminderRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
        when(employeeProjectionRepository.selectDeptList(any(), any())).thenReturn(List.of());
        when(employeeProjectionRepository.selectEmployeePage(anyInt(), anyInt(), any(), any(), any()))
                .thenReturn(PageResult.empty(1, 2000));
    }

    private void stubEmployees(HrEmployeeView... employees) {
        List<HrEmployeeView> rows = List.of(employees);
        when(employeeProjectionRepository.selectEmployeePage(anyInt(), anyInt(), any(), any(), any()))
                .thenReturn(PageResult.of(rows, rows.size(), 1, 2000));
    }

    private static HrEmployeeView emp(long id, Long deptId, Long postId) {
        HrEmployeeView e = new HrEmployeeView();
        e.setUserId(id);
        e.setDeptId(deptId);
        e.setPostId(postId);
        e.setEmpStatus("regular");
        e.setEntryDate(LocalDate.parse("2020-01-01"));
        return e;
    }

    private static HrDeptView dept(long id, Long parentId) {
        HrDeptView d = new HrDeptView();
        d.setDeptId(id);
        d.setParentId(parentId);
        d.setDeptName("D" + id);
        return d;
    }

    private static DashboardVo.Card card(DashboardVo vo, String key) {
        return vo.getCards().stream().filter(c -> c.getKey().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void summary_无薪资码成本卡掩码星号成本图逐月null_其余卡正常() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(true);
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(false);
        stubEmptyRepositories();
        stubEmployees(emp(1, 10L, 20L));
        String month = YearMonth.now().toString();
        HrPayrollRun paid = new HrPayrollRun();
        paid.setId(1L);
        paid.setMonth(month);
        paid.setStatus("paid");
        when(payrollRunRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(paid), 1, 1, 2000));
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setRunId(1L);
        detail.setUserId(1L);
        detail.setNet(new BigDecimal("12345.67"));
        when(payrollDetailRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(detail), 1, 1, 2000));

        DashboardVo vo = service().summary();

        assertFalse(vo.isCanSalary());
        assertFalse(vo.isDeptScoped());
        assertEquals("****", card(vo, "laborCost").getText(), "成本卡固定串掩码（R49 量级不外泄）");
        assertNull(card(vo, "laborCost").getValue(), "掩码同步置 null 防出参泄露量级");
        assertEquals(6, vo.getCostTrend().size());
        assertTrue(vo.getCostTrend().stream().allMatch(c -> c.cost() == null), "成本图逐月 cost=null");
        assertEquals("1", card(vo, "headcount").getText());
        assertEquals(1, vo.getActiveCount());
        assertEquals(month, vo.getMonth());
        assertEquals(6, vo.getFlowTrend().size());
    }

    @Test
    void summary_有薪资码成本明文_聚合值对账() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(true);
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);
        stubEmptyRepositories();
        stubEmployees(emp(1, 10L, 20L));
        HrDeptView d = dept(10, 0L);
        when(employeeProjectionRepository.selectDeptList(any(), any())).thenReturn(List.of(d));
        HrHeadcount hc = new HrHeadcount();
        hc.setDeptId(10L);
        hc.setPostId(20L);
        hc.setYear(2026);
        hc.setCount(5);
        when(headcountRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(hc), 1, 1, 2000));
        HrAttendanceDaily late = new HrAttendanceDaily();
        late.setUserId(1L);
        late.setWorkDate(LocalDate.now());
        late.setStatus("late");
        when(attendanceDailyRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(late), 1, 1, 2000));
        String month = YearMonth.now().toString();
        HrPayrollRun paid = new HrPayrollRun();
        paid.setId(1L);
        paid.setMonth(month);
        paid.setStatus("paid");
        when(payrollRunRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(paid), 1, 1, 2000));
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setRunId(1L);
        detail.setUserId(1L);
        detail.setNet(new BigDecimal("12345.67"));
        when(payrollDetailRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(detail), 1, 1, 2000));
        String quarter = LocalDate.now().getYear() + "-Q" + ((LocalDate.now().getMonthValue() - 1) / 3 + 1);
        HrPerfTask task = new HrPerfTask();
        task.setUserId(1L);
        task.setPeriod(quarter);
        task.setGrade("A");
        when(perfTaskRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(task), 1, 1, 2000));
        HrTrainingEnrollment completed = new HrTrainingEnrollment();
        completed.setUserId(1L);
        completed.setStatus("completed");
        completed.setCredits(new BigDecimal("3"));
        when(trainingEnrollmentRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(completed), 1, 1, 2000));
        HrContract expiring = new HrContract();
        expiring.setId(5L);
        expiring.setUserId(1L);
        expiring.setContractStatus("active");
        expiring.setEndDate(LocalDate.now().plusDays(10));
        when(contractRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(expiring), 1, 1, 2000));

        DashboardVo vo = service().summary();

        assertTrue(vo.isCanSalary());
        assertEquals("12345.67", card(vo, "laborCost").getText(), "有码成本明文");
        assertEquals(0, new BigDecimal("12345.67").compareTo(vo.getCostTrend().get(5).cost()));
        assertEquals(0, new BigDecimal("20").compareTo(vo.getUtilization().rate()), "1/5×100");
        assertEquals(0, new BigDecimal("100").compareTo(vo.getAnomalyRate()), "1 异常/1 应出勤");
        assertEquals(0, new BigDecimal("100").compareTo(vo.getTraining().rate()));
        assertEquals(0, new BigDecimal("3").compareTo(vo.getTraining().avgCredits()));
        assertEquals(List.of(new DashboardRules.GradeCount("A", 1)), vo.getPerfDist());
        assertEquals(1, vo.getAlertCount(), "合同 10 天后到期在 30 天窗口内");
        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getTurnover().rate()), "无离职 rate=0 非 null（分母 1）");
        assertEquals(quarter, vo.getPerfPeriod());
    }

    @Test
    void summary_deptManager子树归口_activeCount考勤预警排除外部门() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(false);
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);
        when(gate.currentUserId()).thenReturn(1L);
        stubEmptyRepositories();
        stubEmployees(emp(1, 10L, 20L), emp(2, 11L, 20L), emp(3, 99L, 20L));
        when(employeeProjectionRepository.selectDeptList(any(), any()))
                .thenReturn(List.of(dept(10, 0L), dept(11, 10L), dept(99, 0L)));
        HrAttendanceDaily inScope = new HrAttendanceDaily();
        inScope.setUserId(2L);
        inScope.setWorkDate(LocalDate.now());
        inScope.setStatus("late");
        HrAttendanceDaily outScope = new HrAttendanceDaily();
        outScope.setUserId(3L);
        outScope.setWorkDate(LocalDate.now());
        outScope.setStatus("absent");
        when(attendanceDailyRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(inScope, outScope), 2, 1, 2000));
        HrContract outContract = new HrContract();
        outContract.setId(9L);
        outContract.setUserId(3L);
        outContract.setContractStatus("active");
        outContract.setEndDate(LocalDate.now().plusDays(5));
        when(contractRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(outContract), 1, 1, 2000));

        DashboardVo vo = service().summary();

        assertTrue(vo.isDeptScoped());
        assertEquals(10L, vo.getManagerDeptId());
        assertEquals(2, vo.getActiveCount(), "子树含孙部门员工，外部门排除");
        assertEquals(0, new BigDecimal("100").compareTo(vo.getAnomalyRate()), "外部门旷工不入分子分母");
        assertEquals(0, vo.getAlertCount(), "外部门合同预警不入计数");
        assertEquals(2, vo.getStructure().byDept().stream().mapToInt(DashboardRules.NameCount::count).sum());
    }

    @Test
    void summary_预警台账雪花id与现算确定性键不命中_前端后台态同行为() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(true);
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);
        stubEmptyRepositories();
        stubEmployees(emp(1, 10L, 20L));
        HrContract expiring = new HrContract();
        expiring.setId(5L);
        expiring.setUserId(1L);
        expiring.setContractStatus("active");
        expiring.setEndDate(LocalDate.now().plusDays(10));
        when(contractRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(expiring), 1, 1, 2000));
        HrReminder handled = new HrReminder();
        handled.setId(5L);
        handled.setHandled(true);
        when(reminderRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(handled), 1, 1, 2000));

        DashboardVo vo = service().summary();

        assertEquals(1, vo.getAlertCount(),
                "台账主键 '5' 与现算键 'contract-5' 不同域不命中（前端后台态 hdb.reminders 同行为，报告疑虑节）");
    }

    @Test
    void summary_空库全量聚合空态不塌陷_零分母null() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(true);
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);
        stubEmptyRepositories();

        DashboardVo vo = service().summary();

        assertEquals(0, vo.getActiveCount());
        assertNull(card(vo, "turnover").getValue(), "零分母 null 透传");
        assertEquals("—", card(vo, "turnover").getText());
        assertNull(vo.getAnomalyRate());
        assertNull(vo.getUtilization().rate());
        assertNull(vo.getTraining().rate());
        assertTrue(vo.getPerfDist().isEmpty());
        assertEquals(6, vo.getCostTrend().size(), "月轴不丢月");
        assertEquals(5, vo.getFunnel().size(), "漏斗五阶段恒输出");
        assertEquals(0, vo.getAlertCount());
    }
}
