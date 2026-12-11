package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.cmd.HrScheduleCmd;
import org.flowengine.hr.application.attendance.service.impl.HrScheduleApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrScheduleRepository;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 排班纯规则行为锁定（充血搬迁前置安全网）。
 * 钉住 create 校验顺序（员工→日期解析→日期必填→班次必填→班次存在→同人同日唯一）、
 * 中文文案逐字、缺省值落库；update 归属不可迁移、改期/改班次重校、唯一性排除自身 id。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrScheduleApplicationServiceImplTest {

    private static final Long SCHEDULE = 700L;
    private static final Long USER = 1L;
    private static final Long SHIFT = 2L;
    private static final String OPERATOR = "9001";
    private static final String DUPLICATE_MSG = "该员工当日已有排班，请勿重复排班";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrScheduleRepository scheduleRepository;
    @Mock
    private HrShiftRepository shiftRepository;

    @InjectMocks
    private HrScheduleApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrScheduleCmd createCmd() {
        HrScheduleCmd cmd = new HrScheduleCmd();
        cmd.setUserId(USER);
        cmd.setDate("2026-12-14");
        cmd.setShiftId(SHIFT);
        return cmd;
    }

    private HrSchedule exist() {
        HrSchedule exist = new HrSchedule();
        exist.setId(SCHEDULE);
        exist.setUserId(USER);
        exist.setWorkDate(LocalDate.of(2026, 12, 14));
        exist.setShiftId(SHIFT);
        exist.setRemark("旧备注");
        exist.setRevision(3);
        return exist;
    }

    private void shiftExists() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(new HrShift());
    }

    // ===== create 校验顺序与文案 =====

    @Test
    void create_空cmd_中文拒绝() {
        assertEquals("排班信息不能为空",
                assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
    }

    @Test
    void create_员工缺失_先于日期解析拒绝() {
        HrScheduleCmd cmd = createCmd();
        cmd.setUserId(null);
        cmd.setDate("非法日期");
        assertEquals("请选择员工",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_日期格式非法_中文带原始入参() {
        HrScheduleCmd cmd = createCmd();
        cmd.setDate("2026-13-01");
        assertEquals("排班日期格式非法，应为 yyyy-MM-dd：2026-13-01",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_日期空白_必填拒绝() {
        HrScheduleCmd cmd = createCmd();
        cmd.setDate("  ");
        assertEquals("请选择排班日期",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_班次缺失_必填拒绝() {
        HrScheduleCmd cmd = createCmd();
        cmd.setShiftId(null);
        assertEquals("请选择班次",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_班次不存在_先于查重拒绝() {
        HrScheduleCmd cmd = createCmd();
        when(shiftRepository.selectById(SHIFT)).thenReturn(null);
        assertEquals("班次不存在或已删除",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        verify(scheduleRepository, never()).selectByUserDate(any(), any());
    }

    @Test
    void create_同人同日已有排班_拒绝() {
        HrScheduleCmd cmd = createCmd();
        shiftExists();
        HrSchedule other = exist();
        other.setId(999L);
        when(scheduleRepository.selectByUserDate(USER, LocalDate.of(2026, 12, 14))).thenReturn(other);
        assertEquals(DUPLICATE_MSG,
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_缺省值落库_日期解析审计齐() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            shiftExists();
            when(scheduleRepository.selectByUserDate(USER, LocalDate.of(2026, 12, 14))).thenReturn(null);
            when(scheduleRepository.insert(any())).thenReturn(SCHEDULE);

            assertEquals(SCHEDULE, service.create(createCmd()));

            ArgumentCaptor<HrSchedule> captor = ArgumentCaptor.forClass(HrSchedule.class);
            verify(scheduleRepository).insert(captor.capture());
            HrSchedule saved = captor.getValue();
            assertEquals(USER, saved.getUserId());
            assertEquals(LocalDate.of(2026, 12, 14), saved.getWorkDate());
            assertEquals(SHIFT, saved.getShiftId());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getRevision());
            assertEquals(OPERATOR, saved.getCreateBy());
            assertEquals(OPERATOR, saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertEquals(saved.getCreateTime(), saved.getUpdateTime());
        }
    }

    // ===== update 补丁语义 =====

    @Test
    void update_空id或不存在_中文拒绝() {
        HrScheduleCmd cmd = new HrScheduleCmd();
        assertEquals("排班 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        assertEquals("排班 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        cmd.setId(SCHEDULE);
        when(scheduleRepository.selectById(SCHEDULE)).thenReturn(null);
        assertEquals("排班不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_归属不可迁移_改期重校唯一() {
        when(scheduleRepository.selectById(SCHEDULE)).thenReturn(exist());
        when(scheduleRepository.selectByUserDate(USER, LocalDate.of(2026, 12, 15))).thenReturn(null);
        when(scheduleRepository.updateById(any())).thenReturn(1);
        HrScheduleCmd cmd = new HrScheduleCmd();
        cmd.setId(SCHEDULE);
        cmd.setUserId(999L);
        cmd.setDate("2026-12-15");

        service.update(cmd);

        ArgumentCaptor<HrSchedule> captor = ArgumentCaptor.forClass(HrSchedule.class);
        verify(scheduleRepository).updateById(captor.capture());
        assertEquals(USER, captor.getValue().getUserId(), "userId 归属不可迁移");
        assertEquals(LocalDate.of(2026, 12, 15), captor.getValue().getWorkDate());
        assertEquals(3, captor.getValue().getRevision(), "cmd 无 revision 回退先读值");
    }

    @Test
    void update_日期空串_解析null必填拒绝() {
        when(scheduleRepository.selectById(SCHEDULE)).thenReturn(exist());
        HrScheduleCmd cmd = new HrScheduleCmd();
        cmd.setId(SCHEDULE);
        cmd.setDate("");
        assertEquals("请选择排班日期",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_改班次_不存在拒绝() {
        when(scheduleRepository.selectById(SCHEDULE)).thenReturn(exist());
        when(shiftRepository.selectById(9L)).thenReturn(null);
        HrScheduleCmd cmd = new HrScheduleCmd();
        cmd.setId(SCHEDULE);
        cmd.setShiftId(9L);
        assertEquals("班次不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_唯一性排除自身id_他人占位拒绝() {
        when(scheduleRepository.selectById(SCHEDULE)).thenReturn(exist());
        HrSchedule self = exist();
        when(scheduleRepository.selectByUserDate(USER, LocalDate.of(2026, 12, 14))).thenReturn(self);
        when(scheduleRepository.updateById(any())).thenReturn(1);
        HrScheduleCmd cmd = new HrScheduleCmd();
        cmd.setId(SCHEDULE);
        cmd.setRemark("新备注");
        service.update(cmd);
        ArgumentCaptor<HrSchedule> captor = ArgumentCaptor.forClass(HrSchedule.class);
        verify(scheduleRepository).updateById(captor.capture());
        assertEquals("新备注", captor.getValue().getRemark());

        HrSchedule other = exist();
        other.setId(999L);
        when(scheduleRepository.selectByUserDate(USER, LocalDate.of(2026, 12, 14))).thenReturn(other);
        assertEquals(DUPLICATE_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_写回0行_冲突文案() {
        when(scheduleRepository.selectById(SCHEDULE)).thenReturn(exist());
        when(scheduleRepository.selectByUserDate(USER, LocalDate.of(2026, 12, 14))).thenReturn(null);
        when(scheduleRepository.updateById(any())).thenReturn(0);
        HrScheduleCmd cmd = new HrScheduleCmd();
        cmd.setId(SCHEDULE);
        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void remove_空选择_中文拒绝() {
        assertEquals("请选择要删除的排班",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        assertEquals("请选择要删除的排班",
                assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
    }
}