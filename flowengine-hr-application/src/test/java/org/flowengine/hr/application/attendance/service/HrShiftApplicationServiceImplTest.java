package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.cmd.HrShiftCmd;
import org.flowengine.hr.application.attendance.service.impl.HrShiftApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 班次纯规则行为锁定（充血搬迁前置安全网）。
 * 钉住 create/update 的校验顺序、中文文案逐字、缺省值（分钟 0/无午休 null/delFlag 0/revision 0）、
 * 先读后改补丁语义（空白不改、空串清空休息时刻、null 分钟不改）。
 * revision 回退与乐观锁冲突文案另见既有 HrShiftRevisionFallbackTest（断言不改，此处不重复）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrShiftApplicationServiceImplTest {

    private static final Long SHIFT = 600L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrShiftRepository shiftRepository;

    @InjectMocks
    private HrShiftApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrShiftCmd createCmd() {
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setName("标准班");
        cmd.setWorkStart("09:00");
        cmd.setWorkEnd("18:00");
        return cmd;
    }

    private HrShift exist() {
        HrShift exist = new HrShift();
        exist.setId(SHIFT);
        exist.setName("标准班");
        exist.setWorkStart("09:00");
        exist.setWorkEnd("18:00");
        exist.setFlexMinutes(30);
        exist.setBreakStart("12:00");
        exist.setBreakEnd("13:00");
        exist.setLateThreshold(30);
        exist.setEarlyThreshold(10);
        exist.setRemark("旧备注");
        exist.setRevision(3);
        return exist;
    }

    private HrShift capturedInsert() {
        ArgumentCaptor<HrShift> captor = ArgumentCaptor.forClass(HrShift.class);
        verify(shiftRepository).insert(captor.capture());
        return captor.getValue();
    }

    // ===== create 校验顺序与文案 =====

    @Test
    void create_空cmd_中文拒绝() {
        assertEquals("班次信息不能为空",
                assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
    }

    @Test
    void create_名称空白_先于时刻校验拒绝() {
        HrShiftCmd cmd = createCmd();
        cmd.setName("  ");
        cmd.setWorkStart("9:00");
        assertEquals("请填写班次名称",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_上下班时间空白_先于格式校验拒绝() {
        HrShiftCmd cmd = createCmd();
        cmd.setWorkStart(null);
        assertEquals("请填写上下班时间",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrShiftCmd cmd2 = createCmd();
        cmd2.setWorkEnd("  ");
        assertEquals("请填写上下班时间",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
    }

    @Test
    void create_时刻格式非法_文案带原始入参() {
        HrShiftCmd cmd = createCmd();
        cmd.setWorkStart("9:00");
        assertEquals("上班时间格式非法，应为 HH:mm：9:00",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrShiftCmd cmd2 = createCmd();
        cmd2.setWorkEnd("25:00");
        assertEquals("下班时间格式非法，应为 HH:mm：25:00",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
    }

    @Test
    void create_分钟数负数_按字段顺序拒绝() {
        HrShiftCmd cmd = createCmd();
        cmd.setFlexMinutes(-1);
        cmd.setLateThreshold(-2);
        assertEquals("弹性分钟数不能为负数",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrShiftCmd cmd2 = createCmd();
        cmd2.setLateThreshold(-1);
        assertEquals("迟到阈值不能为负数",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
        HrShiftCmd cmd3 = createCmd();
        cmd3.setEarlyThreshold(-1);
        assertEquals("早退阈值不能为负数",
                assertThrows(ServiceException.class, () -> service.create(cmd3)).getMessage());
    }

    @Test
    void create_休息时刻非空必校验_文案逐字() {
        HrShiftCmd cmd = createCmd();
        cmd.setBreakStart("12:0");
        assertEquals("休息开始时间格式非法，应为 HH:mm：12:0",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrShiftCmd cmd2 = createCmd();
        cmd2.setBreakEnd("13:0");
        assertEquals("休息结束时间格式非法，应为 HH:mm：13:0",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
    }

    // ===== create 缺省与归一 =====

    @Test
    void create_缺省值落库_分钟0无午休null审计齐() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrShiftCmd cmd = createCmd();
            cmd.setName(" 标准班 ");
            cmd.setWorkStart(" 09:00 ");
            when(shiftRepository.insert(any())).thenReturn(SHIFT);

            assertEquals(SHIFT, service.create(cmd));

            HrShift saved = capturedInsert();
            assertEquals("标准班", saved.getName(), "名称 trim");
            assertEquals("09:00", saved.getWorkStart(), "时刻 trim 后落库");
            assertEquals("18:00", saved.getWorkEnd());
            assertEquals(0, saved.getFlexMinutes(), "弹性分钟缺省 0（DB DEFAULT 0）");
            assertEquals(0, saved.getLateThreshold());
            assertEquals(0, saved.getEarlyThreshold());
            assertNull(saved.getBreakStart(), "休息开始空白=无午休 null");
            assertNull(saved.getBreakEnd());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getRevision());
            assertEquals(OPERATOR, saved.getCreateBy());
            assertEquals(OPERATOR, saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertEquals(saved.getCreateTime(), saved.getUpdateTime());
        }
    }

    @Test
    void create_显式休息时刻与分钟_原样保留() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrShiftCmd cmd = createCmd();
            cmd.setBreakStart("12:00");
            cmd.setBreakEnd("13:00");
            cmd.setFlexMinutes(15);
            cmd.setLateThreshold(20);
            cmd.setEarlyThreshold(5);
            when(shiftRepository.insert(any())).thenReturn(SHIFT);

            service.create(cmd);

            HrShift saved = capturedInsert();
            assertEquals("12:00", saved.getBreakStart());
            assertEquals("13:00", saved.getBreakEnd());
            assertEquals(15, saved.getFlexMinutes());
            assertEquals(20, saved.getLateThreshold());
            assertEquals(5, saved.getEarlyThreshold());
        }
    }

    // ===== update 补丁语义 =====

    @Test
    void update_空id或不存在_中文拒绝() {
        HrShiftCmd cmd = new HrShiftCmd();
        assertEquals("班次 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        assertEquals("班次 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        cmd.setId(SHIFT);
        when(shiftRepository.selectById(SHIFT)).thenReturn(null);
        assertEquals("班次不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_空白名称与时刻不改_null分钟不改() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        when(shiftRepository.updateById(any())).thenReturn(1);
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        cmd.setName("  ");
        cmd.setWorkStart("");
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrShift> captor = ArgumentCaptor.forClass(HrShift.class);
        verify(shiftRepository).updateById(captor.capture());
        HrShift saved = captor.getValue();
        assertEquals("标准班", saved.getName());
        assertEquals("09:00", saved.getWorkStart());
        assertEquals(30, saved.getFlexMinutes());
        assertEquals(30, saved.getLateThreshold());
        assertEquals(10, saved.getEarlyThreshold());
        assertEquals("12:00", saved.getBreakStart());
        assertEquals("13:00", saved.getBreakEnd());
        assertEquals("新备注", saved.getRemark());
        assertEquals(3, saved.getRevision(), "cmd 无 revision 回退先读值");
    }

    @Test
    void update_非空名称trim_时刻校验后覆盖() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        when(shiftRepository.updateById(any())).thenReturn(1);
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        cmd.setName(" 早班 ");
        cmd.setWorkStart(" 08:00 ");
        cmd.setFlexMinutes(0);

        service.update(cmd);

        ArgumentCaptor<HrShift> captor = ArgumentCaptor.forClass(HrShift.class);
        verify(shiftRepository).updateById(captor.capture());
        assertEquals("早班", captor.getValue().getName());
        assertEquals("08:00", captor.getValue().getWorkStart());
        assertEquals(0, captor.getValue().getFlexMinutes());
    }

    @Test
    void update_休息时刻空串清空_null不动() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        when(shiftRepository.updateById(any())).thenReturn(1);
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        cmd.setBreakStart("");

        service.update(cmd);

        ArgumentCaptor<HrShift> captor = ArgumentCaptor.forClass(HrShift.class);
        verify(shiftRepository).updateById(captor.capture());
        assertNull(captor.getValue().getBreakStart(), "空串=清空午休");
        assertEquals("13:00", captor.getValue().getBreakEnd(), "null=不改");
    }

    @Test
    void update_非法时刻与负分钟_文案逐字() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        cmd.setWorkEnd("18:0");
        assertEquals("下班时间格式非法，应为 HH:mm：18:0",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        HrShiftCmd cmd2 = new HrShiftCmd();
        cmd2.setId(SHIFT);
        cmd2.setLateThreshold(-1);
        assertEquals("迟到阈值不能为负数",
                assertThrows(ServiceException.class, () -> service.update(cmd2)).getMessage());
    }

    @Test
    void update_写回0行_冲突文案() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        when(shiftRepository.updateById(any())).thenReturn(0);
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void remove_空选择_中文拒绝() {
        assertEquals("请选择要删除的班次",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        assertEquals("请选择要删除的班次",
                assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
    }
}