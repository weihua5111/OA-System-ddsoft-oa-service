package org.flowengine.crm.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 联系人实体纯规则测试：关键联系人标志白名单的文案逐字、
 * 冗余客户名以客户主数据为准（含客户为 null 不覆盖、客户名为 null 覆盖为 null 的边界）。
 * 与应用层 ContactPureRuleBehaviorLockTest 互为表里。
 */
@Tag("dev")
class FeCrmContactTest {

    private FeCrmContact contact() {
        return new FeCrmContact()
                .setContactName("测试联系人")
                .setCustomerName("入参客户名")
                .setIsKey("0");
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 标志白名单 ----------

    void 标志校验_全空放行() {
        assertDoesNotThrow(() -> {
            new FeCrmContact().validateEnums();
        });
    }

    void 标志校验_0与1放行() {
        assertDoesNotThrow(() -> {
            contact().setIsKey("0").validateEnums();
            contact().setIsKey("1").validateEnums();
        });
    }

    @Test
    void 标志校验_脏值_文案逐字() {
        assertEquals("关键联系人标记只能是 0 或 1",
                messageOf(() -> contact().setIsKey("x").validateEnums()));
        assertEquals("关键联系人标记只能是 0 或 1",
                messageOf(() -> contact().setIsKey("2").validateEnums()));
    }

    // ---------- 冗余客户名 ----------

    @Test
    void 冗余客户名_客户为null_保留原值() {
        FeCrmContact contact = contact();
        contact.applyCustomerName(null);
        assertEquals("入参客户名", contact.getCustomerName());
    }

    @Test
    void 冗余客户名_以客户主数据覆盖() {
        FeCrmContact contact = contact();
        contact.applyCustomerName(new FeCrmCustomer().setCustomerName("主数据客户名"));
        assertEquals("主数据客户名", contact.getCustomerName());
    }

    @Test
    void 冗余客户名_客户名为null_覆盖为null() {
        FeCrmContact contact = contact();
        contact.applyCustomerName(new FeCrmCustomer().setCustomerName(null));
        assertNull(contact.getCustomerName());
    }
}