package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.cmd.HrAttendanceGroupCmd;
import org.flowengine.hr.application.attendance.service.impl.HrAttendanceGroupApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceGroupRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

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
 * 考勤组纯规则行为锁定（充血搬迁前置安全网）。
 * 钉住 kind 白名单与缺省 fixed、memberIds/deptIds 空白归一 []、overtimeEnabled 缺省 false、
 * 校验顺序与中文文案逐字、先读后改补丁语义（JSON 字段 null 不动、空串归一 []）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrAttendanceGroupApplicationServiceImplTest {

    private static final Long GROUP = 1000L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrAttendanceGroupRepository attendanceGroupRepository;

    @InjectMocks
    private HrAttendanceGroupApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrAttendanceGroupCmd createCmd() {
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        cmd.setName("总部考勤组");
        return cmd;
    }

    private HrAttendanceGroup exist() {
        HrAttendanceGroup exist = new HrAttendanceGroup();
        exist.setId(GROUP);
        exist.setName("总部考勤组");
        exist.setKind("fixed");
        exist.setMemberIds("[1,2]");
        exist.setDeptIds("[10]");
        exist.setShiftId(2L);
        exist.setOvertimeEnabled(true);
        exist.setRemark("旧备注");
        exist.setRevision(3);
        return exist;
    }

    // ===== create 校验与缺省 =====

    @Test
    void create_空cmd或名称空白_中文拒绝() {
        assertEquals("考勤组信息不能为空",
                assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
        HrAttendanceGroupCmd cmd = createCmd();
        cmd.setName("  ");
        cmd.setKind("flex");
        assertEquals("请填写考勤组名称",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_kind白名单_非法拒绝() {
        HrAttendanceGroupCmd cmd = createCmd();
        cmd.setKind("flex");
        assertEquals("考勤制度非法，应为 fixed/scheduled/free",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_缺省值落库_kind_fixed_JSON空数组_加班false() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttendanceGroupCmd cmd = createCmd();
            cmd.setName(" 总部考勤组 ");
            cmd.setMemberIds("  ");
            when(attendanceGroupRepository.insert(any())).thenReturn(GROUP);

            assertEquals(GROUP, service.create(cmd));

            ArgumentCaptor<HrAttendanceGroup> captor = ArgumentCaptor.forClass(HrAttendanceGroup.class);
            verify(attendanceGroupRepository).insert(captor.capture());
            HrAttendanceGroup saved = captor.getValue();
            assertEquals("总部考勤组", saved.getName(), "名称 trim");
            assertEquals("fixed", saved.getKind(), "kind 缺省 fixed");
            assertEquals("[]", saved.getMemberIds(), "空白归一 []");
            assertEquals("[]", saved.getDeptIds(), "null 归一 []");
            assertFalse(saved.getOvertimeEnabled(), "overtimeEnabled 缺省 false");
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getRevision());
            assertEquals(OPERATOR, saved.getCreateBy());
            assertEquals(OPERATOR, saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertEquals(saved.getCreateTime(), saved.getUpdateTime());
        }
    }

    @Test
    void create_显式kind与JSON_原样保留() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrAttendanceGroupCmd cmd = createCmd();
            cmd.setKind("scheduled");
            cmd.setMemberIds("[1,2]");
            cmd.setDeptIds("[10]");
            cmd.setOvertimeEnabled(true);
            cmd.setShiftId(2L);
            when(attendanceGroupRepository.insert(any())).thenReturn(GROUP);

            service.create(cmd);

            ArgumentCaptor<HrAttendanceGroup> captor = ArgumentCaptor.forClass(HrAttendanceGroup.class);
            verify(attendanceGroupRepository).insert(captor.capture());
            HrAttendanceGroup saved = captor.getValue();
            assertEquals("scheduled", saved.getKind());
            assertEquals("[1,2]", saved.getMemberIds());
            assertEquals("[10]", saved.getDeptIds());
            assertTrue(saved.getOvertimeEnabled());
            assertEquals(2L, saved.getShiftId());
        }
    }

    // ===== update 补丁语义 =====

    @Test
    void update_空id或不存在_中文拒绝() {
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        assertEquals("考勤组 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        assertEquals("考勤组 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        cmd.setId(GROUP);
        when(attendanceGroupRepository.selectById(GROUP)).thenReturn(null);
        assertEquals("考勤组不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_空白与null不改_revision回退() {
        when(attendanceGroupRepository.selectById(GROUP)).thenReturn(exist());
        when(attendanceGroupRepository.updateById(any())).thenReturn(1);
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        cmd.setId(GROUP);
        cmd.setName("  ");
        cmd.setKind("");
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrAttendanceGroup> captor = ArgumentCaptor.forClass(HrAttendanceGroup.class);
        verify(attendanceGroupRepository).updateById(captor.capture());
        HrAttendanceGroup saved = captor.getValue();
        assertEquals("总部考勤组", saved.getName());
        assertEquals("fixed", saved.getKind());
        assertEquals("[1,2]", saved.getMemberIds());
        assertEquals("[10]", saved.getDeptIds());
        assertEquals(2L, saved.getShiftId());
        assertTrue(saved.getOvertimeEnabled());
        assertEquals("新备注", saved.getRemark());
        assertEquals(3, saved.getRevision(), "cmd 无 revision 回退先读值");
    }

    @Test
    void update_JSON字段空串归一空数组_null不动() {
        when(attendanceGroupRepository.selectById(GROUP)).thenReturn(exist());
        when(attendanceGroupRepository.updateById(any())).thenReturn(1);
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        cmd.setId(GROUP);
        cmd.setMemberIds("");

        service.update(cmd);

        ArgumentCaptor<HrAttendanceGroup> captor = ArgumentCaptor.forClass(HrAttendanceGroup.class);
        verify(attendanceGroupRepository).updateById(captor.capture());
        assertEquals("[]", captor.getValue().getMemberIds(), "空串归一 []");
        assertEquals("[10]", captor.getValue().getDeptIds(), "null 不动");
    }

    @Test
    void update_kind非空重校_非法拒绝() {
        when(attendanceGroupRepository.selectById(GROUP)).thenReturn(exist());
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        cmd.setId(GROUP);
        cmd.setKind("flex");
        assertEquals("考勤制度非法，应为 fixed/scheduled/free",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_显式覆盖_加班false与shiftId() {
        when(attendanceGroupRepository.selectById(GROUP)).thenReturn(exist());
        when(attendanceGroupRepository.updateById(any())).thenReturn(1);
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        cmd.setId(GROUP);
        cmd.setKind("free");
        cmd.setOvertimeEnabled(false);
        cmd.setShiftId(9L);
        cmd.setRevision(7);

        service.update(cmd);

        ArgumentCaptor<HrAttendanceGroup> captor = ArgumentCaptor.forClass(HrAttendanceGroup.class);
        verify(attendanceGroupRepository).updateById(captor.capture());
        HrAttendanceGroup saved = captor.getValue();
        assertEquals("free", saved.getKind());
        assertFalse(saved.getOvertimeEnabled());
        assertEquals(9L, saved.getShiftId());
        assertEquals(7, saved.getRevision(), "显式 revision 覆盖");
    }

    @Test
    void update_写回0行_冲突文案() {
        when(attendanceGroupRepository.selectById(GROUP)).thenReturn(exist());
        when(attendanceGroupRepository.updateById(any())).thenReturn(0);
        HrAttendanceGroupCmd cmd = new HrAttendanceGroupCmd();
        cmd.setId(GROUP);
        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void remove_空选择_中文拒绝() {
        assertEquals("请选择要删除的考勤组",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        assertEquals("请选择要删除的考勤组",
                assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
    }
}