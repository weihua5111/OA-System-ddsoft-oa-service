package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.impl.RegularizationEffectServiceImpl;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysUserService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 转正生效联动单测（覆盖清单 #6 + #9 薪资留痕掩码）。
 * 钉住：仅试用期可转正（R37 跨单重复生效拒绝零写入）；formalDate 空兜底今天并回填；
 * 职级写 extension.job_level_id（0 行回退建档）；调薪 >0 才写沿革；salary 留痕前后值写入侧「****」；
 * sys_user.formal_date 同步；回写 effected；幂等零写；乐观锁冲突文案。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class RegularizationEffectServiceImplTest {

    private static final Long DOC_ID = 8802L;
    private static final Long USER = 777L;
    private static final String OPERATOR = "9001";
    private static final LocalDate REGULAR_DATE = LocalDate.of(2026, 4, 1);
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrRegularizationRepository regularizationRepository;
    @Mock
    private HrEmployeeProjectionRepository projectionRepository;
    @Mock
    private HrEmployeeExtensionRepository extensionRepository;
    @Mock
    private HrSalaryHistoryRepository salaryHistoryRepository;
    @Mock
    private HrChangeLogService changeLogService;
    @Mock
    private ISysUserService sysUserService;

    @InjectMocks
    private RegularizationEffectServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrRegularization approvedDoc() {
        HrRegularization doc = new HrRegularization();
        doc.setId(DOC_ID);
        doc.setUserId(USER);
        doc.setApprovalStatus("approved");
        doc.setRegularDate(REGULAR_DATE);
        doc.setNewLevelId(12L);
        doc.setNewSalary(new BigDecimal("15000"));
        doc.setRevision(1);
        return doc;
    }

    private HrEmployeeView probationEmp() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setNickName("张三");
        emp.setEmpStatus("probation");
        emp.setLevelId(11L);
        emp.setStatus("0");
        return emp;
    }

    private void stubHappyPath(HrRegularization doc) {
        lenient().when(regularizationRepository.selectById(DOC_ID)).thenReturn(doc);
        lenient().when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(probationEmp());
        HrSalaryHistory base = new HrSalaryHistory();
        base.setSalary(new BigDecimal("12000"));
        base.setSourceDoc("8801");
        lenient().when(salaryHistoryRepository.selectByUserId(USER)).thenReturn(List.of(base));
        lenient().when(extensionRepository.updateJobLevel(USER, 12L, OPERATOR)).thenReturn(1);
        lenient().when(sysUserService.updateUser(any(SysUserBo.class))).thenReturn(1);
        lenient().when(regularizationRepository.updateById(doc)).thenReturn(1);
    }

    @Test
    void 生效_职级调薪日期_逐字段留痕_薪资前后值掩码() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            stubHappyPath(doc);

            service.effect(DOC_ID);

            // 留痕 4 条：empStatus/formalDate/levelId/salary，salary 前后值必须写入侧掩码
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, org.mockito.Mockito.times(4)).append(logs.capture());
            List<HrChangeLogCmd> all = logs.getAllValues();
            assertEquals("empStatus", all.get(0).getField());
            assertEquals("probation", all.get(0).getBefore());
            assertEquals("regular", all.get(0).getAfter());
            assertEquals("formalDate", all.get(1).getField());
            assertEquals("2026-04-01", all.get(1).getAfter());
            assertEquals("levelId", all.get(2).getField());
            assertEquals("11", all.get(2).getBefore());
            assertEquals("12", all.get(2).getAfter());
            assertEquals("salary", all.get(3).getField());
            assertEquals("****", all.get(3).getBefore(), "薪资前值写入侧掩码（R49）");
            assertEquals("****", all.get(3).getAfter(), "薪资后值写入侧掩码（R49）");

            // 职级/调薪/主数据
            verify(extensionRepository).updateJobLevel(USER, 12L, OPERATOR);
            ArgumentCaptor<HrSalaryHistory> salary = ArgumentCaptor.forClass(HrSalaryHistory.class);
            verify(salaryHistoryRepository).append(salary.capture());
            assertEquals(new BigDecimal("15000"), salary.getValue().getSalary());
            assertEquals(REGULAR_DATE, salary.getValue().getEffectDate());
            assertEquals(OPERATOR, salary.getValue().getCreateBy());

            ArgumentCaptor<SysUserBo> bo = ArgumentCaptor.forClass(SysUserBo.class);
            verify(sysUserService).updateUser(bo.capture());
            assertEquals(USER, bo.getValue().getUserId());
            assertEquals(java.sql.Date.valueOf(REGULAR_DATE), bo.getValue().getFormalDate());
            assertNull(bo.getValue().getDeptId(), "转正不携带部门，NOT_NULL 策略不碰其余列");
            assertNull(bo.getValue().getPostIds(), "不携带岗位，不清关联");

            // 回写
            assertEquals("effected", doc.getApprovalStatus());
            assertEquals(REGULAR_DATE, doc.getRegularDate());
            assertEquals(OPERATOR, doc.getUpdateBy());
        }
    }

    @Test
    void 生效_regularDate为空_兜底今天并回填单据() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            doc.setRegularDate(null);
            stubHappyPath(doc);

            service.effect(DOC_ID);

            assertEquals(LocalDate.now(), doc.getRegularDate(), "空值兜底今天（前端 regularDate || today）");
        }
    }

    @Test
    void 生效_职级未变且不调薪_只写状态与日期留痕() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            doc.setNewLevelId(11L); // 与现职级相同
            doc.setNewSalary(BigDecimal.ZERO); // 0 不调薪
            stubHappyPath(doc);

            service.effect(DOC_ID);

            verify(extensionRepository, never()).updateJobLevel(anyLong(), anyLong(), anyString());
            verify(extensionRepository, never()).insertHireInfo(anyLong(), any(), any(), any(), any(), anyString());
            verify(salaryHistoryRepository, never()).append(any());
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, org.mockito.Mockito.times(2)).append(logs.capture());
            assertEquals("empStatus", logs.getAllValues().get(0).getField());
            assertEquals("formalDate", logs.getAllValues().get(1).getField());
        }
    }

    @Test
    void 生效_存量用户无扩展行_updateJobLevel零行_回退建档() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            stubHappyPath(doc);
            when(extensionRepository.updateJobLevel(USER, 12L, OPERATOR)).thenReturn(0);

            service.effect(DOC_ID);

            verify(extensionRepository).insertHireInfo(USER, 12L, null, null, null, OPERATOR);
        }
    }

    @Test
    void 非试用期_已regular或left_拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            when(regularizationRepository.selectById(DOC_ID)).thenReturn(doc);
            HrEmployeeView regular = probationEmp();
            regular.setEmpStatus("regular");
            when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(regular);

            assertEquals("仅试用期员工可转正",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            verifyNoInteractions(extensionRepository, salaryHistoryRepository, changeLogService);
            verify(sysUserService, never()).updateUser(any());
            verify(regularizationRepository, never()).updateById(any());
        }
    }

    @Test
    void 幂等_已effected二次生效_零写入() {
        HrRegularization doc = approvedDoc();
        doc.setApprovalStatus("effected");
        when(regularizationRepository.selectById(DOC_ID)).thenReturn(doc);

        service.effect(DOC_ID);

        verify(regularizationRepository, never()).updateById(any());
        verifyNoInteractions(projectionRepository, extensionRepository, salaryHistoryRepository,
                changeLogService, sysUserService);
    }

    @Test
    void 状态门_非approved_拒绝() {
        HrRegularization doc = approvedDoc();
        doc.setApprovalStatus("pending");
        when(regularizationRepository.selectById(DOC_ID)).thenReturn(doc);
        assertEquals("仅已审批通过的转正单可生效",
                assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        verifyNoInteractions(sysUserService, changeLogService);
    }

    @Test
    void 主数据更新失败或回写0行_中文拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            stubHappyPath(doc);
            when(sysUserService.updateUser(any(SysUserBo.class))).thenReturn(0);
            assertEquals("转正生效失败：更新转正日期未成功",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization doc = approvedDoc();
            stubHappyPath(doc);
            when(regularizationRepository.updateById(doc)).thenReturn(0);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
    }
}