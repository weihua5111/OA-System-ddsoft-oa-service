package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.cmd.HrAttRequestCmd;
import org.flowengine.hr.application.attendance.service.impl.HrAttRequestApplicationServiceImpl;
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 考勤单据 create/update 纯规则行为锁定（充血搬迁前置安全网）。
 * 钉住 kind 白名单与校验顺序、附件 JSON 数组校验文案、创建缺省（补卡 end=start/hours 0、
 * leaveTypeId 仅请假携带、overtimeRate 0、compensatory false、attachments []、status draft）、
 * 请假 halfDay 向上取整、update 状态门与合并重算、agentId/compensatory/remark null 不改。
 * remove 状态门另见既有 HrAttRequestApplicationServiceImplTest（断言不改，此处不重复）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrAttRequestCreateUpdateRuleTest {

    private static final Long DOC = 1100L;
    private static final Long USER = 1L;
    private static final Long TYPE = 2L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrAttRequestRepository attRequestRepository;
    @Mock
    private HrLeaveTypeRepository leaveTypeRepository;
    @Mock
    private AttendanceShiftResolver shiftResolver;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks
    private HrAttRequestApplicationServiceImpl service;

    /** 附件判定走真实 JsonUtils（静态初始化需 Spring 容器）；自举引导，不依赖同 JVM 其他用例的执行顺序 */
    @BeforeAll
    static void initJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrShift shift() {
        HrShift shift = new HrShift();
        shift.setWorkStart("09:00");
        shift.setWorkEnd("18:00");
        shift.setBreakStart("12:00");
        shift.setBreakEnd("13:00");
        shift.setFlexMinutes(0);
        shift.setLateThreshold(0);
        shift.setEarlyThreshold(0);
        return shift;
    }

    private HrLeaveType leaveType(String minUnit, boolean needAttachment) {
        HrLeaveType type = new HrLeaveType();
        type.setId(TYPE);
        type.setMinUnit(minUnit);
        type.setNeedAttachment(needAttachment);
        return type;
    }

    private HrAttRequestCmd punchFixCmd() {
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setKind("punchFix");
        cmd.setUserId(USER);
        cmd.setStartTime("2026-12-12 09:00");
        return cmd;
    }

    private HrAttRequest overtimeDoc(String status) {
        HrAttRequest doc = new HrAttRequest();
        doc.setId(DOC);
        doc.setKind("overtime");
        doc.setUserId(USER);
        doc.setStartTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        doc.setEndTime(LocalDateTime.of(2026, 12, 12, 12, 0));
        doc.setHours(BigDecimal.valueOf(2));
        doc.setReason("加班");
        doc.setAttachments("[]");
        doc.setApprovalStatus(status);
        doc.setCompensatory(false);
        doc.setOvertimeRate(BigDecimal.ZERO);
        doc.setRevision(3);
        return doc;
    }

    private HrAttRequest capturedInsert() {
        ArgumentCaptor<HrAttRequest> captor = ArgumentCaptor.forClass(HrAttRequest.class);
        verify(attRequestRepository).insert(captor.capture());
        return captor.getValue();
    }

    private HrAttRequest capturedUpdate() {
        ArgumentCaptor<HrAttRequest> captor = ArgumentCaptor.forClass(HrAttRequest.class);
        verify(attRequestRepository).updateById(captor.capture());
        return captor.getValue();
    }

    // ===== create 校验顺序与文案 =====

    @Test
    void create_空cmd或kind空白_中文拒绝() {
        assertEquals("考勤单据信息不能为空",
                assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
        HrAttRequestCmd cmd = punchFixCmd();
        cmd.setKind("  ");
        assertEquals("请选择单据类型",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_kind白名单_先于员工校验() {
        HrAttRequestCmd cmd = punchFixCmd();
        cmd.setKind("travel");
        cmd.setUserId(null);
        assertEquals("单据类型非法，应为 leave/businessTrip/outing/overtime/punchFix",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_员工缺失_中文拒绝() {
        HrAttRequestCmd cmd = punchFixCmd();
        cmd.setUserId(null);
        assertEquals("请选择员工",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_员工不存在_模型校验拒绝() {
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(null);
        assertEquals("员工不存在",
                assertThrows(ServiceException.class, () -> service.create(punchFixCmd())).getMessage());
    }

    @Test
    void create_附件非JSON数组_拒绝落库() {
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        HrAttRequestCmd cmd = punchFixCmd();
        cmd.setAttachments("{}");
        assertEquals("附件须为 JSON 数组文本 [{name, url}]",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    @Test
    void create_补卡时间格式非法_专用文案() {
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        HrAttRequestCmd cmd = punchFixCmd();
        cmd.setStartTime("2026-02-30 09:00");
        assertEquals("补卡时间须为 YYYY-MM-DD HH:mm 格式",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
    }

    // ===== create 缺省与计算 =====

    @Test
    void create_补卡_缺省值落库_end等于start_hours0() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
            when(attRequestRepository.insert(any())).thenReturn(DOC);
            HrAttRequestCmd cmd = punchFixCmd();
            cmd.setLeaveTypeId(TYPE);
            cmd.setRemark("忘打卡");

            assertEquals(DOC, service.create(cmd));

            HrAttRequest saved = capturedInsert();
            assertEquals("punchFix", saved.getKind());
            assertEquals(USER, saved.getUserId());
            assertNull(saved.getLeaveTypeId(), "非请假单据不携带假期类型");
            assertEquals(LocalDateTime.of(2026, 12, 12, 9, 0), saved.getStartTime());
            assertEquals(saved.getStartTime(), saved.getEndTime(), "补卡单 end=start");
            assertEquals(BigDecimal.valueOf(0.0), saved.getHours(), "补卡时长恒 0");
            assertEquals(BigDecimal.ZERO, saved.getOvertimeRate(), "创建态加班倍率恒 0");
            assertFalse(saved.getCompensatory(), "compensatory 缺省 false");
            assertEquals("[]", saved.getAttachments(), "附件缺省 []");
            assertEquals("draft", saved.getApprovalStatus());
            assertEquals("忘打卡", saved.getRemark());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getRevision());
            assertEquals(OPERATOR, saved.getCreateBy());
            assertEquals(OPERATOR, saved.getUpdateBy());
            assertNotNull(saved.getCreateTime());
            assertEquals(saved.getCreateTime(), saved.getUpdateTime());
            verify(shiftResolver, never()).resolveShift(any(), anyString());
        }
    }

    @Test
    void create_请假_halfDay向上取整_携带假期类型() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
            when(leaveTypeRepository.selectById(TYPE)).thenReturn(leaveType("halfDay", false));
            when(shiftResolver.resolveShift(USER, "2026-12-14")).thenReturn(shift());
            when(attRequestRepository.insert(any())).thenReturn(DOC);
            HrAttRequestCmd cmd = new HrAttRequestCmd();
            cmd.setKind("leave");
            cmd.setUserId(USER);
            cmd.setLeaveTypeId(TYPE);
            cmd.setStartTime("2026-12-14 09:00");
            cmd.setEndTime("2026-12-14 13:00");
            cmd.setReason("事假");

            service.create(cmd);

            HrAttRequest saved = capturedInsert();
            assertEquals(TYPE, saved.getLeaveTypeId(), "请假单据携带假期类型");
            assertEquals(BigDecimal.valueOf(4.0), saved.getHours(), "3h 原始按 halfDay=4h 向上取整");
            assertEquals("draft", saved.getApprovalStatus());
        }
    }

    @Test
    void create_请假_须证明材料_无附件拒绝_有附件放行() {
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(leaveType("hour", true));
        when(shiftResolver.resolveShift(USER, "2026-12-14")).thenReturn(shift());
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setKind("leave");
        cmd.setUserId(USER);
        cmd.setLeaveTypeId(TYPE);
        cmd.setStartTime("2026-12-14 09:00");
        cmd.setEndTime("2026-12-14 13:00");
        cmd.setReason("病假");
        assertEquals("该假期类型须上传证明材料",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

        try (MockedStatic<LoginHelper> ignored = login()) {
            when(attRequestRepository.insert(any())).thenReturn(DOC);
            cmd.setAttachments("[{\"name\":\"a\",\"url\":\"u\"}]");
            service.create(cmd);
            assertEquals("[{\"name\":\"a\",\"url\":\"u\"}]", capturedInsert().getAttachments());
        }
    }

    @Test
    void create_加班_原始时长_不解析班次_丢弃假期类型() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
            when(attRequestRepository.insert(any())).thenReturn(DOC);
            HrAttRequestCmd cmd = new HrAttRequestCmd();
            cmd.setKind("overtime");
            cmd.setUserId(USER);
            cmd.setLeaveTypeId(TYPE);
            cmd.setStartTime("2026-12-12 10:00");
            cmd.setEndTime("2026-12-12 12:00");
            cmd.setReason("加班");

            service.create(cmd);

            HrAttRequest saved = capturedInsert();
            assertEquals(BigDecimal.valueOf(2.0), saved.getHours(), "加班按原始时长不扣休息");
            assertNull(saved.getLeaveTypeId(), "非请假单据不携带假期类型");
            verify(shiftResolver, never()).resolveShift(any(), anyString());
        }
    }

    @Test
    void create_请假_事由必填与时间顺序_文案逐字() {
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(leaveType("hour", false));
        when(shiftResolver.resolveShift(USER, "2026-12-14")).thenReturn(shift());
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setKind("leave");
        cmd.setUserId(USER);
        cmd.setLeaveTypeId(TYPE);
        cmd.setStartTime("2026-12-14 13:00");
        cmd.setEndTime("2026-12-14 09:00");
        cmd.setReason("事假");
        assertEquals("结束时间须晚于开始时间",
                assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        HrAttRequestCmd cmd2 = new HrAttRequestCmd();
        cmd2.setKind("leave");
        cmd2.setUserId(USER);
        cmd2.setLeaveTypeId(TYPE);
        cmd2.setStartTime("2026-12-14 09:00");
        cmd2.setEndTime("2026-12-14 13:00");
        assertEquals("事由必填",
                assertThrows(ServiceException.class, () -> service.create(cmd2)).getMessage());
    }

    // ===== update 状态门与合并重算 =====

    @Test
    void update_空id或不存在_中文拒绝() {
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        assertEquals("考勤单据 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        assertEquals("考勤单据 id 不能为空",
                assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        cmd.setId(DOC);
        when(attRequestRepository.selectById(DOC)).thenReturn(null);
        assertEquals("考勤单据不存在或已删除",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }

    @Test
    void update_状态门_仅草稿与已驳回可改() {
        for (String status : new String[]{"pending", "approved", "effected", "cancelled"}) {
            when(attRequestRepository.selectById(DOC)).thenReturn(overtimeDoc(status));
            HrAttRequestCmd cmd = new HrAttRequestCmd();
            cmd.setId(DOC);
            assertEquals("仅草稿或已驳回的单据可修改",
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
        verify(attRequestRepository, never()).updateById(any());
    }

    @Test
    void update_草稿改结束时间_重算hours_revision回退() {
        when(attRequestRepository.selectById(DOC)).thenReturn(overtimeDoc("draft"));
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(attRequestRepository.updateById(any())).thenReturn(1);
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setId(DOC);
        cmd.setEndTime("2026-12-12 13:00");

        service.update(cmd);

        HrAttRequest saved = capturedUpdate();
        assertEquals(BigDecimal.valueOf(3.0), saved.getHours(), "合并现值后重算时长");
        assertEquals("overtime", saved.getKind());
        assertEquals(USER, saved.getUserId(), "userId 不可迁移");
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0), saved.getStartTime(), "未携带开始时间保持现值");
        assertEquals(3, saved.getRevision(), "cmd 无 revision 回退先读值");
        assertEquals(BigDecimal.ZERO, saved.getOvertimeRate(), "不经编辑改");
    }

    @Test
    void update_已驳回可改_agentId与compensatory与remark非空覆盖() {
        when(attRequestRepository.selectById(DOC)).thenReturn(overtimeDoc("rejected"));
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(attRequestRepository.updateById(any())).thenReturn(1);
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setId(DOC);
        cmd.setAgentId(7L);
        cmd.setCompensatory(true);
        cmd.setRemark("新备注");

        service.update(cmd);

        HrAttRequest saved = capturedUpdate();
        assertEquals(7L, saved.getAgentId());
        assertTrue(saved.getCompensatory());
        assertEquals("新备注", saved.getRemark());
    }

    @Test
    void update_null字段不改_附件空串归一空数组() {
        HrAttRequest exist = overtimeDoc("draft");
        exist.setAttachments("[{\"name\":\"a\",\"url\":\"u\"}]");
        exist.setAgentId(7L);
        when(attRequestRepository.selectById(DOC)).thenReturn(exist);
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(attRequestRepository.updateById(any())).thenReturn(1);
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setId(DOC);
        cmd.setAttachments("");

        service.update(cmd);

        HrAttRequest saved = capturedUpdate();
        assertEquals("[]", saved.getAttachments(), "空串归一 []");
        assertEquals(7L, saved.getAgentId(), "null 不改");
        assertFalse(saved.getCompensatory(), "null 不改");
        assertEquals("加班", saved.getReason(), "null 保持现值");
    }

    @Test
    void update_改类型为加班_丢弃假期类型() {
        HrAttRequest exist = overtimeDoc("draft");
        exist.setKind("leave");
        exist.setLeaveTypeId(TYPE);
        when(attRequestRepository.selectById(DOC)).thenReturn(exist);
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(leaveTypeRepository.selectById(TYPE)).thenReturn(leaveType("hour", false));
        when(attRequestRepository.updateById(any())).thenReturn(1);
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setId(DOC);
        cmd.setKind("overtime");

        service.update(cmd);

        HrAttRequest saved = capturedUpdate();
        assertEquals("overtime", saved.getKind());
        assertNull(saved.getLeaveTypeId(), "非请假单据不携带假期类型");
        verify(shiftResolver, never()).resolveShift(any(), anyString());
    }

    @Test
    void update_写回0行_冲突文案() {
        when(attRequestRepository.selectById(DOC)).thenReturn(overtimeDoc("draft"));
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(new HrEmployeeView());
        when(attRequestRepository.updateById(any())).thenReturn(0);
        HrAttRequestCmd cmd = new HrAttRequestCmd();
        cmd.setId(DOC);
        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }
}