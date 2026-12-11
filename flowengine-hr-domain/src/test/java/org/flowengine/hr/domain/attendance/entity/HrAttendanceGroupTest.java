package org.flowengine.hr.domain.attendance.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HrAttendanceGroup 实体领域规则测试（自 HrAttendanceGroupApplicationServiceImpl 收进的纯规则）。
 * 钉住：kind 白名单与缺省 fixed、JSON 整块空白归一 []、overtimeEnabled 缺省 false、
 * 编辑补丁语义（JSON 字段 null 不动/空串归一）与 revision 回退。
 */
@Tag("dev")
class HrAttendanceGroupTest {

    @Test
    void requireName_空白拒绝_返回trim() {
        assertEquals("请填写考勤组名称",
                assertThrows(ServiceException.class, () -> HrAttendanceGroup.requireName(null)).getMessage());
        assertEquals("请填写考勤组名称",
                assertThrows(ServiceException.class, () -> HrAttendanceGroup.requireName("  ")).getMessage());
        assertEquals("总部考勤组", HrAttendanceGroup.requireName(" 总部考勤组 "));
    }

    @Test
    void defaultKind_空白fixed_显式保留() {
        assertEquals("fixed", HrAttendanceGroup.defaultKind(null));
        assertEquals("fixed", HrAttendanceGroup.defaultKind("  "));
        assertEquals("scheduled", HrAttendanceGroup.defaultKind("scheduled"));
    }

    @Test
    void requireKind_白名单外拒绝() {
        HrAttendanceGroup.requireKind("fixed");
        HrAttendanceGroup.requireKind("scheduled");
        HrAttendanceGroup.requireKind("free");
        assertEquals("考勤制度非法，应为 fixed/scheduled/free",
                assertThrows(ServiceException.class, () -> HrAttendanceGroup.requireKind("flex")).getMessage());
    }

    @Test
    void normalizeJsonArray_空白归一空数组_显式保留() {
        assertEquals("[]", HrAttendanceGroup.normalizeJsonArray(null));
        assertEquals("[]", HrAttendanceGroup.normalizeJsonArray("  "));
        assertEquals("[1,2]", HrAttendanceGroup.normalizeJsonArray("[1,2]"));
    }

    @Test
    void initForCreate_JSON归一_加班false_审计齐() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrAttendanceGroup group = new HrAttendanceGroup();
        group.setMemberIds("  ");
        group.initForCreate("9001", now);
        assertEquals("[]", group.getMemberIds());
        assertEquals("[]", group.getDeptIds());
        assertFalse(group.getOvertimeEnabled());
        assertEquals("0", group.getDelFlag());
        assertEquals(0, group.getRevision());
        assertEquals("9001", group.getCreateBy());
        assertEquals(now, group.getCreateTime());

        HrAttendanceGroup explicit = new HrAttendanceGroup();
        explicit.setMemberIds("[1,2]").setDeptIds("[10]").setOvertimeEnabled(true);
        explicit.initForCreate("9001", now);
        assertEquals("[1,2]", explicit.getMemberIds());
        assertEquals("[10]", explicit.getDeptIds());
        assertTrue(explicit.getOvertimeEnabled());
    }

    @Test
    void applyUpdateFrom_空白不改_JSON空串归一_null不动() {
        HrAttendanceGroup exist = new HrAttendanceGroup();
        exist.setName("总部考勤组").setKind("fixed").setMemberIds("[1,2]").setDeptIds("[10]")
                .setShiftId(2L).setOvertimeEnabled(true).setRevision(3);
        HrAttendanceGroup patch = new HrAttendanceGroup();
        patch.setName("  ");
        patch.setKind("");
        patch.setMemberIds("");
        patch.setRemark("新备注");
        exist.applyUpdateFrom(patch);
        assertEquals("总部考勤组", exist.getName());
        assertEquals("fixed", exist.getKind());
        assertEquals("[]", exist.getMemberIds(), "空串归一 []");
        assertEquals("[10]", exist.getDeptIds(), "null 不动");
        assertEquals(2L, exist.getShiftId());
        assertTrue(exist.getOvertimeEnabled());
        assertEquals("新备注", exist.getRemark());
        assertEquals(3, exist.getRevision());
    }

    @Test
    void applyUpdateFrom_kind覆盖即重校_显式覆盖() {
        HrAttendanceGroup exist = new HrAttendanceGroup();
        exist.setKind("fixed").setOvertimeEnabled(true).setRevision(3);
        HrAttendanceGroup bad = new HrAttendanceGroup();
        bad.setKind("flex");
        assertEquals("考勤制度非法，应为 fixed/scheduled/free",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(bad)).getMessage());

        HrAttendanceGroup patch = new HrAttendanceGroup();
        patch.setKind("free");
        patch.setOvertimeEnabled(false);
        patch.setShiftId(9L);
        patch.setRevision(7);
        exist.applyUpdateFrom(patch);
        assertEquals("free", exist.getKind());
        assertFalse(exist.getOvertimeEnabled());
        assertEquals(9L, exist.getShiftId());
        assertEquals(7, exist.getRevision());
    }
}