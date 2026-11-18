package org.flowengine.hr.application.analysis.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.analysis.support.AnalysisScope;
import org.flowengine.hr.application.analysis.service.impl.ReportServiceImpl;
import org.flowengine.hr.application.analysis.vo.ReportExportVo;
import org.flowengine.hr.application.analysis.vo.ReportVo;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B4-T1 ReportService 编排钉死（report.vue 口径）：
 * key 白名单/月份校验、月轴缺省与失效回最新月、导出勾选列投影、薪资掩码预览导出同源、
 * 导出留痕只落类型/月份/行数（薪资金额明文不入台账）、空数据/零勾选列零导出零留痕。
 * 仓储 mock 不连真实库（tdd-standard）；AnalysisScope 用真实实例+mock 门（子树口径
 * 已在 AnalysisScopeTest 钉死，此处验证服务接线）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class ReportServiceImplTest {

    /** JsonUtils 静态初始化需 ObjectMapper Bean（transfer 快照解析路径，B0-T7 先例） */
    @BeforeAll
    static void initJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock private HrJobLevelRepository jobLevelRepository;
    @Mock private HrTransferRepository transferRepository;
    @Mock private HrAttendanceMonthlyRepository attendanceMonthlyRepository;
    @Mock private HrPayrollRunRepository payrollRunRepository;
    @Mock private HrPayrollDetailRepository payrollDetailRepository;
    @Mock private HrRecruitDemandRepository recruitDemandRepository;
    @Mock private HrJobPostingRepository jobPostingRepository;
    @Mock private HrInterviewRepository interviewRepository;
    @Mock private HrOfferRepository offerRepository;
    @Mock private HrCandidateRepository candidateRepository;
    @Mock private HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    @Mock private HrCourseRepository courseRepository;
    @Mock private HrPermissionGate gate;
    @Mock private HrChangeLogService changeLogService;

    private ReportServiceImpl service() {
        return new ReportServiceImpl(employeeProjectionRepository, jobLevelRepository, transferRepository,
                attendanceMonthlyRepository, payrollRunRepository, payrollDetailRepository,
                recruitDemandRepository, jobPostingRepository, interviewRepository, offerRepository,
                candidateRepository, trainingEnrollmentRepository, courseRepository, gate,
                new AnalysisScope(gate), changeLogService);
    }

    private void stubManageAll() {
        when(gate.has(AnalysisScope.PERF_CALIBRATE)).thenReturn(true);
    }

    private void stubEmployees(HrEmployeeView... employees) {
        List<HrEmployeeView> rows = List.of(employees);
        when(employeeProjectionRepository.selectEmployeePage(anyInt(), anyInt(), any(), any(), any()))
                .thenReturn(PageResult.of(rows, rows.size(), 1, 2000));
        when(employeeProjectionRepository.selectDeptList(any(), any())).thenReturn(List.of());
        when(employeeProjectionRepository.selectPostList(any(), any())).thenReturn(List.of());
        when(jobLevelRepository.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.empty(1, 2000));
    }

    private static HrEmployeeView emp(long id, String no, String name) {
        HrEmployeeView e = new HrEmployeeView();
        e.setUserId(id);
        e.setEmployeeNo(no);
        e.setNickName(name);
        e.setEmpStatus("regular");
        e.setPhonenumber("13812345678");
        return e;
    }

    @Test
    void report_未知key拒绝_零取数零留痕() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service().report("bogus", null));
        assertTrue(ex.getMessage().contains("未知报表类型"));
        verifyNoInteractions(changeLogService);
        verifyNoInteractions(employeeProjectionRepository);
    }

    @Test
    void report_非法月份拒绝() {
        stubManageAll();
        stubEmployees();
        ServiceException ex = assertThrows(ServiceException.class, () -> service().report("attendance", "2026-13"));
        assertTrue(ex.getMessage().contains("月份格式非法"));
    }

    @Test
    void report_月轴缺省与失效回最新月() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "张三"));
        HrAttendanceMonthly old = new HrAttendanceMonthly();
        old.setId(1L);
        old.setUserId(1L);
        old.setMonth("2026-10");
        HrAttendanceMonthly latest = new HrAttendanceMonthly();
        latest.setId(2L);
        latest.setUserId(1L);
        latest.setMonth("2026-11");
        when(attendanceMonthlyRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(old, latest), 2, 1, 2000));
        ReportVo defaulted = service().report("attendance", null);
        assertEquals("2026-11", defaulted.getMonth(), "缺省月落最新可选月");
        assertEquals(List.of("2026-11", "2026-10"), defaulted.getMonths(), "倒序最新在前");
        assertEquals(1, defaulted.getRows().size());
        ReportVo reset = service().report("attendance", "2026-01");
        assertEquals("2026-11", reset.getMonth(), "失效旧月回最新月（watch 口径）");
        assertFalse(defaulted.isDeptScoped(), "持校准码全量口径");
    }

    @Test
    void export_roster留痕只落类型月份行数_手机掩码入文件() {
        stubManageAll();
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);
        stubEmployees(emp(1, "20260001", "张三"));
        ReportExportVo vo = service().export("roster", null, null);
        assertEquals(1, vo.getCount());
        assertEquals("员工花名册.csv", vo.getFileName());
        assertTrue(vo.getContent().startsWith("\uFEFF工号,姓名"), "BOM+列标题首行");
        assertTrue(vo.getContent().contains("138****5678"), "手机恒掩码入文件");
        assertFalse(vo.getContent().contains("13812345678"), "明文手机号不得落文件");
        ArgumentCaptor<HrChangeLogCmd> captor = ArgumentCaptor.forClass(HrChangeLogCmd.class);
        verify(changeLogService).append(captor.capture());
        HrChangeLogCmd cmd = captor.getValue();
        assertEquals("hrReport", cmd.getEntity());
        assertEquals("员工花名册", cmd.getEntityName());
        assertEquals("报表导出", cmd.getField());
        assertEquals("导出 1 行", cmd.getAfter(), "全量台账无月份前缀");
        assertEquals("roster", cmd.getSourceDoc(), "报表 key 落 sourceDoc 追溯");
        assertEquals("", cmd.getBefore());
    }

    @Test
    void export_薪资列掩码与预览同源_明文不入文件不入留痕() {
        stubManageAll();
        when(gate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(false);
        stubEmployees(emp(1, "20260001", "张三"));
        HrTransfer t = new HrTransfer();
        t.setId(5L);
        t.setUserId(1L);
        t.setTypes("[\"salary\"]");
        t.setBeforeData("{\"deptId\":\"\",\"postId\":\"\",\"salary\":8000}");
        t.setAfterData("{\"deptId\":\"\",\"postId\":\"\",\"salary\":9500}");
        t.setEffectDate(LocalDate.parse("2026-11-10"));
        t.setApprovalStatus("effected");
        when(transferRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(t), 1, 1, 2000));
        ReportVo preview = service().report("transfer", null);
        assertEquals("****", preview.getRows().get(0).get("salaryBefore"), "预览掩码");
        ReportExportVo vo = service().export("transfer", null, "employeeNo,salaryBefore,salaryAfter");
        assertEquals("异动月报-2026-11.csv", vo.getFileName());
        assertTrue(vo.getContent().contains("20260001,****,****"), "导出与预览同一掩码投影");
        assertFalse(vo.getContent().contains("8000"), "薪资明文不得落文件");
        assertFalse(vo.getContent().contains("9500"));
        assertFalse(vo.getContent().contains("姓名"), "未勾选列不投影");
        ArgumentCaptor<HrChangeLogCmd> captor = ArgumentCaptor.forClass(HrChangeLogCmd.class);
        verify(changeLogService).append(captor.capture());
        assertEquals("2026-11 导出 1 行", captor.getValue().getAfter(), "留痕只落月份+行数");
        assertFalse(captor.getValue().getAfter().contains("8000"), "薪资金额明文不入台账");
    }

    @Test
    void export_空数据零导出零留痕() {
        stubManageAll();
        stubEmployees();
        ServiceException ex = assertThrows(ServiceException.class, () -> service().export("roster", null, null));
        assertTrue(ex.getMessage().contains("无可导出记录"));
        verifyNoInteractions(changeLogService);
    }

    @Test
    void export_未知勾选列拒绝_零留痕() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "张三"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service().export("roster", null, "employeeNo,bogus"));
        assertTrue(ex.getMessage().contains("导出列不存在"));
        verifyNoInteractions(changeLogService);
    }

    @Test
    void export_勾选列按列定义序投影() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "张三"));
        ReportExportVo vo = service().export("roster", null, "name,employeeNo");
        assertTrue(vo.getContent().startsWith("\uFEFF工号,姓名\r\n"), "按列定义序而非入参序");
        assertTrue(vo.getContent().contains("20260001,张三"));
    }

    @Test
    void report_全量台账报表month恒空串() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "张三"));
        ReportVo vo = service().report("roster", "2026-11");
        assertEquals("", vo.getMonth(), "花名册无月轴，入参月忽略");
        assertTrue(vo.getMonths().isEmpty());
    }

    @Test
    void export_CSV公式注入_等号加号at减号表达式前置单引号() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "=1+1"), emp(2, "20260002", "+CMD('calc')"),
                emp(3, "20260003", "@SUM(A1:A2)"), emp(4, "20260004", "-1+1"));
        ReportExportVo vo = service().export("roster", null, "name");
        String csv = vo.getContent();
        assertTrue(csv.contains("\r\n'=1+1\r\n"), "= 开头前置 ' 中和（CWE-1236）");
        assertTrue(csv.contains("\r\n'+CMD('calc')\r\n"), "+ 开头前置 '");
        assertTrue(csv.contains("\r\n'@SUM(A1:A2)\r\n"), "@ 开头前置 '");
        assertTrue(csv.contains("\r\n'-1+1\r\n"), "- 开头非纯负数（-1+1 仍是公式）前置 '");
        assertFalse(csv.contains("\r\n=1+1"), "裸 = 单元格不得落文件");
        assertFalse(csv.contains("\r\n+CMD"), "裸 + 单元格不得落文件");
        assertFalse(csv.contains("\r\n@SUM"), "裸 @ 单元格不得落文件");
        assertFalse(csv.contains("\r\n-1+1"), "裸 - 表达式单元格不得落文件");
    }

    @Test
    void export_CSV公式注入_制表符回车前缀防护() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "\tTAB"), emp(2, "20260002", "\rCR"));
        String csv = service().export("roster", null, "name").getContent();
        assertTrue(csv.contains("\r\n'\tTAB\r\n"), "\\t 开头前置 '");
        assertTrue(csv.contains("\r\n\"'\rCR\"\r\n"), "\\r 开头前置 ' 后再 RFC 4180 引号包裹");
    }

    @Test
    void export_CSV纯数字负数不防护正常落() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "-123"), emp(2, "20260002", "-1.5"));
        String csv = service().export("roster", null, "name").getContent();
        assertTrue(csv.contains("\r\n-123\r\n"), "纯数字负数原样落文件");
        assertTrue(csv.contains("\r\n-1.5\r\n"), "负小数原样落文件");
        assertFalse(csv.contains("'-123"), "负数不得误加 ' 前缀");
        assertFalse(csv.contains("'-1.5"));
    }

    @Test
    void export_CSV公式含逗号_先防护再RFC4180转义() {
        stubManageAll();
        stubEmployees(emp(1, "20260001", "=1+1,2"));
        String csv = service().export("roster", null, "name").getContent();
        assertTrue(csv.contains("\r\n\"'=1+1,2\"\r\n"), "先前缀中和再引号包裹转义，两层不互斥");
    }
}
