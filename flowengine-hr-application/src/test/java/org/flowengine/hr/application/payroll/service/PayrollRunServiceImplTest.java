package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.application.payroll.cmd.HrPayrollPayCmd;
import org.flowengine.hr.application.payroll.cmd.HrPayrollRunCreateCmd;
import org.flowengine.hr.application.payroll.service.impl.PayrollRunServiceImpl;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.application.payroll.vo.PayrollBankExportVo;
import org.flowengine.hr.application.payroll.vo.PayrollRunResultVo;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrRewardPunishmentRepository;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.flowengine.hr.domain.payroll.repository.HrTaxDeductionRepository;
import org.junit.jupiter.api.BeforeAll;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua B2-T5：薪酬核算联动单测。对拍真源 payroll-effects.ts
 * createRun L266 / runPayroll L311 / advance L418 / payRun L457 + payslip.vue signReceipt +
 * bank-export.vue onExport。钉住：同月同 scope 集合等价幂等门（TC-PAY-09）、draftId 重试幂等、
 * 锁定门整批阻断（TC-ATT-10）、异常分级（TC-PAY-08）、加班费不重复乘倍率（T2）、
 * 累计预扣 prepaid 取 paid/archived 明细 cumulativeTax 非 Σtax（P2-R4/C1）、钳 0 不退税（TC-PAY-05）、
 * 中途入职任职月数（TC-PAY-06）、无 run 月份定薪投影、重算原位替换、状态机门+幂等短路、
 * 签收本人强制（TC-SEC-01）、银行导出整批合计断言（TC-PAY-11）、留痕薪资金段掩码（T5 C1）。
 * R1（20261117-chenweihua）补钉：同月交叉 scope 交集拒/不相交放行/草稿交叉不拦、
 * 草稿工资条签收拒、mine 排除 draft run 明细与孤儿明细。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class PayrollRunServiceImplTest {

    private static final Long RUN = 900L;
    private static final Long USER = 777L;
    private static final Long DEPT = 10L;
    private static final Long STRUCTURE = 20L;
    private static final Long PROFILE = 30L;
    private static final Long VERSION = 40L;
    private static final Long SCHEME = 55L;
    private static final Long ENROLLMENT = 60L;
    private static final String OPERATOR = "9001";
    private static final String MONTH = "2026-01";

    @Mock private HrPayrollRunRepository payrollRunRepository;
    @Mock private HrPayrollDetailRepository payrollDetailRepository;
    @Mock private HrSalaryProfileRepository salaryProfileRepository;
    @Mock private HrSalaryProfileVersionRepository salaryProfileVersionRepository;
    @Mock private HrSalaryStructureRepository salaryStructureRepository;
    @Mock private HrSalaryItemRepository salaryItemRepository;
    @Mock private HrSocialEnrollmentRepository socialEnrollmentRepository;
    @Mock private HrSocialSchemeRepository socialSchemeRepository;
    @Mock private HrTaxDeductionRepository taxDeductionRepository;
    @Mock private HrRewardPunishmentRepository rewardPunishmentRepository;
    @Mock private HrAttendanceMonthlyRepository attendanceMonthlyRepository;
    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock private HrChangeLogService changeLogService;
    @Mock private org.flowengine.hr.application.core.support.HrPermissionGate permissionGate;

    @InjectMocks
    private PayrollRunServiceImpl service;

    @BeforeAll
    static void initJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    @BeforeEach
    void defaults() {
        when(employeeProjectionRepository.selectDeptList(null, null))
                .thenReturn(List.of(new HrDeptView().setDeptId(DEPT).setDeptName("研发部")));
        when(rewardPunishmentRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(), 0, 1, 500));
        when(payrollRunRepository.selectByMonth(anyString())).thenReturn(List.of());
        when(payrollDetailRepository.selectByRunId(anyLong())).thenReturn(List.of());
        when(payrollRunRepository.insert(any())).thenAnswer(inv -> {
            HrPayrollRun r = inv.getArgument(0);
            return r.getId() == null ? RUN : r.getId();
        });
        when(payrollDetailRepository.insert(any())).thenReturn(1L);
        when(payrollRunRepository.updateById(any())).thenReturn(1);
        when(payrollDetailRepository.updateById(any())).thenReturn(1);
        when(socialEnrollmentRepository.selectByUserId(anyLong())).thenReturn(List.of());
        when(taxDeductionRepository.selectByUserId(anyLong())).thenReturn(List.of());
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        login.when(LoginHelper::getUserId).thenReturn(USER);
        login.when(LoginHelper::getUsername).thenReturn("hr01");
        login.when(LoginHelper::getNickName).thenReturn("人事专员");
        return login;
    }

    private HrEmployeeView emp() {
        return new HrEmployeeView().setUserId(USER).setNickName("张三").setEmployeeNo("20260001")
                .setDeptId(DEPT).setEmpStatus("regular").setEntryDate(LocalDate.of(2026, 1, 15))
                .setBankCard("6222020200112233445");
    }

    private void stubEmployee(HrEmployeeView emp) {
        when(employeeProjectionRepository.selectEmployeePage(1, 500, null, DEPT, null))
                .thenReturn(PageResult.of(List.of(emp), 1, 1, 500));
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp);
    }

    private HrPayrollRun run(String status) {
        HrPayrollRun run = new HrPayrollRun();
        run.setId(RUN);
        run.setMonth(MONTH);
        run.setScopeDeptIds("[" + DEPT + "]");
        run.setStatus(status);
        run.setRevision(0);
        return run;
    }

    /** 定薪链路：基本工资 10000+岗位工资 2000+加班费（公式项默认 0），生效 2026-01-01 */
    private void stubSalary() {
        HrSalaryProfile profile = new HrSalaryProfile();
        profile.setId(PROFILE);
        profile.setUserId(USER);
        profile.setStructureId(STRUCTURE);
        profile.setCurrentVersionId(VERSION);
        when(salaryProfileRepository.selectByUserId(USER)).thenReturn(profile);
        HrSalaryProfileVersion version = new HrSalaryProfileVersion();
        version.setId(VERSION);
        version.setProfileId(PROFILE);
        version.setEffectDate(LocalDate.of(2026, 1, 1));
        version.setItems("[{\"itemId\":\"101\",\"amount\":10000},{\"itemId\":\"102\",\"amount\":2000},{\"itemId\":\"103\",\"amount\":0}]");
        when(salaryProfileVersionRepository.selectByProfileId(PROFILE)).thenReturn(List.of(version));
        HrSalaryStructure structure = new HrSalaryStructure();
        structure.setId(STRUCTURE);
        structure.setItemIds("[101,102,103]");
        when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(structure);
        when(salaryItemRepository.selectByStructureId(STRUCTURE)).thenReturn(List.of(
                item(101L, "基本工资"), item(102L, "岗位工资"), item(103L, "加班费")));
    }

    private HrSalaryItem item(Long id, String name) {
        HrSalaryItem item = new HrSalaryItem();
        item.setId(id);
        item.setStructureId(STRUCTURE);
        item.setName(name);
        item.setKind("earning");
        return item;
    }

    /** 参保：基数 10000，养老 8%+医疗 2%+失业 0.5%+公积金 12%（个人 1050+1200） */
    private void stubSocial() {
        HrSocialEnrollment en = new HrSocialEnrollment();
        en.setId(ENROLLMENT);
        en.setUserId(USER);
        en.setSchemeId(SCHEME);
        en.setBase(new BigDecimal("10000"));
        en.setStartMonth("2026-01");
        en.setEndMonth("");
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of(en));
        HrSocialScheme scheme = new HrSocialScheme();
        scheme.setId(SCHEME);
        scheme.setBaseMin(new BigDecimal("3000"));
        scheme.setBaseMax(new BigDecimal("30000"));
        scheme.setPensionPersonal(new BigDecimal("0.08"));
        scheme.setMedicalPersonal(new BigDecimal("0.02"));
        scheme.setUnemploymentPersonal(new BigDecimal("0.005"));
        scheme.setHousingFundPersonal(new BigDecimal("0.12"));
        when(socialSchemeRepository.selectById(SCHEME)).thenReturn(scheme);
    }

    private HrAttendanceMonthly monthly(boolean locked, String overtimeHours) {
        HrAttendanceMonthly monthly = new HrAttendanceMonthly();
        monthly.setId(70L);
        monthly.setUserId(USER);
        monthly.setMonth(MONTH);
        monthly.setLocked(locked);
        monthly.setOvertimeHours(new BigDecimal(overtimeHours));
        return monthly;
    }

    private HrPayrollDetail detail(Long id, String gross, String tax, String cumulativeTax) {
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setId(id);
        detail.setRunId(RUN);
        detail.setUserId(USER);
        detail.setGross(new BigDecimal(gross));
        detail.setSocialPersonal(new BigDecimal("1050"));
        detail.setHousingFundPersonal(new BigDecimal("1200"));
        detail.setTax(new BigDecimal(tax));
        detail.setOtherDeduction(BigDecimal.ZERO);
        detail.setNet(new BigDecimal(gross).subtract(new BigDecimal("2250")).subtract(new BigDecimal(tax)));
        detail.setTaxProcess("{\"cumulativeTax\":" + cumulativeTax + "}");
        detail.setReceipt(false);
        detail.setRevision(0);
        return detail;
    }

    private HrPayrollRunCreateCmd createCmd(String month, List<Long> scope) {
        HrPayrollRunCreateCmd cmd = new HrPayrollRunCreateCmd();
        cmd.setMonth(month);
        cmd.setScopeDeptIds(scope);
        return cmd;
    }

    // ==================== createRun ====================

    @Test
    void 建单_月份非法拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            assertEquals("月份须为有效年月（YYYY-MM）",
                    assertThrows(ServiceException.class, () -> service.createRun(createCmd("2026-13", List.of(DEPT)))).getMessage());
            verify(payrollRunRepository, never()).insert(any());
        }
    }

    @Test
    void 建单_范围空或非法部门拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            assertEquals("核算范围须为有效部门",
                    assertThrows(ServiceException.class, () -> service.createRun(createCmd(MONTH, List.of()))).getMessage());
            assertEquals("核算范围须为有效部门",
                    assertThrows(ServiceException.class, () -> service.createRun(createCmd(MONTH, List.of(999L)))).getMessage());
        }
    }

    @Test
    void 建单_同月同scope集合等价拒绝_乱序重复不绕过() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun exist = run("archived");
            exist.setScopeDeptIds("[10,11]");
            when(employeeProjectionRepository.selectDeptList(null, null)).thenReturn(List.of(
                    new HrDeptView().setDeptId(DEPT), new HrDeptView().setDeptId(11L)));
            when(payrollRunRepository.selectByMonth(MONTH)).thenReturn(List.of(exist));
            // TC-PAY-09：['11','10','11'] 与 ['10','11'] 集合等价；含 archived 同月同范围只允许一张
            assertEquals("该月该部门范围已有核算单",
                    assertThrows(ServiceException.class,
                            () -> service.createRun(createCmd(MONTH, List.of(11L, DEPT, 11L)))).getMessage());
            verify(payrollRunRepository, never()).insert(any());
        }
    }

    @Test
    void 建单_同月交叉scope拒绝_双向覆盖() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectDeptList(null, null)).thenReturn(List.of(
                    new HrDeptView().setDeptId(DEPT), new HrDeptView().setDeptId(11L)));
            // R1 I1：已有 [10] 建 [10,11]（超集）——D10 员工会双份薪酬，交集拒
            HrPayrollRun exist = run("calculated");
            when(payrollRunRepository.selectByMonth(MONTH)).thenReturn(List.of(exist));
            assertEquals("该月已有核算单覆盖所选部门范围（部门 10），不可重复建单",
                    assertThrows(ServiceException.class,
                            () -> service.createRun(createCmd(MONTH, List.of(DEPT, 11L)))).getMessage());
            // 反向：已有 [10,11] 建 [11]（子集）同样拒
            exist.setScopeDeptIds("[10,11]");
            assertEquals("该月已有核算单覆盖所选部门范围（部门 11），不可重复建单",
                    assertThrows(ServiceException.class,
                            () -> service.createRun(createCmd(MONTH, List.of(11L)))).getMessage());
            verify(payrollRunRepository, never()).insert(any());
            verify(payrollDetailRepository, never()).insert(any());
        }
    }

    @Test
    void 建单_同月不相交scope放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectDeptList(null, null)).thenReturn(List.of(
                    new HrDeptView().setDeptId(DEPT), new HrDeptView().setDeptId(11L)));
            HrPayrollRun exist = run("paid");
            when(payrollRunRepository.selectByMonth(MONTH)).thenReturn(List.of(exist));
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, 11L, null))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 500));
            // 同月按不相交部门拆单合法：[10] 已 paid，[11] 放行
            assertEquals(RUN, service.createRun(createCmd(MONTH, List.of(11L))));
            ArgumentCaptor<HrPayrollRun> cap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).insert(cap.capture());
            assertEquals("[11]", cap.getValue().getScopeDeptIds());
        }
    }

    @Test
    void 建单_交叉门只对非draft_草稿交叉不拦() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectDeptList(null, null)).thenReturn(List.of(
                    new HrDeptView().setDeptId(DEPT), new HrDeptView().setDeptId(11L)));
            // R1 口径钉住：交集门只看非 draft run（草稿可弃可改，等价门仍拦同 scope 草稿）
            HrPayrollRun exist = run("draft");
            when(payrollRunRepository.selectByMonth(MONTH)).thenReturn(List.of(exist));
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, DEPT, null))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 500));
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, 11L, null))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 500));
            assertEquals(RUN, service.createRun(createCmd(MONTH, List.of(DEPT, 11L))));
            verify(payrollRunRepository).insert(any());
        }
    }

    @Test
    void 建单_draftId重试幂等短路_异单占用拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun exist = run("draft");
            when(payrollRunRepository.selectById(RUN)).thenReturn(exist);
            HrPayrollRunCreateCmd cmd = createCmd(MONTH, List.of(DEPT));
            cmd.setDraftId(RUN);
            assertEquals(RUN, service.createRun(cmd), "同月同 scope 重试复用同 id 零写入");
            verify(payrollRunRepository, never()).insert(any());
            HrPayrollRunCreateCmd other = createCmd("2026-02", List.of(DEPT));
            other.setDraftId(RUN);
            assertEquals("草稿 id 已被其他核算单占用",
                    assertThrows(ServiceException.class, () -> service.createRun(other)).getMessage());
        }
    }

    @Test
    void 建单_draft单加在职员工骨架_非在职未入职不建() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrEmployeeView left = new HrEmployeeView().setUserId(778L).setNickName("离职者")
                    .setDeptId(DEPT).setEmpStatus("left").setEntryDate(LocalDate.of(2025, 1, 1));
            HrEmployeeView future = new HrEmployeeView().setUserId(779L).setNickName("未入职")
                    .setDeptId(DEPT).setEmpStatus("regular").setEntryDate(LocalDate.of(2026, 2, 1));
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, DEPT, null))
                    .thenReturn(PageResult.of(List.of(emp(), left, future), 3, 1, 500));
            Long id = service.createRun(createCmd(MONTH, List.of(DEPT)));
            assertEquals(RUN, id);
            ArgumentCaptor<HrPayrollRun> runCap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).insert(runCap.capture());
            assertEquals("draft", runCap.getValue().getStatus());
            assertEquals("[10]", runCap.getValue().getScopeDeptIds());
            ArgumentCaptor<HrPayrollDetail> detailCap = ArgumentCaptor.forClass(HrPayrollDetail.class);
            verify(payrollDetailRepository).insert(detailCap.capture());
            assertEquals(USER, detailCap.getValue().getUserId(), "仅在职+已入职员工建骨架");
            assertEquals(0, new BigDecimal("0.00").compareTo(detailCap.getValue().getNet()));
            assertFalse(detailCap.getValue().getReceipt());
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("新增", logCap.getValue().getField());
            assertEquals("2026-01 范围1部门", logCap.getValue().getAfter());
        }
    }

    // ==================== runPayroll 状态门/阻断 ====================

    @Test
    void 核算_不存在与终态状态门() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(null);
            assertEquals("核算单不存在",
                    assertThrows(ServiceException.class, () -> service.runPayroll(RUN)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            assertEquals("核算单已发放，不得重算",
                    assertThrows(ServiceException.class, () -> service.runPayroll(RUN)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("archived"));
            assertEquals("核算单已发放，不得重算",
                    assertThrows(ServiceException.class, () -> service.runPayroll(RUN)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("approved"));
            assertEquals("核算单已审定，不得重算（审批流预留）",
                    assertThrows(ServiceException.class, () -> service.runPayroll(RUN)).getMessage());
            verify(payrollDetailRepository, never()).insert(any());
        }
    }

    @Test
    void 核算_范围内无在职员工拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            when(employeeProjectionRepository.selectEmployeePage(1, 500, null, DEPT, null))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 500));
            assertEquals("范围内无在职应核算员工",
                    assertThrows(ServiceException.class, () -> service.runPayroll(RUN)).getMessage());
        }
    }

    @Test
    void 核算_月报缺失或未锁定整批阻断零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            stubEmployee(emp());
            stubSalary();
            when(attendanceMonthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(null);
            PayrollRunResultVo missing = service.runPayroll(RUN);
            assertFalse(missing.isOk());
            assertEquals("存在 1 项阻断异常，核算未执行", missing.getMsg());
            assertEquals("未找到当月月报（先刷新月报）", missing.getIssues().get(0).getReason());
            assertEquals("block", missing.getIssues().get(0).getLevel());
            when(attendanceMonthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(monthly(false, "0"));
            PayrollRunResultVo unlocked = service.runPayroll(RUN);
            assertFalse(unlocked.isOk(), "TC-ATT-10：月报未锁定整批阻断");
            assertEquals("月报未锁定", unlocked.getIssues().get(0).getReason());
            verify(payrollDetailRepository, never()).insert(any());
            verify(payrollRunRepository, never()).updateById(any());
        }
    }

    @Test
    void 核算_无定薪阻断_无参保与缺基本工资行警告() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            stubEmployee(emp());
            when(attendanceMonthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(monthly(true, "0"));
            when(salaryProfileRepository.selectByUserId(USER)).thenReturn(null);
            PayrollRunResultVo blocked = service.runPayroll(RUN);
            assertFalse(blocked.isOk(), "无定薪阻断不臆造工资金额（TC-PAY-08）");
            assertTrue(blocked.getIssues().stream().anyMatch(i -> "无生效定薪版本".equals(i.getReason())));
            assertTrue(blocked.getIssues().stream().anyMatch(i -> "warn".equals(i.getLevel())
                    && "无当月参保，社保公积金按 0".equals(i.getReason())));
            // 有定薪但结构缺基本工资行：warn 放行，加班费按 0
            stubSalary();
            HrSalaryStructure noBase = new HrSalaryStructure();
            noBase.setId(STRUCTURE);
            noBase.setItemIds("[102,103]");
            when(salaryStructureRepository.selectById(STRUCTURE)).thenReturn(noBase);
            PayrollRunResultVo warned = service.runPayroll(RUN);
            assertTrue(warned.isOk());
            assertTrue(warned.getIssues().stream().anyMatch(i -> "薪资结构缺基本工资行，加班费按 0".equals(i.getReason())));
        }
    }

    // ==================== runPayroll 全链路数值 ====================

    @Test
    void 核算_首月全链路_加班费不重复乘倍率_税与实发对拍() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            stubEmployee(emp());
            stubSalary();
            stubSocial();
            // 17.4h 已是含倍率计薪工时：17.4×10000/21.75/8=1000，不得再乘 1.5/2/3
            when(attendanceMonthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(monthly(true, "17.4"));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk());
            assertEquals(1, result.getDetailCount());
            ArgumentCaptor<HrPayrollDetail> cap = ArgumentCaptor.forClass(HrPayrollDetail.class);
            verify(payrollDetailRepository).insert(cap.capture());
            HrPayrollDetail d = cap.getValue();
            assertEquals(0, new BigDecimal("13000.00").compareTo(d.getGross()), "10000+2000+加班费1000");
            assertEquals(0, new BigDecimal("1050.00").compareTo(d.getSocialPersonal()));
            assertEquals(0, new BigDecimal("1200.00").compareTo(d.getHousingFundPersonal()));
            // 累计收入 13000−(5000×1+2250)=5750→3% 档 172.50；prepaid 0
            assertEquals(0, new BigDecimal("172.50").compareTo(d.getTax()));
            assertEquals(0, new BigDecimal("10577.50").compareTo(d.getNet()));
            assertTrue(d.getTaxProcess().contains("\"cumulativeIncome\":13000"));
            assertTrue(d.getTaxProcess().contains("\"cumulativeTax\":172.5"));
            assertTrue(d.getTaxProcess().contains("\"prepaid\":0"));
            assertTrue(d.getItems().contains("\"source\":\"考勤月报70\""), "加班费行溯源月报");
            assertTrue(d.getItems().contains("\"source\":\"参保登记60\""));
            assertTrue(d.getItems().contains("\"amount\":-2250"));
            // 留痕掩码：明文薪资不得入台账
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("核算", logCap.getValue().getField());
            assertEquals("draft", logCap.getValue().getBefore());
            assertEquals("calculated 1人 应发**** 实发****", logCap.getValue().getAfter());
            ArgumentCaptor<HrPayrollRun> runCap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).updateById(runCap.capture());
            assertEquals("calculated", runCap.getValue().getStatus());
        }
    }

    @Test
    void 核算_prepaid取archived明细cumulativeTax非_tax求和_draft排除() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun feb = run("draft");
            feb.setMonth("2026-02");
            when(payrollRunRepository.selectById(RUN)).thenReturn(feb);
            stubEmployee(emp());
            stubSalary();
            stubSocial();
            HrAttendanceMonthly febMonthly = monthly(true, "0");
            febMonthly.setMonth("2026-02");
            when(attendanceMonthlyRepository.selectByUserMonth(USER, "2026-02")).thenReturn(febMonthly);
            // 1 月 archived：tax=0（钳 0 不退税月）但 cumulativeTax=172.50——prepaid 必须取 172.50 非 Σtax=0
            HrPayrollRun jan = run("archived");
            jan.setId(801L);
            HrPayrollDetail janDetail = detail(8011L, "13000", "0", "172.50");
            janDetail.setRunId(801L);
            // 1 月另有 draft run：明细不得进累计（前端 status!=='draft' 过滤）
            HrPayrollRun janDraft = run("draft");
            janDraft.setId(802L);
            HrPayrollDetail draftDetail = detail(8021L, "99999", "0", "0");
            draftDetail.setRunId(802L);
            when(payrollRunRepository.selectByMonth("2026-01")).thenReturn(List.of(jan, janDraft));
            when(payrollDetailRepository.selectByRunId(801L)).thenReturn(List.of(janDetail));
            when(payrollDetailRepository.selectByRunId(802L)).thenReturn(List.of(draftDetail));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk());
            ArgumentCaptor<HrPayrollDetail> cap = ArgumentCaptor.forClass(HrPayrollDetail.class);
            verify(payrollDetailRepository).insert(cap.capture());
            HrPayrollDetail d = cap.getValue();
            // 累计收入 13000+12000=25000；扣除 5000×2+4500=14500；应税 10500→315；本期 315−172.50=142.50
            assertEquals(0, new BigDecimal("12000.00").compareTo(d.getGross()));
            assertEquals(0, new BigDecimal("142.50").compareTo(d.getTax()));
            assertTrue(d.getTaxProcess().contains("\"cumulativeIncome\":25000"));
            assertTrue(d.getTaxProcess().contains("\"prepaid\":172.5"));
            assertEquals(0, new BigDecimal("9607.50").compareTo(d.getNet()));
        }
    }

    @Test
    void 核算_无run月份按定薪版本投影_不含加班奖惩() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun mar = run("draft");
            mar.setMonth("2026-03");
            when(payrollRunRepository.selectById(RUN)).thenReturn(mar);
            stubEmployee(emp());
            stubSalary();
            stubSocial();
            HrAttendanceMonthly marMonthly = monthly(true, "0");
            marMonthly.setMonth("2026-03");
            when(attendanceMonthlyRepository.selectByUserMonth(USER, "2026-03")).thenReturn(marMonthly);
            // 1 月无 run（投影 12000，不含加班）；2 月 paid 明细 gross 12000 cumulativeTax 315
            HrPayrollRun feb = run("paid");
            feb.setId(801L);
            feb.setMonth("2026-02");
            HrPayrollDetail febDetail = detail(8011L, "12000", "142.50", "315");
            febDetail.setRunId(801L);
            when(payrollRunRepository.selectByMonth("2026-02")).thenReturn(List.of(feb));
            when(payrollDetailRepository.selectByRunId(801L)).thenReturn(List.of(febDetail));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk());
            ArgumentCaptor<HrPayrollDetail> cap = ArgumentCaptor.forClass(HrPayrollDetail.class);
            verify(payrollDetailRepository).insert(cap.capture());
            // 累计 12000×3=36000；扣除 15000+6750=21750；应税 14250→427.50；本期 427.50−315=112.50
            assertEquals(0, new BigDecimal("112.50").compareTo(cap.getValue().getTax()));
            assertTrue(cap.getValue().getTaxProcess().contains("\"cumulativeIncome\":36000"));
        }
    }

    @Test
    void 核算_中途入职任职月数与专项附加年度额() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun mar = run("draft");
            mar.setMonth("2026-03");
            when(payrollRunRepository.selectById(RUN)).thenReturn(mar);
            HrEmployeeView midEntry = emp().setEntryDate(LocalDate.of(2026, 2, 1));
            stubEmployee(midEntry);
            stubSalary();
            stubSocial();
            HrAttendanceMonthly marMonthly = monthly(true, "0");
            marMonthly.setMonth("2026-03");
            when(attendanceMonthlyRepository.selectByUserMonth(USER, "2026-03")).thenReturn(marMonthly);
            HrTaxDeduction deduction = new HrTaxDeduction();
            deduction.setUserId(USER);
            deduction.setYear(2026);
            deduction.setReviewed(true);
            deduction.setMonthlyAmount(new BigDecimal("1000"));
            HrTaxDeduction unreviewed = new HrTaxDeduction();
            unreviewed.setUserId(USER);
            unreviewed.setYear(2026);
            unreviewed.setReviewed(false);
            unreviewed.setMonthlyAmount(new BigDecimal("9000"));
            when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(deduction, unreviewed));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk());
            ArgumentCaptor<HrPayrollDetail> cap = ArgumentCaptor.forClass(HrPayrollDetail.class);
            verify(payrollDetailRepository).insert(cap.capture());
            // TC-PAY-06：2 月入职 3 月核算 months=2（2 月无 run 投影 12000）；只消费 reviewed 专项 1000×2
            // 累计 24000−(10000+4500+2000)=7500→225；prepaid 0
            assertEquals(0, new BigDecimal("225.00").compareTo(cap.getValue().getTax()));
            assertTrue(cap.getValue().getTaxProcess().contains("\"cumulativeDeduction\":16500"));
        }
    }

    @Test
    void 核算_奖惩生效当月入行_奖励进应发罚款进其他扣款() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            stubEmployee(emp());
            stubSalary();
            stubSocial();
            when(attendanceMonthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(monthly(true, "0"));
            HrRewardPunishment reward = new HrRewardPunishment();
            reward.setId(501L);
            reward.setUserId(USER);
            reward.setKind("reward");
            reward.setCategory("嘉奖");
            reward.setAmount(new BigDecimal("500"));
            reward.setEffectDate(LocalDate.of(2026, 1, 20));
            HrRewardPunishment fine = new HrRewardPunishment();
            fine.setId(502L);
            fine.setUserId(USER);
            fine.setKind("punishment");
            fine.setCategory("警告");
            fine.setAmount(new BigDecimal("200"));
            fine.setEffectDate(LocalDate.of(2026, 1, 21));
            HrRewardPunishment otherMonth = new HrRewardPunishment();
            otherMonth.setId(503L);
            otherMonth.setUserId(USER);
            otherMonth.setKind("reward");
            otherMonth.setCategory("嘉奖");
            otherMonth.setAmount(new BigDecimal("900"));
            otherMonth.setEffectDate(LocalDate.of(2026, 2, 1));
            when(rewardPunishmentRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(reward, fine, otherMonth), 3, 1, 500));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk());
            ArgumentCaptor<HrPayrollDetail> cap = ArgumentCaptor.forClass(HrPayrollDetail.class);
            verify(payrollDetailRepository).insert(cap.capture());
            HrPayrollDetail d = cap.getValue();
            assertEquals(0, new BigDecimal("12500.00").compareTo(d.getGross()), "奖励入应发；异月奖惩不入");
            assertEquals(0, new BigDecimal("200.00").compareTo(d.getOtherDeduction()));
            assertTrue(d.getItems().contains("奖励（嘉奖）"));
            assertTrue(d.getItems().contains("\"source\":\"奖惩单502\""));
            assertTrue(d.getItems().contains("\"amount\":-200"));
        }
    }

    @Test
    void 核算_重算原位替换_下游warn_乐观锁冲突回滚() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun jan = run("calculated");
            when(payrollRunRepository.selectById(RUN)).thenReturn(jan);
            stubEmployee(emp());
            stubSalary();
            stubSocial();
            when(attendanceMonthlyRepository.selectByUserMonth(USER, MONTH)).thenReturn(monthly(true, "0"));
            HrPayrollDetail old = detail(1L, "12000", "142.50", "142.50");
            when(payrollDetailRepository.selectByRunId(RUN)).thenReturn(List.of(old));
            // 下游 2 月已有 calculated run → warn 需依次重算
            HrPayrollRun feb = run("calculated");
            feb.setId(801L);
            feb.setMonth("2026-02");
            when(payrollRunRepository.selectByMonth("2026-02")).thenReturn(List.of(feb));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk());
            assertTrue(result.getIssues().stream().anyMatch(i -> "warn".equals(i.getLevel())
                    && i.getReason().contains("下游 2026-02 已有核算单")));
            verify(payrollDetailRepository).deleteByIds(eq(List.of(1L)), eq(OPERATOR));
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("重算", logCap.getValue().getField());
            assertEquals("1人 应发**** 实发****", logCap.getValue().getBefore(), "重算 before 旧合计掩码");
            // 乐观锁冲突：run 回写 0 行抛冲突（事务回滚明细替换）
            when(payrollRunRepository.updateById(any())).thenReturn(0);
            assertEquals("数据已被其他会话修改，请刷新后重试",
                    assertThrows(ServiceException.class, () -> service.runPayroll(RUN)).getMessage());
        }
    }

    @Test
    void 核算_上游已核算未发放warn不阻断() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollRun feb = run("draft");
            feb.setMonth("2026-02");
            when(payrollRunRepository.selectById(RUN)).thenReturn(feb);
            stubEmployee(emp());
            stubSalary();
            stubSocial();
            HrAttendanceMonthly febMonthly = monthly(true, "0");
            febMonthly.setMonth("2026-02");
            when(attendanceMonthlyRepository.selectByUserMonth(USER, "2026-02")).thenReturn(febMonthly);
            HrPayrollRun jan = run("calculated");
            jan.setId(801L);
            when(payrollRunRepository.selectByMonth("2026-01")).thenReturn(List.of(jan));
            when(payrollDetailRepository.selectByRunId(801L))
                    .thenReturn(List.of(detail(8011L, "12000", "142.50", "142.50")));
            PayrollRunResultVo result = service.runPayroll(RUN);
            assertTrue(result.isOk(), "跨月顺序 warn 不阻断（演示允许跳算）");
            assertTrue(result.getIssues().stream().anyMatch(i -> "warn".equals(i.getLevel())
                    && i.getReason().contains("上游 2026-01 已核算未发放")));
        }
    }

    // ==================== 状态机 ====================

    @Test
    void 审定_状态门与幂等短路() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            assertEquals("仅已核算单可审定",
                    assertThrows(ServiceException.class, () -> service.approveRun(RUN)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("calculated"));
            service.approveRun(RUN);
            ArgumentCaptor<HrPayrollRun> cap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).updateById(cap.capture());
            assertEquals("approved", cap.getValue().getStatus());
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("审定", logCap.getValue().getField());
            assertEquals("calculated", logCap.getValue().getBefore());
            assertEquals("approved", logCap.getValue().getAfter());
            // 已 approved 幂等短路零写
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("approved"));
            service.approveRun(RUN);
            verify(payrollRunRepository, org.mockito.Mockito.times(1)).updateById(any());
        }
    }

    @Test
    void 归档_仅paid可归档() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("calculated"));
            assertEquals("仅已发放单可归档",
                    assertThrows(ServiceException.class, () -> service.archiveRun(RUN)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            service.archiveRun(RUN);
            ArgumentCaptor<HrPayrollRun> cap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).updateById(cap.capture());
            assertEquals("archived", cap.getValue().getStatus());
        }
    }

    @Test
    void 发放_状态门_时刻解析_凭证留痕_幂等() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            assertEquals("请先完成核算",
                    assertThrows(ServiceException.class, () -> service.payRun(RUN, null)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("archived"));
            assertEquals("核算单已归档",
                    assertThrows(ServiceException.class, () -> service.payRun(RUN, null)).getMessage());
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("calculated"));
            HrPayrollPayCmd bad = new HrPayrollPayCmd();
            bad.setPaidTime("2026/01/31");
            assertEquals("发放时间须为 YYYY-MM-DD HH:mm 格式",
                    assertThrows(ServiceException.class, () -> service.payRun(RUN, bad)).getMessage());
            HrPayrollPayCmd cmd = new HrPayrollPayCmd();
            cmd.setPaidTime("2026-01-31 10:30");
            cmd.setVoucher("[{\"name\":\"回单.pdf\",\"url\":\"/oss/1\"}]");
            service.payRun(RUN, cmd);
            ArgumentCaptor<HrPayrollRun> cap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).updateById(cap.capture());
            assertEquals("paid", cap.getValue().getStatus());
            assertEquals(LocalDateTime.of(2026, 1, 31, 10, 30), cap.getValue().getPaidTime());
            assertEquals(cmd.getVoucher(), cap.getValue().getVoucher());
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("发放登记", logCap.getValue().getField());
            assertTrue(logCap.getValue().getAfter().startsWith("paid 2026-01-31 10:30:00 凭证"));
            assertEquals(cmd.getVoucher(), logCap.getValue().getSourceDoc());
            // 已 paid 幂等短路零写
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            service.payRun(RUN, null);
            verify(payrollRunRepository, org.mockito.Mockito.times(1)).updateById(any());
        }
    }

    @Test
    void 发放_空时刻取当前_approved可发放() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("approved"));
            service.payRun(RUN, new HrPayrollPayCmd());
            ArgumentCaptor<HrPayrollRun> cap = ArgumentCaptor.forClass(HrPayrollRun.class);
            verify(payrollRunRepository).updateById(cap.capture());
            assertEquals("paid", cap.getValue().getStatus());
            assertNotNull(cap.getValue().getPaidTime());
            assertNull(cap.getValue().getVoucher());
        }
    }

    // ==================== 签收/本人/银行导出 ====================

    @Test
    void 签收_非本人无代签权与未登录_零写入() {
        try (MockedStatic<LoginHelper> login = login()) {
            // B4-T2：非本人且无 PAY_VIEW 代签权拒（gate 默认 false）；未登录一律拒
            HrPayrollDetail d = detail(1L, "12000", "142.50", "142.50");
            d.setUserId(888L);
            when(payrollDetailRepository.selectById(1L)).thenReturn(d);
            when(permissionGate.has(org.flowengine.hr.application.core.support.HrPermissionGate.PAY_VIEW))
                    .thenReturn(false);
            assertEquals("仅本人或持薪酬查看权限的 HR 可签收工资条",
                    assertThrows(ServiceException.class, () -> service.signReceipt(1L)).getMessage());
            verify(payrollDetailRepository, never()).updateById(any());
            login.when(LoginHelper::getUserId).thenThrow(new RuntimeException("未登录"));
            assertEquals("仅本人或持薪酬查看权限的 HR 可签收工资条",
                    assertThrows(ServiceException.class, () -> service.signReceipt(1L)).getMessage());
        }
    }

    @Test
    void 签收_HR代签_持PAY_VIEW_留痕区分代签不含金额() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // B4-T2：照 payslip.vue canSign=PAY_VIEW||本人——HR 代签 operator≠userId，留痕 field=代签 区分
            HrPayrollDetail d = detail(1L, "12000", "142.50", "142.50");
            d.setUserId(888L);
            when(payrollDetailRepository.selectById(1L)).thenReturn(d);
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            when(permissionGate.has(org.flowengine.hr.application.core.support.HrPermissionGate.PAY_VIEW))
                    .thenReturn(true);
            HrEmployeeView target = emp();
            target.setUserId(888L).setNickName("李四");
            when(employeeProjectionRepository.selectEmployeeByUserId(888L)).thenReturn(target);
            service.signReceipt(1L);
            assertTrue(d.getReceipt());
            assertNotNull(d.getReceiptTime());
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("代签", logCap.getValue().getField(), "代签留痕与本人签收区分");
            assertEquals("未签收", logCap.getValue().getBefore());
            assertTrue(logCap.getValue().getAfter().startsWith("已签收 "));
            assertTrue(logCap.getValue().getAfter().endsWith("（HR 代签）"));
            assertFalse(logCap.getValue().getAfter().contains("12000"), "代签留痕同样不含金额");
            assertEquals("李四 2026-01 工资条", logCap.getValue().getEntityName(), "台账归口被代签员工");
            // 已签收幂等短路零写（代签同口径）
            service.signReceipt(1L);
            verify(payrollDetailRepository, org.mockito.Mockito.times(1)).updateById(any());
        }
    }

    @Test
    void 签收_HR代签_draft骨架同样拒签() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // B4-T2：代签不豁免 draft 骨架门（R1 I2 口径对本人/代签一致）
            HrPayrollDetail d = detail(1L, "0", "0", "0");
            d.setUserId(888L);
            when(payrollDetailRepository.selectById(1L)).thenReturn(d);
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            when(permissionGate.has(org.flowengine.hr.application.core.support.HrPermissionGate.PAY_VIEW))
                    .thenReturn(true);
            assertEquals("工资条尚未核算，不可签收",
                    assertThrows(ServiceException.class, () -> service.signReceipt(1L)).getMessage());
            verify(payrollDetailRepository, never()).updateById(any());
            verify(changeLogService, never()).append(any());
        }
    }

    @Test
    void 签收_本人写入留痕不含金额_已签收幂等() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrPayrollDetail d = detail(1L, "12000", "142.50", "142.50");
            when(payrollDetailRepository.selectById(1L)).thenReturn(d);
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp());
            service.signReceipt(1L);
            assertTrue(d.getReceipt());
            assertNotNull(d.getReceiptTime());
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("payrollDetail", logCap.getValue().getEntity());
            assertEquals("签收", logCap.getValue().getField());
            assertEquals("未签收", logCap.getValue().getBefore());
            assertTrue(logCap.getValue().getAfter().startsWith("已签收 "));
            assertFalse(logCap.getValue().getAfter().contains("12000"), "签收留痕不含金额");
            assertEquals("张三 2026-01 工资条", logCap.getValue().getEntityName());
            // 已签收幂等短路零写
            service.signReceipt(1L);
            verify(payrollDetailRepository, org.mockito.Mockito.times(1)).updateById(any());
        }
    }

    @Test
    void 签收_草稿工资条拒绝_零写入零留痕() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // R1 I2：0 元草稿骨架不可签收——runPayroll 原位替换后签收留痕会成孤儿
            HrPayrollDetail d = detail(1L, "0", "0", "0");
            when(payrollDetailRepository.selectById(1L)).thenReturn(d);
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            assertEquals("工资条尚未核算，不可签收",
                    assertThrows(ServiceException.class, () -> service.signReceipt(1L)).getMessage());
            assertFalse(d.getReceipt());
            verify(payrollDetailRepository, never()).updateById(any());
            verify(changeLogService, never()).append(any());
        }
    }

    @Test
    void 签收_孤儿明细拒绝_零写入零留痕() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // T7 Nit-1（20261117-chenweihua）：run 缺失孤儿明细拒签，与 myPayslips 排除孤儿口径对称
            HrPayrollDetail d = detail(1L, "12000", "142.50", "142.50");
            when(payrollDetailRepository.selectById(1L)).thenReturn(d);
            when(payrollRunRepository.selectById(RUN)).thenReturn(null);
            assertEquals("明细所属核算单缺失，不可签收",
                    assertThrows(ServiceException.class, () -> service.signReceipt(1L)).getMessage());
            assertFalse(d.getReceipt());
            verify(payrollDetailRepository, never()).updateById(any());
            verify(changeLogService, never()).append(any());
        }
    }

    @Test
    void 本人工资条_登录人强制_未登录空列表() {
        try (MockedStatic<LoginHelper> login = login()) {
            when(payrollDetailRepository.selectByUserMonth(USER, MONTH))
                    .thenReturn(List.of(detail(1L, "12000", "142.50", "142.50")));
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            List<HrPayrollDetailVo> mine = service.myPayslips(MONTH);
            assertEquals(1, mine.size());
            verify(payrollDetailRepository).selectByUserMonth(USER, MONTH);
            login.when(LoginHelper::getUserId).thenThrow(new RuntimeException("未登录"));
            assertTrue(service.myPayslips(MONTH).isEmpty(), "未登录空列表不泄露任何明细");
        }
    }

    @Test
    void 本人工资条_排除draft_run明细与孤儿明细() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // R1 I2：draft run 的 0 元骨架不下发；run 缺失的孤儿明细一并排除
            HrPayrollDetail skeleton = detail(1L, "0", "0", "0");
            HrPayrollDetail real = detail(2L, "12000", "142.50", "142.50");
            real.setRunId(801L);
            HrPayrollDetail orphan = detail(3L, "12000", "142.50", "142.50");
            orphan.setRunId(802L);
            when(payrollDetailRepository.selectByUserMonth(USER, MONTH))
                    .thenReturn(List.of(skeleton, real, orphan));
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("draft"));
            HrPayrollRun paid = run("paid");
            paid.setId(801L);
            when(payrollRunRepository.selectById(801L)).thenReturn(paid);
            when(payrollRunRepository.selectById(802L)).thenReturn(null);
            List<HrPayrollDetailVo> mine = service.myPayslips(MONTH);
            assertEquals(1, mine.size());
            assertEquals(2L, mine.get(0).getId(), "仅非 draft run 明细下发");
        }
    }

    @Test
    void 本人工资条_month空白_全月份_排除draft与孤儿() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            // B4-T2：mine month 可选——空=全部月份（照前端 mySlips 列全月），走 selectByUser 新端口；
            // draft run 骨架与孤儿明细排除口径与按月查询一致（R1 I2）
            HrPayrollDetail jan = detail(1L, "12000", "142.50", "142.50");
            HrPayrollDetail feb = detail(2L, "13000", "200.00", "342.50");
            feb.setRunId(801L);
            HrPayrollDetail skeleton = detail(3L, "0", "0", "0");
            skeleton.setRunId(802L);
            HrPayrollDetail orphan = detail(4L, "12000", "142.50", "142.50");
            orphan.setRunId(803L);
            when(payrollDetailRepository.selectByUser(USER))
                    .thenReturn(List.of(jan, feb, skeleton, orphan));
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("paid"));
            HrPayrollRun febRun = run("archived");
            febRun.setId(801L);
            febRun.setMonth("2026-02");
            when(payrollRunRepository.selectById(801L)).thenReturn(febRun);
            HrPayrollRun draftRun = run("draft");
            draftRun.setId(802L);
            when(payrollRunRepository.selectById(802L)).thenReturn(draftRun);
            when(payrollRunRepository.selectById(803L)).thenReturn(null);
            List<HrPayrollDetailVo> mine = service.myPayslips(" ");
            assertEquals(2, mine.size(), "全月份下发 paid/archived 两月明细");
            assertEquals("2026-01", mine.get(0).getMonth(), "mine 回填核算月份（前端卡片月标签）");
            assertEquals("2026-02", mine.get(1).getMonth());
            verify(payrollDetailRepository).selectByUser(USER);
            verify(payrollDetailRepository, never()).selectByUserMonth(anyLong(), anyString());
        }
    }

    @Test
    void 本人工资条_month空白_未登录空列表() {
        try (MockedStatic<LoginHelper> login = login()) {
            login.when(LoginHelper::getUserId).thenThrow(new RuntimeException("未登录"));
            assertTrue(service.myPayslips(null).isEmpty(), "未登录空列表不泄露任何明细");
            verify(payrollDetailRepository, never()).selectByUser(anyLong());
        }
    }

    @Test
    void 银行导出_仅paid_整批合计断言_留痕掩码() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(payrollRunRepository.selectById(RUN)).thenReturn(run("calculated"));
            assertEquals("仅已发放核算单可导出银行文件",
                    assertThrows(ServiceException.class, () -> service.bankExport(RUN)).getMessage());
            HrPayrollRun paid = run("paid");
            paid.setPaidTime(LocalDateTime.of(2026, 1, 31, 10, 30));
            when(payrollRunRepository.selectById(RUN)).thenReturn(paid);
            when(payrollDetailRepository.selectByRunId(RUN)).thenReturn(List.of());
            assertEquals("该核算单无明细，无可导出记录",
                    assertThrows(ServiceException.class, () -> service.bankExport(RUN)).getMessage());
            HrPayrollDetail mine = detail(1L, "12000", "142.50", "142.50");
            HrPayrollDetail missing = detail(2L, "12000", "142.50", "142.50");
            missing.setUserId(888L);
            when(payrollDetailRepository.selectByRunId(RUN)).thenReturn(List.of(mine, missing));
            when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp());
            when(employeeProjectionRepository.selectEmployeeByUserId(888L)).thenReturn(null);
            PayrollBankExportVo vo = service.bankExport(RUN);
            assertEquals(2, vo.getCount());
            assertEquals(0, new BigDecimal("19215.00").compareTo(vo.getTotal()), "TC-PAY-11 整批合计=Σnet");
            assertEquals("张三", vo.getRows().get(0).getUserName());
            assertEquals("6222020200112233445", vo.getRows().get(0).getBankCard(), "银行文件卡号全号明文（代发必需）");
            assertEquals("888", vo.getRows().get(1).getUserName(), "缺档案 userId 占位不阻断");
            assertEquals(2, vo.getWarnings().size(), "缺档案+空卡号各自计数警告");
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(logCap.capture());
            assertEquals("银行导出", logCap.getValue().getField());
            assertEquals("导出 2 笔，合计 ****", logCap.getValue().getAfter(), "导出留痕合计掩码");
        }
    }
}