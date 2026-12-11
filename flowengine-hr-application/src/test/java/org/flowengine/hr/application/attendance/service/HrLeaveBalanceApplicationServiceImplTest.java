package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceCmd;
import org.flowengine.hr.application.attendance.service.impl.HrLeaveBalanceApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 假期余额纯规则行为锁定（充血搬迁前置安全网）。
 * 钉住发放三元组必填顺序、年度 1970~2100 边界、重复发放文案、天数缺省 0.00 与
 * scale2 HALF_UP、负数拒绝文案；update 归属三元组不可迁移、null 不改、revision 回退。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrLeaveBalanceApplicationServiceImplTest {

    private static final Long BALANCE = 900L;
    private static final Long USER = 1L;
    private static final Long TYPE = 2L;
    private static final String OPERATOR = "9001";
    private static final String DUPLICATE_MSG = "该员工该年度已发放此假期类型，禁止重复发放";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrLeaveBalanceRepository leaveBalanceRepository;

    @InjectMocks
    private HrLeaveBalanceApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrLeaveBalanceCmd createCmd() {
        HrLeaveBalanceCmd cmd = new HrLeaveBalanceCmd();
        cmd.setUserId(USER);
        cmd.setLeaveTypeId(TYPE);
        cmd.setYear(2026);
        return cmd;
    }

    private HrLeaveBalance exist() {
        HrLeaveBalance exist = new HrLeaveBalance();
        exist.setId(BALANCE);
        exist.setUserId(USER);
        exist.setLeaveTypeId(TYPE);
        exist.setYear(2026);
        exist.setQuota(new BigDecimal("5.00"));
        exist.setUsed(new BigDecimal("1.00"));
        exist.setFrozen(new BigDecimal("0.50"));
        exist.setRemark("旧备注");
        exist.setRevision(3);
        return exist;
    }

    // ===== create 校验顺序与文案 =====

    @Test
    void create_空cmd_中文拒绝() {
        assertEquals("假期余额信息不能为空",
                assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
    }

    @Test
    void create_三元组必填_按员工类型年度顺序() {
        HrLeaveBalanceCmd cmd = createCmd();
        cmd.setUserId(null);
        cmd.setLeaveTypeId(null);
        cmd.setYear(null);
        assertEquals("请选择员工",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrLeaveBalanceCmd cmd2 = createCmd();
        cmd2.setLeaveTypeId(null);
        cmd2.setYear(null);
        assertEquals("请选择假期类型",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
        HrLeaveBalanceCmd cmd3 = createCmd();
        cmd3.setYear(null);
        assertEquals("请填写额度年度",
                assertThrows(ServiceException.class, () -> service.create(cmd3)).getMessage());
    }

    @Test
    void create_年度越界_拒绝_边界1970与2100放行() {
        HrLeaveBalanceCmd cmd = createCmd();
        cmd.setYear(1969);
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrLeaveBalanceCmd cmd2 = createCmd();
        cmd2.setYear(2101);
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(leaveBalanceRepository.selectByUserTypeYear(any(), any(), any())).thenReturn(null);
            when(leaveBalanceRepository.insert(any())).thenReturn(BALANCE);
            HrLeaveBalanceCmd ok1970 = createCmd();
            ok1970.setYear(1970);
            service.create(ok1970);
            HrLeaveBalanceCmd ok2100 = createCmd();
            ok2100.setYear(2100);
            service.create(ok2100);
        }
    }

    @Test
    void create_重复发放_拒绝() {
        when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(exist());
        assertEquals(DUPLICATE_MSG,
                assertThrows(ServiceException.class, () -> service.create(createCmd())).getMessage());
    }

    @Test
    void create_天数负数_按字段文案拒绝() {
        when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(null);
        HrLeaveBalanceCmd cmd = createCmd();
        cmd.setQuota(new BigDecimal("-1"));
        assertEquals("年度额度不能为负数",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrLeaveBalanceCmd cmd2 = createCmd();
        cmd2.setUsed(new BigDecimal("-1"));
        assertEquals("已使用不能为负数",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
        HrLeaveBalanceCmd cmd3 = createCmd();
        cmd3.setFrozen(new BigDecimal("-1"));
        assertEquals("冻结不能为负数",
                assertThrows(ServiceException.class, () -> service.create(cmd3)).getMessage());
    }

    @Test
    void create_缺省0落库_scale2_HALF_UP审计齐() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(null);
            when(leaveBalanceRepository.insert(any())).thenReturn(BALANCE);

            assertEquals(BALANCE, service.create(createCmd()));

            ArgumentCaptor<HrLeaveBalance> captor = ArgumentCaptor.forClass(HrLeaveBalance.class);
            verify(leaveBalanceRepository).insert(captor.capture());
            HrLeaveBalance saved = captor.getValue();
            assertEquals(new BigDecimal("0.00"), saved.getQuota(), "缺省 0 且 scale2");
            assertEquals(new BigDecimal("0.00"), saved.getUsed());
            assertEquals(new BigDecimal("0.00"), saved.getFrozen());
            assertEquals(USER, saved.getUserId());
            assertEquals(TYPE, saved.getLeaveTypeId());
            assertEquals(2026, saved.getYear());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getRevision());
            assertEquals(OPERATOR, saved.getCreateBy());
            assertEquals(OPERATOR, saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertEquals(saved.getCreateTime(), saved.getUpdateTime());
        }
    }

    @Test
    void create_显式天数_scale2_HALF_UP() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(leaveBalanceRepository.selectByUserTypeYear(USER, TYPE, 2026)).thenReturn(null);
            when(leaveBalanceRepository.insert(any())).thenReturn(BALANCE);
            HrLeaveBalanceCmd cmd = createCmd();
            cmd.setQuota(new BigDecimal("1.005"));
            cmd.setUsed(new BigDecimal("2"));

            service.create(cmd);

            ArgumentCaptor<HrLeaveBalance> captor = ArgumentCaptor.forClass(HrLeaveBalance.class);
            verify(leaveBalanceRepository).insert(captor.capture());
            assertEquals(new BigDecimal("1.01"), captor.getValue().getQuota(), "HALF_UP 入两位");
            assertEquals(new BigDecimal("2.00"), captor.getValue().getUsed());
        }
    }

    // ===== update 补丁语义 =====

    @Test
    void update_空id或不存在_中文拒绝() {
        HrLeaveBalanceCmd cmd = new HrLeaveBalanceCmd();
        assertEquals("假期余额 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        assertEquals("假期余额 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        cmd.setId(BALANCE);
        when(leaveBalanceRepository.selectById(BALANCE)).thenReturn(null);
        assertEquals("假期余额不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_归属三元组不可迁移_null天数不改() {
        when(leaveBalanceRepository.selectById(BALANCE)).thenReturn(exist());
        when(leaveBalanceRepository.updateById(any())).thenReturn(1);
        HrLeaveBalanceCmd cmd = new HrLeaveBalanceCmd();
        cmd.setId(BALANCE);
        cmd.setUserId(999L);
        cmd.setLeaveTypeId(999L);
        cmd.setYear(1999);
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrLeaveBalance> captor = ArgumentCaptor.forClass(HrLeaveBalance.class);
        verify(leaveBalanceRepository).updateById(captor.capture());
        HrLeaveBalance saved = captor.getValue();
        assertEquals(USER, saved.getUserId());
        assertEquals(TYPE, saved.getLeaveTypeId());
        assertEquals(2026, saved.getYear());
        assertEquals(new BigDecimal("5.00"), saved.getQuota());
        assertEquals(new BigDecimal("1.00"), saved.getUsed());
        assertEquals(new BigDecimal("0.50"), saved.getFrozen());
        assertEquals("新备注", saved.getRemark());
        assertEquals(3, saved.getRevision(), "cmd 无 revision 回退先读值");
    }

    @Test
    void update_非空天数_重校负数并scale2() {
        when(leaveBalanceRepository.selectById(BALANCE)).thenReturn(exist());
        HrLeaveBalanceCmd cmd = new HrLeaveBalanceCmd();
        cmd.setId(BALANCE);
        cmd.setQuota(new BigDecimal("-0.5"));
        assertEquals("年度额度不能为负数",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

        when(leaveBalanceRepository.updateById(any())).thenReturn(1);
        HrLeaveBalanceCmd cmd2 = new HrLeaveBalanceCmd();
        cmd2.setId(BALANCE);
        cmd2.setQuota(new BigDecimal("10.005"));
        service.update(cmd2);
        ArgumentCaptor<HrLeaveBalance> captor = ArgumentCaptor.forClass(HrLeaveBalance.class);
        verify(leaveBalanceRepository).updateById(captor.capture());
        assertEquals(new BigDecimal("10.01"), captor.getValue().getQuota());
    }

    @Test
    void update_写回0行_冲突文案() {
        when(leaveBalanceRepository.selectById(BALANCE)).thenReturn(exist());
        when(leaveBalanceRepository.updateById(any())).thenReturn(0);
        HrLeaveBalanceCmd cmd = new HrLeaveBalanceCmd();
        cmd.setId(BALANCE);
        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void remove_空选择_中文拒绝() {
        assertEquals("请选择要删除的假期余额",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        assertEquals("请选择要删除的假期余额",
                assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
    }
}