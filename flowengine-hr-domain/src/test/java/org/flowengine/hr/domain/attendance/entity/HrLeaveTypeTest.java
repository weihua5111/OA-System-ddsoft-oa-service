package org.flowengine.hr.domain.attendance.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HrLeaveType 实体领域规则测试（自 HrLeaveTypeApplicationServiceImpl 收进的纯规则）。
 * 钉住：minUnit 白名单与缺省 halfDay、payRatio 0~1 边界、布尔缺省（paid true/其余 false）、
 * 编辑补丁语义（空白不改、覆盖即重校）与 revision 回退。
 */
@Tag("dev")
class HrLeaveTypeTest {

    @Test
    void requireName_空白拒绝_返回trim() {
        assertEquals("请填写假期名称",
                assertThrows(ServiceException.class, () -> HrLeaveType.requireName(null)).getMessage());
        assertEquals("请填写假期名称",
                assertThrows(ServiceException.class, () -> HrLeaveType.requireName("  ")).getMessage());
        assertEquals("年假", HrLeaveType.requireName(" 年假 "));
    }

    @Test
    void defaultMinUnit_空白halfDay_显式保留() {
        assertEquals("halfDay", HrLeaveType.defaultMinUnit(null));
        assertEquals("halfDay", HrLeaveType.defaultMinUnit("  "));
        assertEquals("hour", HrLeaveType.defaultMinUnit("hour"));
    }

    @Test
    void requireMinUnit_白名单外拒绝() {
        HrLeaveType.requireMinUnit("halfDay");
        HrLeaveType.requireMinUnit("hour");
        assertEquals("最小请假单位非法，应为 halfDay/hour",
                assertThrows(ServiceException.class, () -> HrLeaveType.requireMinUnit("day")).getMessage());
    }

    @Test
    void requirePayRatio_边界0与1合法_越界拒绝() {
        HrLeaveType.requirePayRatio(BigDecimal.ZERO);
        HrLeaveType.requirePayRatio(BigDecimal.ONE);
        assertEquals("计薪比例须在 0~1 之间",
                assertThrows(ServiceException.class, () -> HrLeaveType.requirePayRatio(new BigDecimal("-0.1"))).getMessage());
        assertEquals("计薪比例须在 0~1 之间",
                assertThrows(ServiceException.class, () -> HrLeaveType.requirePayRatio(new BigDecimal("1.1"))).getMessage());
    }

    @Test
    void initForCreate_布尔缺省_paid_true其余false() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrLeaveType type = new HrLeaveType();
        type.initForCreate("9001", now);
        assertTrue(type.getPaid(), "paid 缺省 true");
        assertFalse(type.getNeedAttachment());
        assertFalse(type.getAnnualQuota());
        assertEquals("0", type.getDelFlag());
        assertEquals(0, type.getRevision());
        assertEquals("9001", type.getCreateBy());
        assertEquals(now, type.getCreateTime());

        HrLeaveType explicit = new HrLeaveType();
        explicit.setPaid(false).setNeedAttachment(true).setAnnualQuota(true);
        explicit.initForCreate("9001", now);
        assertFalse(explicit.getPaid(), "显式 false 不被缺省覆盖");
        assertTrue(explicit.getNeedAttachment());
        assertTrue(explicit.getAnnualQuota());
    }

    @Test
    void applyUpdateFrom_空白与null不改_revision回退() {
        HrLeaveType exist = new HrLeaveType();
        exist.setName("年假").setPaid(true).setPayRatio(BigDecimal.ONE)
                .setMinUnit("halfDay").setNeedAttachment(false).setAnnualQuota(true).setRevision(3);
        HrLeaveType patch = new HrLeaveType();
        patch.setName("  ");
        patch.setMinUnit("");
        patch.setRemark("新备注");
        exist.applyUpdateFrom(patch);
        assertEquals("年假", exist.getName());
        assertEquals("halfDay", exist.getMinUnit());
        assertTrue(exist.getPaid());
        assertEquals(BigDecimal.ONE, exist.getPayRatio());
        assertTrue(exist.getAnnualQuota());
        assertEquals("新备注", exist.getRemark());
        assertEquals(3, exist.getRevision());
    }

    @Test
    void applyUpdateFrom_覆盖即重校_显式false覆盖() {
        HrLeaveType exist = new HrLeaveType();
        exist.setName("年假").setPaid(true).setPayRatio(BigDecimal.ONE).setMinUnit("halfDay").setRevision(3);
        HrLeaveType badRatio = new HrLeaveType();
        badRatio.setPayRatio(new BigDecimal("1.5"));
        assertEquals("计薪比例须在 0~1 之间",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(badRatio)).getMessage());
        HrLeaveType badUnit = new HrLeaveType();
        badUnit.setMinUnit("day");
        assertEquals("最小请假单位非法，应为 halfDay/hour",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(badUnit)).getMessage());

        HrLeaveType patch = new HrLeaveType();
        patch.setName(" 事假 ");
        patch.setPaid(false);
        patch.setAnnualQuota(false);
        patch.setRevision(7);
        exist.applyUpdateFrom(patch);
        assertEquals("事假", exist.getName());
        assertFalse(exist.getPaid());
        assertFalse(exist.getAnnualQuota());
        assertEquals(7, exist.getRevision());
    }
}