package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.cmd.HrSocialEnrollmentCmd;
import org.flowengine.hr.application.payroll.service.impl.HrSocialEnrollmentApplicationServiceImpl;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T3 参保登记服务单测。
 * 钉住：应用层幂等（同员工在缴查重，用户级——异方案在缴也拒，前端 resolveEnroll 口径；停缴后可重新登记）；
 * 基数 socialBaseClamp 钳制落库（TC-PAY-03 U8/U9）；新登记 endMonth 恒 ''（在缴）原样存取不转 null；
 * 停缴月不得早于起缴月；月份有效年月门；基数调整重钳制；listActiveByUserId 在缴过滤。
 * 20261117-chenweihua 修复轮 R1：停缴→在缴恢复查重（另有在缴拒/无其他在缴放行/本就在缴幂等不查重）。
 * 20261117-chenweihua B2-T6（复审 Nit-1）：排除自身子句变异保护——并发已恢复自身在缴场景放行。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSocialEnrollmentApplicationServiceImplTest {

    private static final Long USER = 1L;
    private static final Long SCHEME = 91L;
    private static final Long ENROLLMENT = 500L;

    @Mock
    private HrSocialEnrollmentRepository socialEnrollmentRepository;
    @Mock
    private HrSocialSchemeRepository socialSchemeRepository;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks
    private HrSocialEnrollmentApplicationServiceImpl service;

    private HrSocialScheme scheme() {
        HrSocialScheme scheme = new HrSocialScheme();
        scheme.setId(SCHEME);
        scheme.setBaseMin(new BigDecimal("6821"));
        scheme.setBaseMax(new BigDecimal("35283"));
        return scheme;
    }

    private HrSocialEnrollmentCmd cmd(String base, String startMonth) {
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setUserId(USER);
        cmd.setSchemeId(SCHEME);
        cmd.setBase(base == null ? null : new BigDecimal(base));
        cmd.setStartMonth(startMonth);
        return cmd;
    }

    private HrSocialEnrollment enrollment(Long id, Long schemeId, String endMonth) {
        HrSocialEnrollment e = new HrSocialEnrollment();
        e.setId(id);
        e.setUserId(USER);
        e.setSchemeId(schemeId);
        e.setBase(new BigDecimal("10000"));
        e.setStartMonth("2026-01");
        e.setEndMonth(endMonth);
        e.setRevision(2);
        return e;
    }

    private void stubCreateDeps() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setEmpStatus("regular");
        lenient().when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp);
        lenient().when(socialSchemeRepository.selectById(SCHEME)).thenReturn(scheme());
    }

    @Test
    void 参保_异方案在缴_用户级幂等仍拒() {
        stubCreateDeps();
        // 在缴记录 schemeId=92 ≠ 本次 91：前端用户级在缴唯一（蕴含需求说明同 user+scheme 查重）
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of(enrollment(400L, 92L, "")));
        assertEquals("该员工已有在缴参保记录，请先停缴",
                assertThrows(ServiceException.class, () -> service.create(cmd("10000", "2026-03"))).getMessage());
    }

    @Test
    void 参保_历史已停缴_可重新登记() {
        stubCreateDeps();
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of(enrollment(400L, 92L, "2026-02")));
        when(socialEnrollmentRepository.insert(any())).thenReturn(ENROLLMENT);

        assertEquals(ENROLLMENT, service.create(cmd("10000", "2026-03")));
    }

    @Test
    void 参保_U8低于下限_钳位落库_endMonth恒空串() {
        stubCreateDeps();
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of());
        when(socialEnrollmentRepository.insert(any())).thenReturn(ENROLLMENT);
        HrSocialEnrollmentCmd cmd = cmd("5000", "2026-03");
        cmd.setEndMonth("2026-05");

        service.create(cmd);

        ArgumentCaptor<HrSocialEnrollment> ec = ArgumentCaptor.forClass(HrSocialEnrollment.class);
        verify(socialEnrollmentRepository).insert(ec.capture());
        assertEquals(new BigDecimal("6821.00"), ec.getValue().getBase(), "低于下限按下限钳位 round2");
        assertEquals("", ec.getValue().getEndMonth(), "新登记恒在缴，cmd 停缴月不消费");
    }

    @Test
    void 参保_U9高于上限_钳位落库() {
        stubCreateDeps();
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of());
        when(socialEnrollmentRepository.insert(any())).thenReturn(ENROLLMENT);

        service.create(cmd("40000", "2026-03"));

        ArgumentCaptor<HrSocialEnrollment> ec = ArgumentCaptor.forClass(HrSocialEnrollment.class);
        verify(socialEnrollmentRepository).insert(ec.capture());
        assertEquals(new BigDecimal("35283.00"), ec.getValue().getBase());
    }

    @Test
    void 参保_非法月份_拒绝() {
        stubCreateDeps();
        assertEquals("月份须为有效年月（YYYY-MM）",
                assertThrows(ServiceException.class, () -> service.create(cmd("10000", "2026-13"))).getMessage());
    }

    @Test
    void 参保_null基数_拒绝() {
        stubCreateDeps();
        assertEquals("基数须为有效数字",
                assertThrows(ServiceException.class, () -> service.create(cmd(null, "2026-03"))).getMessage());
    }

    @Test
    void 停缴_早于起缴月_拒绝() {
        when(socialEnrollmentRepository.selectById(ENROLLMENT)).thenReturn(enrollment(ENROLLMENT, SCHEME, ""));
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setId(ENROLLMENT);
        cmd.setRevision(2);
        cmd.setEndMonth("2025-12");
        assertEquals("停缴月不得早于起缴月",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void 恢复在缴_无其他在缴_endMonth空串原样落库不转null() {
        // 20261117-chenweihua 修复轮 R1：原「停缴_endMonth空串」用例按新口径修正——
        // 已停缴记录置 '' 即恢复在缴，须过用户级在缴查重（排除自身）；无其他在缴则放行原样落库
        when(socialEnrollmentRepository.selectById(ENROLLMENT)).thenReturn(enrollment(ENROLLMENT, SCHEME, "2026-02"));
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(
                List.of(enrollment(ENROLLMENT, SCHEME, "2026-02"), enrollment(401L, 92L, "2026-03")));
        when(socialEnrollmentRepository.updateById(any())).thenReturn(1);
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setId(ENROLLMENT);
        cmd.setRevision(2);
        cmd.setEndMonth("");

        service.update(cmd);

        ArgumentCaptor<HrSocialEnrollment> ec = ArgumentCaptor.forClass(HrSocialEnrollment.class);
        verify(socialEnrollmentRepository).updateById(ec.capture());
        assertEquals("", ec.getValue().getEndMonth());
    }

    @Test
    void 恢复在缴_另有在缴_拒绝防双扣() {
        // 20261117-chenweihua 修复轮 R1（Important-1）：已停缴记录恢复在缴时另有在缴（异方案也算）
        // 必须拒绝且不落库，否则双在缴击穿唯一→T5 社保双扣
        when(socialEnrollmentRepository.selectById(ENROLLMENT)).thenReturn(enrollment(ENROLLMENT, SCHEME, "2026-02"));
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of(enrollment(400L, 92L, "")));
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setId(ENROLLMENT);
        cmd.setRevision(2);
        cmd.setEndMonth("");

        assertEquals("该员工已有在缴参保记录，不可恢复",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        verify(socialEnrollmentRepository, never()).updateById(any());
    }

    @Test
    void 恢复在缴_并发已恢复自身在缴_排除自身子句放行() {
        // 20261117-chenweihua B2-T6（复审 Nit-1 变异保护）：selectById 返停缴态、selectByUserId 返自身
        // endMonth=''（模拟并发窗口内本记录已被恢复在缴）——在缴名单唯一命中是自身，须排除放行；
        // 删掉 anyMatch 的 !exist.getId().equals(e.getId()) 子句会把自身误判他人→本用例必红
        when(socialEnrollmentRepository.selectById(ENROLLMENT)).thenReturn(enrollment(ENROLLMENT, SCHEME, "2026-02"));
        when(socialEnrollmentRepository.selectByUserId(USER)).thenReturn(List.of(enrollment(ENROLLMENT, SCHEME, "")));
        when(socialEnrollmentRepository.updateById(any())).thenReturn(1);
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setId(ENROLLMENT);
        cmd.setRevision(2);
        cmd.setEndMonth("");

        service.update(cmd);

        ArgumentCaptor<HrSocialEnrollment> ec = ArgumentCaptor.forClass(HrSocialEnrollment.class);
        verify(socialEnrollmentRepository).updateById(ec.capture());
        assertEquals("", ec.getValue().getEndMonth(), "自身在缴不算他人，恢复放行原样落库");
    }

    @Test
    void 在缴记录_endMonth空串_幂等落库不查重() {
        // 20261117-chenweihua 修复轮 R1：本就在缴（''）置 '' 为幂等 no-op，不触发恢复查重
        when(socialEnrollmentRepository.selectById(ENROLLMENT)).thenReturn(enrollment(ENROLLMENT, SCHEME, ""));
        when(socialEnrollmentRepository.updateById(any())).thenReturn(1);
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setId(ENROLLMENT);
        cmd.setRevision(2);
        cmd.setEndMonth("");

        service.update(cmd);

        verify(socialEnrollmentRepository, never()).selectByUserId(any());
    }

    @Test
    void 基数调整_重钳制落库() {
        when(socialEnrollmentRepository.selectById(ENROLLMENT)).thenReturn(enrollment(ENROLLMENT, SCHEME, ""));
        when(socialSchemeRepository.selectById(SCHEME)).thenReturn(scheme());
        when(socialEnrollmentRepository.updateById(any())).thenReturn(1);
        HrSocialEnrollmentCmd cmd = new HrSocialEnrollmentCmd();
        cmd.setId(ENROLLMENT);
        cmd.setRevision(2);
        cmd.setBase(new BigDecimal("5000"));

        service.update(cmd);

        ArgumentCaptor<HrSocialEnrollment> ec = ArgumentCaptor.forClass(HrSocialEnrollment.class);
        verify(socialEnrollmentRepository).updateById(ec.capture());
        assertEquals(new BigDecimal("6821.00"), ec.getValue().getBase());
        assertEquals(USER, ec.getValue().getUserId(), "userId 不可迁移");
        assertEquals("2026-01", ec.getValue().getStartMonth(), "startMonth 不可迁移");
    }

    @Test
    void 在缴名单_过滤停缴记录() {
        when(socialEnrollmentRepository.selectByUserId(USER))
                .thenReturn(List.of(enrollment(400L, SCHEME, ""), enrollment(401L, 92L, "2026-02")));
        List<HrSocialEnrollment> active = service.listActiveByUserId(USER);
        assertEquals(1, active.size());
        assertEquals(400L, active.get(0).getId());
    }
}
