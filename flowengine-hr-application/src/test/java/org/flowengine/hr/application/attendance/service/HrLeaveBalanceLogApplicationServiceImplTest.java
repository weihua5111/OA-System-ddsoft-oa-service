package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceLogCmd;
import org.flowengine.hr.application.attendance.service.impl.HrLeaveBalanceLogApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B1-T6 Nit-B 承接——账本流水 create 金额门单测。
 * 钉住：先 setScale(2,HALF_UP) 再判正——0.001 亚分位入参舍入后为 0.00 必须拒绝
 * （旧序先判正后舍入会以 0.00 落库破坏「amount 恒正」不变量，本用例区分新旧序）；
 * 正常金额两位小数落库；kind 白名单；只 append 不动余额（裁决红线：通用 CRUD 无副作用）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrLeaveBalanceLogApplicationServiceImplTest {

    private static final Long BALANCE = 51L;

    @Mock
    private HrLeaveBalanceLogRepository leaveBalanceLogRepository;
    @Mock
    private HrLeaveBalanceRepository leaveBalanceRepository;

    @InjectMocks
    private HrLeaveBalanceLogApplicationServiceImpl service;

    private HrLeaveBalanceLogCmd cmd(String kind, String amount) {
        HrLeaveBalanceLogCmd cmd = new HrLeaveBalanceLogCmd();
        cmd.setBalanceId(BALANCE);
        cmd.setKind(kind);
        cmd.setAmount(amount == null ? null : new BigDecimal(amount));
        return cmd;
    }

    private void stubBalanceExists() {
        lenient().when(leaveBalanceRepository.selectById(BALANCE)).thenReturn(new HrLeaveBalance());
    }

    @Test
    void 创建_亚分位0001_舍入后为0拒绝_防000落库破坏恒正() {
        stubBalanceExists();
        assertEquals("发生额必须大于 0（方向由账目类型表达）",
                assertThrows(ServiceException.class, () -> service.create(cmd("grant", "0.001"))).getMessage());
        verify(leaveBalanceLogRepository, never()).append(any());
    }

    @Test
    void 创建_正常金额_HALF_UP两位小数落库() {
        stubBalanceExists();
        when(leaveBalanceLogRepository.append(any())).thenReturn(71L);

        Long id = service.create(cmd("deduct", "1.005"));

        assertEquals(71L, id);
        ArgumentCaptor<HrLeaveBalanceLog> lc = ArgumentCaptor.forClass(HrLeaveBalanceLog.class);
        verify(leaveBalanceLogRepository).append(lc.capture());
        assertEquals(new BigDecimal("1.01"), lc.getValue().getAmount(), "1.005 → 1.01（HALF_UP scale2）");
        assertEquals("deduct", lc.getValue().getKind());
        assertEquals(BALANCE, lc.getValue().getBalanceId());
        // 裁决红线：直增流水只 append 账本，不动余额（成对写责任归调用方/专用端点）
        verify(leaveBalanceRepository, never()).updateById(any());
    }

    @Test
    void 创建_负数或0或空金额_拒绝() {
        stubBalanceExists();
        for (String bad : new String[]{"-1", "0", null}) {
            assertEquals("发生额必须大于 0（方向由账目类型表达）",
                    assertThrows(ServiceException.class, () -> service.create(cmd("grant", bad))).getMessage());
        }
        verify(leaveBalanceLogRepository, never()).append(any());
    }

    @Test
    void 创建_kind非白名单_拒绝() {
        stubBalanceExists();
        assertEquals("账目类型非法，应为 grant/deduct/freeze/unfreeze/settle",
                assertThrows(ServiceException.class, () -> service.create(cmd("refund", "1"))).getMessage());
        verify(leaveBalanceLogRepository, never()).append(any());
    }

    @Test
    void 创建_余额不存在_拒绝() {
        when(leaveBalanceRepository.selectById(BALANCE)).thenReturn(null);
        assertEquals("假期余额不存在或已删除",
                assertThrows(ServiceException.class, () -> service.create(cmd("grant", "1"))).getMessage());
        verify(leaveBalanceLogRepository, never()).append(any());
    }
}