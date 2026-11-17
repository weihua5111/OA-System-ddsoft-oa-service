package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.impl.AnnualSettleServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B1-T6 离职年假结算单测（覆盖清单 #15 settleAnnualOnLeave）。
 * 对拍真源 attendance-effects.ts settleAnnualOnLeave L658。钉住：settle 流水 amount=折算应折薪天数
 * （非 quota−used 差额，P2 薪酬消费口径）、quota→used 关账、已有 settle 流水幂等跳过、
 * 在途冻结跳过、无账本返回 0、日期非法返回 0 不阻断离职主流程、非年假类型不消费。
 * B0 OffboardingEffect 接线 verify 由既有 OffboardingEffectServiceImplTest
 * （生效_停账号…用例 verify annualSettleService.settleAnnualOnLeave(USER,"2026-05-31",DOC)）钉住。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class AnnualSettleServiceImplTest {

    private static final Long USER = 777L;
    private static final Long TYPE = 21L;
    private static final Long BALANCE = 51L;
    private static final String OPERATOR = "9001";
    /** 2026-07-02 = 第 183 天：quota10 折算 5.0136 → 0.5 步长向下 5 天 */
    private static final String LAST_DAY = "2026-07-02";

    @Mock
    private HrLeaveTypeRepository leaveTypeRepository;
    @Mock
    private HrLeaveBalanceRepository leaveBalanceRepository;
    @Mock
    private HrLeaveBalanceLogRepository leaveBalanceLogRepository;

    @InjectMocks
    private AnnualSettleServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrLeaveType type(Long id, boolean annual) {
        HrLeaveType type = new HrLeaveType();
        type.setId(id);
        type.setName(annual ? "年假" : "事假");
        type.setAnnualQuota(annual);
        return type;
    }

    private HrLeaveBalance balance(double quota, double used, double frozen) {
        HrLeaveBalance b = new HrLeaveBalance();
        b.setId(BALANCE);
        b.setUserId(USER);
        b.setLeaveTypeId(TYPE);
        b.setYear(2026);
        b.setQuota(BigDecimal.valueOf(quota));
        b.setUsed(BigDecimal.valueOf(used));
        b.setFrozen(BigDecimal.valueOf(frozen));
        b.setRevision(0);
        return b;
    }

    private void stubTypes(HrLeaveType... types) {
        lenient().when(leaveTypeRepository.selectPage(eq(1), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(types), types.length, 1, 500));
    }

    private void stubHasSettle(boolean exists) {
        lenient().when(leaveBalanceLogRepository.selectPage(eq(1), eq(1), any(HrLeaveBalanceLog.class)))
                .thenReturn(exists
                        ? PageResult.of(List.of(new HrLeaveBalanceLog()), 1, 1, 1)
                        : PageResult.empty(1, 1));
    }

    @Test
    void 结算_amount为折算天数非差额_quota收敛为used关账() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(TYPE, true));
            stubHasSettle(false);
            HrLeaveBalance b = balance(10, 2, 0);
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(b);
            when(leaveBalanceRepository.updateById(b)).thenReturn(1);

            double total = service.settleAnnualOnLeave(USER, LAST_DAY, "8804");

            // settleAnnual(10,2,第183天)=5−2=3（若误取 quota−used 差额会得 8，本断言区分）
            assertEquals(3.0, total);
            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository).append(lc.capture());
            assertEquals("settle", lc.getValue().getKind());
            assertEquals(3.0, lc.getValue().getAmount().doubleValue(), "amount=折算应折薪天数（P2 薪酬消费）");
            assertEquals(BALANCE, lc.getValue().getBalanceId());
            assertEquals("8804", lc.getValue().getSourceDoc());
            assertEquals(OPERATOR, lc.getValue().getCreateBy());
            assertEquals(2.0, b.getQuota().doubleValue(), "quota→used 关闭账本，剩余额度归零");
            assertEquals(2.0, b.getUsed().doubleValue(), "used 不动");
            verify(leaveBalanceRepository).updateById(b);
        }
    }

    @Test
    void 结算_已有settle流水_幂等跳过不叠加() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(TYPE, true));
            stubHasSettle(true);
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(balance(10, 2, 0));

            assertEquals(0.0, service.settleAnnualOnLeave(USER, LAST_DAY, "8804"));
            verify(leaveBalanceLogRepository, never()).append(any());
            verify(leaveBalanceRepository, never()).updateById(any());
        }
    }

    @Test
    void 结算_在途冻结_跳过由手动结算兜底() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(TYPE, true));
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(balance(10, 2, 0.5));

            assertEquals(0.0, service.settleAnnualOnLeave(USER, LAST_DAY, "8804"));
            verify(leaveBalanceLogRepository, never()).append(any());
            verify(leaveBalanceRepository, never()).updateById(any());
        }
    }

    @Test
    void 结算_无账本_返回0不抛错() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(TYPE, true));
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(null);

            assertEquals(0.0, service.settleAnnualOnLeave(USER, LAST_DAY, "8804"));
            verify(leaveBalanceLogRepository, never()).append(any());
        }
    }

    @Test
    void 结算_非年假类型_不消费账本() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(23L, false));

            assertEquals(0.0, service.settleAnnualOnLeave(USER, LAST_DAY, "8804"));
            verifyNoInteractions(leaveBalanceRepository, leaveBalanceLogRepository);
        }
    }

    @Test
    void 结算_日期非法或入参空_返回0不阻断离职主流程() {
        assertEquals(0.0, service.settleAnnualOnLeave(USER, "2026/07/02", "8804"));
        assertEquals(0.0, service.settleAnnualOnLeave(USER, null, "8804"));
        assertEquals(0.0, service.settleAnnualOnLeave(null, LAST_DAY, "8804"));
        verifyNoInteractions(leaveTypeRepository, leaveBalanceRepository, leaveBalanceLogRepository);
    }

    @Test
    void 结算_已用超折算_钳0不倒扣仍关账() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(TYPE, true));
            stubHasSettle(false);
            HrLeaveBalance b = balance(10, 8, 0);
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(b);
            when(leaveBalanceRepository.updateById(b)).thenReturn(1);

            assertEquals(0.0, service.settleAnnualOnLeave(USER, LAST_DAY, "8804"));

            ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
            verify(leaveBalanceLogRepository).append(lc.capture());
            assertEquals(0.0, lc.getValue().getAmount().doubleValue(), "《实施办法》§12 不再扣回，amount 钳 0 非负数");
            assertEquals(8.0, b.getQuota().doubleValue(), "quota→used 关账照常");
        }
    }

    @Test
    void 结算_乐观锁冲突0行_中文拒绝整体回滚() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubTypes(type(TYPE, true));
            stubHasSettle(false);
            HrLeaveBalance b = balance(10, 2, 0);
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(b);
            when(leaveBalanceRepository.updateById(b)).thenReturn(0);

            assertEquals("数据已被其他会话修改，请刷新后重试",
                    assertThrows(ServiceException.class,
                            () -> service.settleAnnualOnLeave(USER, LAST_DAY, "8804")).getMessage());
        }
    }
}