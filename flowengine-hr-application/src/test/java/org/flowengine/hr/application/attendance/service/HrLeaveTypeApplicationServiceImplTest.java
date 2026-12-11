package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.cmd.HrLeaveTypeCmd;
import org.flowengine.hr.application.attendance.service.impl.HrLeaveTypeApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 假期类型纯规则行为锁定（充血搬迁前置安全网）。
 * 钉住 minUnit 白名单与缺省 halfDay、payRatio 0~1 边界与缺省 1、paid 缺省 true、
 * needAttachment/annualQuota 缺省 false、校验顺序与中文文案逐字、先读后改补丁语义。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrLeaveTypeApplicationServiceImplTest {

    private static final Long TYPE = 800L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrLeaveTypeRepository leaveTypeRepository;

    @InjectMocks
    private HrLeaveTypeApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrLeaveTypeCmd createCmd() {
        HrLeaveTypeCmd cmd = new HrLeaveTypeCmd();
        cmd.setName("年假");
        return cmd;
    }

    private HrLeaveType exist() {
        HrLeaveType exist = new HrLeaveType();
        exist.setId(TYPE);
        exist.setName("年假");
        exist.setPaid(true);
        exist.setPayRatio(BigDecimal.ONE);
        exist.setMinUnit("halfDay");
        exist.setNeedAttachment(false);
        exist.setAnnualQuota(true);
        exist.setRemark("旧备注");
        exist.setRevision(3);
        return exist;
    }

    // ===== create 校验顺序与文案 =====

    @Test
    void create_空cmd或名称空白_中文拒绝() {
        assertEquals("假期类型信息不能为空",
                assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
        HrLeaveTypeCmd cmd = createCmd();
        cmd.setName("  ");
        cmd.setMinUnit("day");
        assertEquals("请填写假期名称",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_minUnit白名单_先于payRatio校验() {
        HrLeaveTypeCmd cmd = createCmd();
        cmd.setMinUnit("day");
        cmd.setPayRatio(new BigDecimal("2"));
        assertEquals("最小请假单位非法，应为 halfDay/hour",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_payRatio越界_拒绝_边界0与1放行() {
        HrLeaveTypeCmd cmd = createCmd();
        cmd.setPayRatio(new BigDecimal("-0.1"));
        assertEquals("计薪比例须在 0~1 之间",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrLeaveTypeCmd cmd2 = createCmd();
        cmd2.setPayRatio(new BigDecimal("1.1"));
        assertEquals("计薪比例须在 0~1 之间",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(leaveTypeRepository.insert(any())).thenReturn(TYPE);
            HrLeaveTypeCmd ok0 = createCmd();
            ok0.setPayRatio(BigDecimal.ZERO);
            service.create(ok0);
            HrLeaveTypeCmd ok1 = createCmd();
            ok1.setPayRatio(BigDecimal.ONE);
            service.create(ok1);
        }
    }

    @Test
    void create_缺省值落库_paid_true比例1单位halfDay() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrLeaveTypeCmd cmd = createCmd();
            cmd.setName(" 年假 ");
            when(leaveTypeRepository.insert(any())).thenReturn(TYPE);

            assertEquals(TYPE, service.create(cmd));

            ArgumentCaptor<HrLeaveType> captor = ArgumentCaptor.forClass(HrLeaveType.class);
            verify(leaveTypeRepository).insert(captor.capture());
            HrLeaveType saved = captor.getValue();
            assertEquals("年假", saved.getName(), "名称 trim");
            assertTrue(saved.getPaid(), "paid 缺省 true");
            assertEquals(BigDecimal.ONE, saved.getPayRatio(), "payRatio 缺省 1");
            assertEquals("halfDay", saved.getMinUnit(), "minUnit 缺省 halfDay");
            assertFalse(saved.getNeedAttachment(), "needAttachment 缺省 false");
            assertFalse(saved.getAnnualQuota(), "annualQuota 缺省 false");
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getRevision());
            assertEquals(OPERATOR, saved.getCreateBy());
            assertEquals(OPERATOR, saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertEquals(saved.getCreateTime(), saved.getUpdateTime());
        }
    }

    @Test
    void create_显式布尔与hour单位_原样保留() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrLeaveTypeCmd cmd = createCmd();
            cmd.setPaid(false);
            cmd.setMinUnit("hour");
            cmd.setNeedAttachment(true);
            cmd.setAnnualQuota(true);
            cmd.setPayRatio(new BigDecimal("0.6"));
            when(leaveTypeRepository.insert(any())).thenReturn(TYPE);

            service.create(cmd);

            ArgumentCaptor<HrLeaveType> captor = ArgumentCaptor.forClass(HrLeaveType.class);
            verify(leaveTypeRepository).insert(captor.capture());
            HrLeaveType saved = captor.getValue();
            assertFalse(saved.getPaid());
            assertEquals("hour", saved.getMinUnit());
            assertTrue(saved.getNeedAttachment());
            assertTrue(saved.getAnnualQuota());
            assertEquals(new BigDecimal("0.6"), saved.getPayRatio());
        }
    }

    // ===== update 补丁语义 =====

    @Test
    void update_空id或不存在_中文拒绝() {
        HrLeaveTypeCmd cmd = new HrLeaveTypeCmd();
        assertEquals("假期类型 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        assertEquals("假期类型 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        cmd.setId(TYPE);
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(null);
        assertEquals("假期类型不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_空白与null不改_revision回退() {
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(exist());
        when(leaveTypeRepository.updateById(any())).thenReturn(1);
        HrLeaveTypeCmd cmd = new HrLeaveTypeCmd();
        cmd.setId(TYPE);
        cmd.setName("  ");
        cmd.setMinUnit("");
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrLeaveType> captor = ArgumentCaptor.forClass(HrLeaveType.class);
        verify(leaveTypeRepository).updateById(captor.capture());
        HrLeaveType saved = captor.getValue();
        assertEquals("年假", saved.getName());
        assertEquals("halfDay", saved.getMinUnit());
        assertTrue(saved.getPaid());
        assertEquals(BigDecimal.ONE, saved.getPayRatio());
        assertTrue(saved.getAnnualQuota());
        assertEquals("新备注", saved.getRemark());
        assertEquals(3, saved.getRevision(), "cmd 无 revision 回退先读值");
    }

    @Test
    void update_非空覆盖_payRatio与minUnit重校() {
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(exist());
        HrLeaveTypeCmd cmd = new HrLeaveTypeCmd();
        cmd.setId(TYPE);
        cmd.setPayRatio(new BigDecimal("1.5"));
        assertEquals("计薪比例须在 0~1 之间",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        HrLeaveTypeCmd cmd2 = new HrLeaveTypeCmd();
        cmd2.setId(TYPE);
        cmd2.setMinUnit("day");
        assertEquals("最小请假单位非法，应为 halfDay/hour",
                assertThrows(ServiceException.class, () -> service.update(cmd2)).getMessage());
    }

    @Test
    void update_显式false与trim名称_覆盖() {
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(exist());
        when(leaveTypeRepository.updateById(any())).thenReturn(1);
        HrLeaveTypeCmd cmd = new HrLeaveTypeCmd();
        cmd.setId(TYPE);
        cmd.setName(" 事假 ");
        cmd.setPaid(false);
        cmd.setAnnualQuota(false);
        cmd.setRevision(7);

        service.update(cmd);

        ArgumentCaptor<HrLeaveType> captor = ArgumentCaptor.forClass(HrLeaveType.class);
        verify(leaveTypeRepository).updateById(captor.capture());
        HrLeaveType saved = captor.getValue();
        assertEquals("事假", saved.getName());
        assertFalse(saved.getPaid());
        assertFalse(saved.getAnnualQuota());
        assertEquals(7, saved.getRevision(), "显式 revision 覆盖");
    }

    @Test
    void update_写回0行_冲突文案() {
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(exist());
        when(leaveTypeRepository.updateById(any())).thenReturn(0);
        HrLeaveTypeCmd cmd = new HrLeaveTypeCmd();
        cmd.setId(TYPE);
        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void remove_空选择_中文拒绝() {
        assertEquals("请选择要删除的假期类型",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        assertEquals("请选择要删除的假期类型",
                assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
    }
}