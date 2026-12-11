package org.flowengine.hr.domain.attendance.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * HrShift 实体领域规则测试（自 HrShiftApplicationServiceImpl 收进的纯规则）。
 * 钉住：HH:mm 校验文案带原始入参、可选时刻空白=无午休、分钟缺省 0 负数拒绝、
 * 创建缺省、编辑补丁语义（空白不改/空串清空/null 不改）与 revision 回退。
 * 服务层端到端行为另见 HrShiftApplicationServiceImplTest / HrShiftRevisionFallbackTest。
 */
@Tag("dev")
class HrShiftTest {

    @Test
    void requireName_空白拒绝_返回trim() {
        assertEquals("请填写班次名称",
                assertThrows(ServiceException.class, () -> HrShift.requireName(null)).getMessage());
        assertEquals("请填写班次名称",
                assertThrows(ServiceException.class, () -> HrShift.requireName("  ")).getMessage());
        assertEquals("标准班", HrShift.requireName(" 标准班 "));
    }

    @Test
    void requireWorkWindow_任一空白拒绝() {
        assertEquals("请填写上下班时间",
                assertThrows(ServiceException.class, () -> HrShift.requireWorkWindow(null, "18:00")).getMessage());
        assertEquals("请填写上下班时间",
                assertThrows(ServiceException.class, () -> HrShift.requireWorkWindow("09:00", "  ")).getMessage());
        HrShift.requireWorkWindow("09:00", "18:00");
    }

    @Test
    void requireClock_合法trim_非法文案带原始入参() {
        assertEquals("09:00", HrShift.requireClock(" 09:00 ", "上班"));
        assertEquals("上班时间格式非法，应为 HH:mm：9:00",
                assertThrows(ServiceException.class, () -> HrShift.requireClock("9:00", "上班")).getMessage());
        assertEquals("下班时间格式非法，应为 HH:mm：25:00",
                assertThrows(ServiceException.class, () -> HrShift.requireClock("25:00", "下班")).getMessage());
        assertEquals("休息开始时间格式非法，应为 HH:mm：12:0",
                assertThrows(ServiceException.class, () -> HrShift.requireClock("12:0", "休息开始")).getMessage());
    }

    @Test
    void optionalClock_空白null无午休_非空必校验() {
        assertNull(HrShift.optionalClock(null, "休息开始"));
        assertNull(HrShift.optionalClock("  ", "休息开始"));
        assertEquals("12:00", HrShift.optionalClock("12:00", "休息开始"));
        assertEquals("休息结束时间格式非法，应为 HH:mm：13:0",
                assertThrows(ServiceException.class, () -> HrShift.optionalClock("13:0", "休息结束")).getMessage());
    }

    @Test
    void nonNegativeMinutes_缺省0_负数拒绝_显式保留() {
        assertEquals(0, HrShift.nonNegativeMinutes(null, "弹性分钟数"));
        assertEquals(15, HrShift.nonNegativeMinutes(15, "弹性分钟数"));
        assertEquals("弹性分钟数不能为负数",
                assertThrows(ServiceException.class, () -> HrShift.nonNegativeMinutes(-1, "弹性分钟数")).getMessage());
        assertEquals("迟到阈值不能为负数",
                assertThrows(ServiceException.class, () -> HrShift.nonNegativeMinutes(-1, "迟到阈值")).getMessage());
        assertEquals("早退阈值不能为负数",
                assertThrows(ServiceException.class, () -> HrShift.nonNegativeMinutes(-1, "早退阈值")).getMessage());
    }

    @Test
    void initForCreate_缺省与审计齐() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrShift shift = new HrShift();
        shift.initForCreate("9001", now);
        assertEquals("0", shift.getDelFlag());
        assertEquals(0, shift.getRevision());
        assertEquals("9001", shift.getCreateBy());
        assertEquals("9001", shift.getUpdateBy());
        assertEquals(now, shift.getCreateTime());
        assertEquals(now, shift.getUpdateTime());
    }

    @Test
    void applyUpdateFrom_空白不改_空串清空休息_null分钟不改() {
        HrShift exist = new HrShift();
        exist.setName("标准班").setWorkStart("09:00").setWorkEnd("18:00")
                .setFlexMinutes(30).setBreakStart("12:00").setBreakEnd("13:00")
                .setLateThreshold(30).setEarlyThreshold(10).setRevision(3);
        HrShift patch = new HrShift();
        patch.setName("  ");
        patch.setWorkStart("");
        patch.setBreakStart("");
        patch.setRemark("新备注");
        exist.applyUpdateFrom(patch);
        assertEquals("标准班", exist.getName());
        assertEquals("09:00", exist.getWorkStart());
        assertNull(exist.getBreakStart(), "空串=清空午休");
        assertEquals("13:00", exist.getBreakEnd(), "null=不改");
        assertEquals(30, exist.getFlexMinutes());
        assertEquals(30, exist.getLateThreshold());
        assertEquals(10, exist.getEarlyThreshold());
        assertEquals("新备注", exist.getRemark());
        assertEquals(3, exist.getRevision(), "null revision 回退先读值");
    }

    @Test
    void applyUpdateFrom_非空覆盖_trim与重校() {
        HrShift exist = new HrShift();
        exist.setName("标准班").setWorkStart("09:00").setWorkEnd("18:00").setRevision(3);
        HrShift patch = new HrShift();
        patch.setName(" 早班 ");
        patch.setWorkStart(" 08:00 ");
        patch.setFlexMinutes(0);
        patch.setRevision(7);
        exist.applyUpdateFrom(patch);
        assertEquals("早班", exist.getName());
        assertEquals("08:00", exist.getWorkStart());
        assertEquals(0, exist.getFlexMinutes());
        assertEquals(7, exist.getRevision(), "显式 revision 覆盖");

        HrShift bad = new HrShift();
        bad.setWorkEnd("18:0");
        assertEquals("下班时间格式非法，应为 HH:mm：18:0",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(bad)).getMessage());
        HrShift negative = new HrShift();
        negative.setLateThreshold(-1);
        assertEquals("迟到阈值不能为负数",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(negative)).getMessage());
    }

    @Test
    void markUpdated_只动更新审计() {
        LocalDateTime created = LocalDateTime.of(2026, 12, 1, 9, 0);
        LocalDateTime updated = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrShift shift = new HrShift();
        shift.initForCreate("9001", created);
        shift.markUpdated("9002", updated);
        assertEquals("9001", shift.getCreateBy());
        assertEquals(created, shift.getCreateTime());
        assertEquals("9002", shift.getUpdateBy());
        assertEquals(updated, shift.getUpdateTime());
    }
}