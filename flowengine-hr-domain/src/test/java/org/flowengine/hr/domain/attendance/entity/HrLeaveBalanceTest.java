package org.flowengine.hr.domain.attendance.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * HrLeaveBalance 实体领域规则测试（自 HrLeaveBalanceApplicationServiceImpl 收进的纯规则）。
 * 钉住：发放三元组必填顺序、年度 1970~2100 边界、天数缺省 0.00 与 scale2 HALF_UP、负数拒绝、
 * 编辑不碰归属三元组。重复发放查重需仓储，留在应用层。
 */
@Tag("dev")
class HrLeaveBalanceTest {

    @Test
    void requireGrantTarget_必填顺序员工类型年度() {
        assertEquals("请选择员工",
                assertThrows(ServiceException.class, () -> HrLeaveBalance.requireGrantTarget(null, null, null)).getMessage());
        assertEquals("请选择假期类型",
                assertThrows(ServiceException.class, () -> HrLeaveBalance.requireGrantTarget(1L, null, null)).getMessage());
        assertEquals("请填写额度年度",
                assertThrows(ServiceException.class, () -> HrLeaveBalance.requireGrantTarget(1L, 2L, null)).getMessage());
    }

    @Test
    void requireGrantTarget_年度边界1970与2100合法() {
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> HrLeaveBalance.requireGrantTarget(1L, 2L, 1969)).getMessage());
        assertEquals("年度须为有效年份",
                assertThrows(ServiceException.class, () -> HrLeaveBalance.requireGrantTarget(1L, 2L, 2101)).getMessage());
        HrLeaveBalance.requireGrantTarget(1L, 2L, 1970);
        HrLeaveBalance.requireGrantTarget(1L, 2L, 2100);
    }

    @Test
    void nonNegativeDays_缺省0scale2_负数拒绝_HALF_UP() {
        assertEquals(new BigDecimal("0.00"), HrLeaveBalance.nonNegativeDays(null, "年度额度"));
        assertEquals(new BigDecimal("2.00"), HrLeaveBalance.nonNegativeDays(new BigDecimal("2"), "年度额度"));
        assertEquals(new BigDecimal("1.01"), HrLeaveBalance.nonNegativeDays(new BigDecimal("1.005"), "年度额度"));
        assertEquals("年度额度不能为负数",
                assertThrows(ServiceException.class,
                        () -> HrLeaveBalance.nonNegativeDays(new BigDecimal("-1"), "年度额度")).getMessage());
        assertEquals("已使用不能为负数",
                assertThrows(ServiceException.class,
                        () -> HrLeaveBalance.nonNegativeDays(new BigDecimal("-1"), "已使用")).getMessage());
        assertEquals("冻结不能为负数",
                assertThrows(ServiceException.class,
                        () -> HrLeaveBalance.nonNegativeDays(new BigDecimal("-1"), "冻结")).getMessage());
    }

    @Test
    void initForCreate_缺省与审计齐() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 10, 0);
        HrLeaveBalance balance = new HrLeaveBalance();
        balance.initForCreate("9001", now);
        assertEquals("0", balance.getDelFlag());
        assertEquals(0, balance.getRevision());
        assertEquals("9001", balance.getCreateBy());
        assertEquals("9001", balance.getUpdateBy());
        assertEquals(now, balance.getCreateTime());
        assertEquals(now, balance.getUpdateTime());
    }

    @Test
    void applyUpdateFrom_归属三元组不碰_null天数不改() {
        HrLeaveBalance exist = new HrLeaveBalance();
        exist.setUserId(1L).setLeaveTypeId(2L).setYear(2026)
                .setQuota(new BigDecimal("5.00")).setUsed(new BigDecimal("1.00"))
                .setFrozen(new BigDecimal("0.50")).setRevision(3);
        HrLeaveBalance patch = new HrLeaveBalance();
        patch.setUserId(999L);
        patch.setLeaveTypeId(999L);
        patch.setYear(1999);
        patch.setRemark("新备注");
        exist.applyUpdateFrom(patch);
        assertEquals(1L, exist.getUserId());
        assertEquals(2L, exist.getLeaveTypeId());
        assertEquals(2026, exist.getYear());
        assertEquals(new BigDecimal("5.00"), exist.getQuota());
        assertEquals(new BigDecimal("1.00"), exist.getUsed());
        assertEquals(new BigDecimal("0.50"), exist.getFrozen());
        assertEquals("新备注", exist.getRemark());
        assertEquals(3, exist.getRevision());
    }

    @Test
    void applyUpdateFrom_非空天数重校并scale2_revision覆盖() {
        HrLeaveBalance exist = new HrLeaveBalance();
        exist.setQuota(new BigDecimal("5.00")).setRevision(3);
        HrLeaveBalance negative = new HrLeaveBalance();
        negative.setQuota(new BigDecimal("-0.5"));
        assertEquals("年度额度不能为负数",
                assertThrows(ServiceException.class, () -> exist.applyUpdateFrom(negative)).getMessage());

        HrLeaveBalance patch = new HrLeaveBalance();
        patch.setQuota(new BigDecimal("10.005"));
        patch.setRevision(7);
        exist.applyUpdateFrom(patch);
        assertEquals(new BigDecimal("10.01"), exist.getQuota());
        assertEquals(7, exist.getRevision());
    }
}