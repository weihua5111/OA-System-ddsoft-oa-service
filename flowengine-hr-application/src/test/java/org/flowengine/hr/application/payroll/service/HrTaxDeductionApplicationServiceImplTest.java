package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.cmd.HrTaxDeductionCmd;
import org.flowengine.hr.application.payroll.service.impl.HrTaxDeductionApplicationServiceImpl;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.hr.domain.payroll.repository.HrTaxDeductionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T3 专项附加扣除服务单测。
 * 钉住：kind 7 类中文枚举白名单；月度扣除额 round2 后判正（0.001 亚分位拒绝，B1-T6 Nit-B 先例）；
 * 同员工同类同年唯一（编辑排除自身）；新增 reviewed 恒 false；编辑变更口径重置 reviewed 待重审；
 * 仅改 reviewed 的审核 toggle 不触发重置；年度 1970~2100 门。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrTaxDeductionApplicationServiceImplTest {

    private static final Long USER = 1L;
    private static final Long DEDUCTION = 70L;
    private static final String KIND = "子女教育";

    @Mock
    private HrTaxDeductionRepository taxDeductionRepository;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks
    private HrTaxDeductionApplicationServiceImpl service;

    private HrTaxDeductionCmd cmd(String kind, String amount, Integer year) {
        HrTaxDeductionCmd cmd = new HrTaxDeductionCmd();
        cmd.setUserId(USER);
        cmd.setKind(kind);
        cmd.setMonthlyAmount(amount == null ? null : new BigDecimal(amount));
        cmd.setYear(year);
        return cmd;
    }

    private HrTaxDeduction exist(boolean reviewed) {
        HrTaxDeduction d = new HrTaxDeduction();
        d.setId(DEDUCTION);
        d.setUserId(USER);
        d.setKind(KIND);
        d.setMonthlyAmount(new BigDecimal("2000.00"));
        d.setYear(2026);
        d.setReviewed(reviewed);
        d.setRevision(1);
        return d;
    }

    private void stubActiveEmployee() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setEmpStatus("probation");
        lenient().when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp);
    }

    @Test
    void 申报_类别不在白名单_拒绝() {
        stubActiveEmployee();
        assertEquals("扣除类别不合法",
                assertThrows(ServiceException.class, () -> service.create(cmd("其他扣除", "2000", 2026))).getMessage());
    }

    @Test
    void 申报_七类白名单_逐字通过() {
        stubActiveEmployee();
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of());
        when(taxDeductionRepository.insert(any())).thenReturn(DEDUCTION);
        for (String kind : List.of("子女教育", "继续教育", "大病医疗", "住房贷款利息", "住房租金", "赡养老人", "3岁以下婴幼儿照护")) {
            assertEquals(DEDUCTION, service.create(cmd(kind, "2000", 2026)));
        }
    }

    @Test
    void 申报_亚分位0001_舍入后为0拒绝() {
        stubActiveEmployee();
        assertEquals("月度扣除额须为大于 0 的有效数字",
                assertThrows(ServiceException.class, () -> service.create(cmd(KIND, "0.001", 2026))).getMessage());
    }

    @Test
    void 申报_同类同年重复_拒绝() {
        stubActiveEmployee();
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(exist(false)));
        assertEquals("该员工该年度已有同类申报",
                assertThrows(ServiceException.class, () -> service.create(cmd(KIND, "2000", 2026))).getMessage());
    }

    @Test
    void 申报_reviewed恒false_cmd携带true不消费() {
        stubActiveEmployee();
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of());
        when(taxDeductionRepository.insert(any())).thenReturn(DEDUCTION);
        HrTaxDeductionCmd cmd = cmd(KIND, "2000", 2026);
        cmd.setReviewed(Boolean.TRUE);

        service.create(cmd);

        ArgumentCaptor<HrTaxDeduction> dc = ArgumentCaptor.forClass(HrTaxDeduction.class);
        verify(taxDeductionRepository).insert(dc.capture());
        assertEquals(Boolean.FALSE, dc.getValue().getReviewed());
        assertEquals(new BigDecimal("2000.00"), dc.getValue().getMonthlyAmount());
    }

    @Test
    void 申报_年度越界_拒绝() {
        stubActiveEmployee();
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> service.create(cmd(KIND, "2000", 1800))).getMessage());
    }

    @Test
    void 编辑_改额_重置reviewed待重审() {
        when(taxDeductionRepository.selectById(DEDUCTION)).thenReturn(exist(true));
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(exist(true)));
        when(taxDeductionRepository.updateById(any())).thenReturn(1);
        HrTaxDeductionCmd cmd = cmd(null, "3000", null);
        cmd.setId(DEDUCTION);
        cmd.setRevision(1);

        service.update(cmd);

        ArgumentCaptor<HrTaxDeduction> dc = ArgumentCaptor.forClass(HrTaxDeduction.class);
        verify(taxDeductionRepository).updateById(dc.capture());
        assertEquals(Boolean.FALSE, dc.getValue().getReviewed(), "改额不重审会静默放行变更金额");
        assertEquals(new BigDecimal("3000.00"), dc.getValue().getMonthlyAmount());
    }

    @Test
    void 编辑_仅审核toggle_不触发重置() {
        when(taxDeductionRepository.selectById(DEDUCTION)).thenReturn(exist(false));
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(exist(false)));
        when(taxDeductionRepository.updateById(any())).thenReturn(1);
        HrTaxDeductionCmd cmd = new HrTaxDeductionCmd();
        cmd.setId(DEDUCTION);
        cmd.setRevision(1);
        cmd.setReviewed(Boolean.TRUE);

        service.update(cmd);

        ArgumentCaptor<HrTaxDeduction> dc = ArgumentCaptor.forClass(HrTaxDeduction.class);
        verify(taxDeductionRepository).updateById(dc.capture());
        assertEquals(Boolean.TRUE, dc.getValue().getReviewed(), "审核路径口径未变不重置");
    }

    @Test
    void 编辑_同值申报口径携带reviewed_不重置() {
        when(taxDeductionRepository.selectById(DEDUCTION)).thenReturn(exist(false));
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(exist(false)));
        when(taxDeductionRepository.updateById(any())).thenReturn(1);
        // toggleReviewed 前端送全行：kind/amount/year 同值 + reviewed 翻转
        HrTaxDeductionCmd cmd = cmd(KIND, "2000", 2026);
        cmd.setId(DEDUCTION);
        cmd.setRevision(1);
        cmd.setReviewed(Boolean.TRUE);

        service.update(cmd);

        ArgumentCaptor<HrTaxDeduction> dc = ArgumentCaptor.forClass(HrTaxDeduction.class);
        verify(taxDeductionRepository).updateById(dc.capture());
        assertEquals(Boolean.TRUE, dc.getValue().getReviewed());
    }

    @Test
    void 编辑_同类同年查重排除自身() {
        when(taxDeductionRepository.selectById(DEDUCTION)).thenReturn(exist(true));
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(exist(true)));
        when(taxDeductionRepository.updateById(any())).thenReturn(1);
        HrTaxDeductionCmd cmd = cmd(KIND, "2000", 2026);
        cmd.setId(DEDUCTION);
        cmd.setRevision(1);

        service.update(cmd);

        verify(taxDeductionRepository).updateById(any());
    }

    @Test
    void 编辑_revision冲突_中文文案() {
        when(taxDeductionRepository.selectById(DEDUCTION)).thenReturn(exist(false));
        when(taxDeductionRepository.selectByUserId(USER)).thenReturn(List.of(exist(false)));
        when(taxDeductionRepository.updateById(any())).thenReturn(0);
        HrTaxDeductionCmd cmd = new HrTaxDeductionCmd();
        cmd.setId(DEDUCTION);
        cmd.setRevision(1);
        cmd.setReviewed(Boolean.TRUE);

        assertEquals("数据已被其他会话修改，请刷新后重试",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }
}
