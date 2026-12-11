package org.flowengine.hr.domain.attendance.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HrAttRequest 实体领域规则测试（自 HrAttRequestApplicationServiceImpl 收进的纯规则）。
 * 钉住：kind 白名单、状态门判定（文案由调用方给出）、
 * 创建缺省（leaveTypeId 仅请假携带/overtimeRate 0/compensatory false/draft）、
 * 编辑补丁语义（合并整块覆盖、agentId/compensatory/remark null 不动、不碰 userId/审批字段）。
 * 附件 JSON 非空判定依赖 JsonUtils（需 Spring 容器）留应用层，见 HrAttRequestCreateUpdateRuleTest；
 * 时长模型 requestHours/requestModelError 仍在 AttendanceRules（见 AttendanceRulesTest）。
 */
@Tag("dev")
class HrAttRequestTest {

    @Test
    void requireKindSelected_空白拒绝() {
        assertEquals("请选择单据类型",
                assertThrows(ServiceException.class, () -> HrAttRequest.requireKindSelected(null)).getMessage());
        assertEquals("请选择单据类型",
                assertThrows(ServiceException.class, () -> HrAttRequest.requireKindSelected("  ")).getMessage());
        HrAttRequest.requireKindSelected("leave");
    }

    @Test
    void requireKind_白名单外拒绝() {
        for (String kind : new String[]{"leave", "businessTrip", "outing", "overtime", "punchFix"}) {
            HrAttRequest.requireKind(kind);
        }
        assertEquals("单据类型非法，应为 leave/businessTrip/outing/overtime/punchFix",
                assertThrows(ServiceException.class, () -> HrAttRequest.requireKind("travel")).getMessage());
    }

    @Test
    void requireUser_null拒绝() {
        assertEquals("请选择员工",
                assertThrows(ServiceException.class, () -> HrAttRequest.requireUser(null)).getMessage());
        HrAttRequest.requireUser(1L);
    }

    @Test
    void needsShift_请假出差外出消费班次_加班补卡不消费() {
        assertTrue(HrAttRequest.needsShift("leave"));
        assertTrue(HrAttRequest.needsShift("businessTrip"));
        assertTrue(HrAttRequest.needsShift("outing"));
        assertFalse(HrAttRequest.needsShift("overtime"));
        assertFalse(HrAttRequest.needsShift("punchFix"));
    }

    @Test
    void normalizeAttachments_空白归一空数组() {
        assertEquals("[]", HrAttRequest.normalizeAttachments(null));
        assertEquals("[]", HrAttRequest.normalizeAttachments("  "));
        assertEquals("[{\"name\":\"a\",\"url\":\"u\"}]",
                HrAttRequest.normalizeAttachments("[{\"name\":\"a\",\"url\":\"u\"}]"));
    }

    @Test
    void dateOf_取前10字符_不足返回null() {
        assertNull(HrAttRequest.dateOf(null));
        assertNull(HrAttRequest.dateOf("2026-12"));
        assertEquals("2026-12-14", HrAttRequest.dateOf("2026-12-14 09:00"));
        assertEquals("2026-12-14", HrAttRequest.dateOf("2026-12-14 09:00:00"));
    }

    @Test
    void isEditable_仅草稿与已驳回() {
        for (String status : new String[]{"draft", "rejected"}) {
            HrAttRequest doc = new HrAttRequest();
            doc.setApprovalStatus(status);
            assertTrue(doc.isEditable(), status + " 可编辑");
        }
        for (String status : new String[]{"pending", "approved", "effected", "cancelled", null}) {
            HrAttRequest doc = new HrAttRequest();
            doc.setApprovalStatus(status);
            assertFalse(doc.isEditable(), status + " 冻结");
        }
    }

    @Test
    void initForCreate_请假携带假期类型_其余丢弃() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrAttRequest leave = new HrAttRequest();
        leave.setKind("leave").setLeaveTypeId(2L);
        leave.initForCreate("9001", now);
        assertEquals(2L, leave.getLeaveTypeId());
        assertEquals("draft", leave.getApprovalStatus());
        assertEquals(BigDecimal.ZERO, leave.getOvertimeRate(), "创建态加班倍率恒 0");
        assertFalse(leave.getCompensatory(), "compensatory 缺省 false");
        assertEquals("0", leave.getDelFlag());
        assertEquals(0, leave.getRevision());
        assertEquals("9001", leave.getCreateBy());
        assertEquals("9001", leave.getUpdateBy());
        assertEquals(now, leave.getCreateTime());
        assertEquals(now, leave.getUpdateTime());

        HrAttRequest overtime = new HrAttRequest();
        overtime.setKind("overtime").setLeaveTypeId(2L).setCompensatory(true);
        overtime.initForCreate("9001", now);
        assertNull(overtime.getLeaveTypeId(), "非请假单据不携带假期类型");
        assertTrue(overtime.getCompensatory(), "显式 true 保留");
    }

    @Test
    void applyUpdateFrom_合并整块覆盖_leaveTypeId仅请假携带() {
        HrAttRequest exist = new HrAttRequest();
        exist.setKind("leave").setUserId(1L).setLeaveTypeId(2L)
                .setApprovalStatus("draft").setOvertimeRate(BigDecimal.ZERO).setRevision(3);
        LocalDateTime start = LocalDateTime.of(2026, 12, 12, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 12, 13, 0);
        HrAttRequest patch = new HrAttRequest();
        patch.setKind("overtime").setLeaveTypeId(2L)
                .setStartTime(start).setEndTime(end).setHours(BigDecimal.valueOf(3))
                .setReason("加班").setAttachments("[]").setRevision(7);
        exist.applyUpdateFrom(patch);
        assertEquals("overtime", exist.getKind());
        assertNull(exist.getLeaveTypeId(), "改类型为非请假即丢弃假期类型");
        assertEquals(start, exist.getStartTime());
        assertEquals(end, exist.getEndTime());
        assertEquals(BigDecimal.valueOf(3), exist.getHours());
        assertEquals("加班", exist.getReason());
        assertEquals("[]", exist.getAttachments());
        assertEquals(7, exist.getRevision());
        assertEquals(1L, exist.getUserId(), "userId 不碰");
        assertEquals("draft", exist.getApprovalStatus(), "审批字段不碰");
        assertEquals(BigDecimal.ZERO, exist.getOvertimeRate(), "overtimeRate 不经编辑改");
    }

    @Test
    void applyUpdateFrom_agentId与compensatory与remark_null不动() {
        HrAttRequest exist = new HrAttRequest();
        exist.setKind("overtime").setAgentId(7L).setCompensatory(true).setRemark("旧备注").setRevision(3);
        HrAttRequest patch = new HrAttRequest();
        patch.setKind("overtime");
        exist.applyUpdateFrom(patch);
        assertEquals(7L, exist.getAgentId());
        assertTrue(exist.getCompensatory());
        assertEquals("旧备注", exist.getRemark());
        assertEquals(3, exist.getRevision(), "null revision 回退先读值");

        HrAttRequest patch2 = new HrAttRequest();
        patch2.setKind("overtime").setAgentId(8L).setCompensatory(false).setRemark("新备注");
        exist.applyUpdateFrom(patch2);
        assertEquals(8L, exist.getAgentId());
        assertFalse(exist.getCompensatory());
        assertEquals("新备注", exist.getRemark());
    }
}