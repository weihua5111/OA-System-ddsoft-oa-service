package org.flowengine.crm.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 客户实体纯规则测试：枚举白名单的顺序与文案逐字、保护期起始日落定、
 * 保护期守卫的到期日边界、流失时间维护、可删范围判定。
 * 与应用层 CustomerPureRuleBehaviorLockTest 互为表里：
 * 那边锁公共入口的当前行为，这边锁规则本体的全部分支（含入口到不了的标志位脏值分支）。
 */
@Tag("dev")
class FeCrmCustomerTest {

    private FeCrmCustomer customer() {
        return new FeCrmCustomer()
                .setCustomerType("enterprise")
                .setStatus("potential")
                .setLevel(3)
                .setIsPublic("0")
                .setIsKey("0")
                .setProtectFlag("0")
                .setIsTrash("0");
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 枚举白名单 ----------

    void 枚举校验_全空放行() {
        assertDoesNotThrow(() -> {
            new FeCrmCustomer().validateEnums();
        });
    }

    void 枚举校验_合法取值放行() {
        assertDoesNotThrow(() -> {
            customer().validateEnums();
            customer().setCustomerType("individual").setStatus("lost").setLevel(5).validateEnums();
        });
    }

    @Test
    void 枚举校验_非法类型_文案逐字() {
        assertEquals("客户类型取值不合法",
                messageOf(() -> customer().setCustomerType("bogus").validateEnums()));
    }

    @Test
    void 枚举校验_非法状态_文案逐字() {
        assertEquals("客户状态取值不合法",
                messageOf(() -> customer().setStatus("bogus").validateEnums()));
    }

    @Test
    void 枚举校验_类型先于状态() {
        assertEquals("客户类型取值不合法",
                messageOf(() -> customer().setCustomerType("bogus").setStatus("bogus").validateEnums()));
    }

    @Test
    void 枚举校验_状态先于星级() {
        assertEquals("客户状态取值不合法",
                messageOf(() -> customer().setStatus("bogus").setLevel(9).validateEnums()));
    }

    @Test
    void 枚举校验_星级先于公海标记() {
        assertEquals("客户星级只能是 1~5",
                messageOf(() -> customer().setLevel(9).setIsPublic("x").validateEnums()));
    }

    @Test
    void 枚举校验_公海先于重点() {
        assertEquals("公海标记只能是 0 或 1",
                messageOf(() -> customer().setIsPublic("x").setIsKey("x").validateEnums()));
    }

    @Test
    void 枚举校验_重点先于保护() {
        assertEquals("重点客户标记只能是 0 或 1",
                messageOf(() -> customer().setIsKey("x").setProtectFlag("x").validateEnums()));
    }

    @Test
    void 枚举校验_星级边界_1与5放行_0与6拒绝() {
        customer().setLevel(1).validateEnums();
        customer().setLevel(5).validateEnums();
        assertEquals("客户星级只能是 1~5", messageOf(() -> customer().setLevel(0).validateEnums()));
        assertEquals("客户星级只能是 1~5", messageOf(() -> customer().setLevel(6).validateEnums()));
    }

    @Test
    void 枚举校验_保护标记脏值_文案逐字() {
        assertEquals("客户保护标记只能是 0 或 1",
                messageOf(() -> customer().setProtectFlag("x").validateEnums()));
    }

    // ---------- 保护期起始日 ----------

    @Test
    void 保护起始日_关保护_即使显式传值也清空() {
        FeCrmCustomer c = customer().setProtectFlag("0")
                .setProtectStartDate(LocalDate.of(2026, 1, 1));
        assertNull(c.resolveProtectStart(LocalDate.of(2026, 10, 1)));
    }

    @Test
    void 保护起始日_开保护显式传值_以客户端为准() {
        FeCrmCustomer c = customer().setProtectFlag("1")
                .setProtectStartDate(LocalDate.of(2026, 1, 1));
        assertEquals(LocalDate.of(2026, 10, 1), c.resolveProtectStart(LocalDate.of(2026, 10, 1)));
    }

    @Test
    void 保护起始日_开保护且已有起始日_沿用原值() {
        FeCrmCustomer c = customer().setProtectFlag("1")
                .setProtectStartDate(LocalDate.of(2026, 1, 1));
        assertEquals(LocalDate.of(2026, 1, 1), c.resolveProtectStart(null));
    }

    @Test
    void 保护起始日_开保护无历史_默认今天() {
        FeCrmCustomer c = customer().setProtectFlag("1");
        assertEquals(LocalDate.now(), c.resolveProtectStart(null));
    }

    // ---------- 保护期守卫 ----------

    void 保护守卫_保护位关闭_即使有未来到期日也放行() {
        assertDoesNotThrow(() -> {
            customer().setProtectFlag("0")
                    .setProtectExpireDate(LocalDate.now().plusYears(1))
                    .requireNotProtected("删除");
        });
    }

    void 保护守卫_未写到期日_不在保护期() {
        assertDoesNotThrow(() -> {
            customer().setProtectFlag("1").requireNotProtected("删除");
        });
    }

    void 保护守卫_到期日是昨天_不再保护() {
        assertDoesNotThrow(() -> {
            customer().setProtectFlag("1")
                    .setProtectExpireDate(LocalDate.now().minusDays(1))
                    .requireNotProtected("删除");
        });
    }

    @Test
    void 保护守卫_到期日是今天_仍在保护且文案带日期() {
        FeCrmCustomer c = customer().setProtectFlag("1")
                .setProtectExpireDate(LocalDate.now());
        assertEquals("客户处于保护期（至 " + LocalDate.now() + "），不能删除",
                messageOf(() -> c.requireNotProtected("删除")));
    }

    @Test
    void 保护守卫_动作名由调用方给出_逐字拼接() {
        FeCrmCustomer c = customer().setProtectFlag("1")
                .setProtectExpireDate(LocalDate.of(2027, 6, 30));
        assertEquals("客户处于保护期（至 2027-06-30），不能转移",
                messageOf(() -> c.requireNotProtected("转移")));
        assertEquals("客户处于保护期（至 2027-06-30），不能移入公海",
                messageOf(() -> c.requireNotProtected("移入公海")));
        assertEquals("客户处于保护期（至 2027-06-30），不能移入垃圾池",
                messageOf(() -> c.requireNotProtected("移入垃圾池")));
        assertEquals("客户处于保护期（至 2027-06-30），不能合并",
                messageOf(() -> c.requireNotProtected("合并")));
    }

    // ---------- 流失时间 ----------

    @Test
    void 流失时间_转为已流失_记下当前时间() {
        FeCrmCustomer c = customer().setStatus("lost");
        LocalDateTime before = LocalDateTime.now();
        c.applyLostTime("potential");
        assertNotNull(c.getLostTime());
        assertFalse(c.getLostTime().isBefore(before));
        assertFalse(c.getLostTime().isAfter(LocalDateTime.now()));
    }

    @Test
    void 流失时间_已流失改已流失_保留原值() {
        FeCrmCustomer c = customer().setStatus("lost")
                .setLostTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        c.applyLostTime("lost");
        assertEquals(LocalDateTime.of(2026, 1, 1, 8, 0), c.getLostTime());
    }

    @Test
    void 流失时间_已流失改回其它_清空() {
        FeCrmCustomer c = customer().setStatus("active")
                .setLostTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        c.applyLostTime("lost");
        assertNull(c.getLostTime());
    }

    @Test
    void 流失时间_非流失间的变更_不触碰既有值() {
        FeCrmCustomer c = customer().setStatus("following")
                .setLostTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        c.applyLostTime("potential");
        assertEquals(LocalDateTime.of(2026, 1, 1, 8, 0), c.getLostTime());
    }

    // ---------- 可删范围 ----------

    void 可删判定_已流失非公海_放行() {
        assertDoesNotThrow(() -> {
            customer().setStatus("lost").requireDeletable();
        });
    }

    void 可删判定_垃圾池成员即使状态潜在_放行() {
        assertDoesNotThrow(() -> {
            customer().setIsTrash("1").requireDeletable();
        });
    }

    @Test
    void 可删判定_活跃客户_报错带状态中文名() {
        assertEquals("只有垃圾客户可以删除，该客户当前状态为「成交客户」",
                messageOf(() -> customer().setStatus("active").requireDeletable()));
    }

    @Test
    void 可删判定_未知状态码_报错带原始码() {
        assertEquals("只有垃圾客户可以删除，该客户当前状态为「weird」",
                messageOf(() -> customer().setStatus("weird").requireDeletable()));
    }

    @Test
    void 可删判定_状态为空_报未知() {
        assertEquals("只有垃圾客户可以删除，该客户当前状态为「未知」",
                messageOf(() -> customer().setStatus(null).requireDeletable()));
    }

    @Test
    void 可删判定_已流失但在公海_报公海不可删() {
        assertEquals("公海中的客户不可删除",
                messageOf(() -> customer().setStatus("lost").setIsPublic("1").requireDeletable()));
    }

    @Test
    void 可删判定_垃圾池但在公海_报公海不可删() {
        assertEquals("公海中的客户不可删除",
                messageOf(() -> customer().setIsTrash("1").setIsPublic("1").requireDeletable()));
    }

    @Test
    void 可删判定_垃圾判定先于公海判定() {
        assertEquals("只有垃圾客户可以删除，该客户当前状态为「跟进中」",
                messageOf(() -> customer().setStatus("following").setIsPublic("1").requireDeletable()));
    }
}