package org.flowengine.crm.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 线索实体纯规则测试：枚举白名单的顺序与文案逐字、创建公海判定、
 * 转客户 / 领取守卫、归属变更、转客户标记与派生新客户的全部分支。
 * 与应用层 LeadPureRuleBehaviorLockTest 互为表里：
 * 那边锁公共入口的当前行为，这边锁规则本体的全部分支（含入口到不了的标志位脏值分支）。
 */
@Tag("dev")
class FeCrmLeadTest {

    private FeCrmLead lead() {
        return new FeCrmLead()
                .setLeadName("测试线索")
                .setCustomerName("测试客户")
                .setSource("phone")
                .setStatus("new")
                .setLevel(3)
                .setIndustry("制造")
                .setCity("上海")
                .setOwnerId(7001L)
                .setOwnerName("张三")
                .setDeptId(3001L)
                .setIsPublic("0")
                .setRemark("线索备注");
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 枚举白名单 ----------

    void 枚举校验_全空放行() {
        assertDoesNotThrow(() -> {
            new FeCrmLead().validateEnums();
        });
    }

    void 枚举校验_合法取值放行() {
        assertDoesNotThrow(() -> {
            lead().validateEnums();
            lead().setStatus("converted").setLevel(5).setIsPublic("1").validateEnums();
        });
    }

    @Test
    void 枚举校验_非法状态_文案逐字() {
        assertEquals("线索状态取值不合法",
                messageOf(() -> lead().setStatus("bogus").validateEnums()));
    }

    @Test
    void 枚举校验_非法星级_文案逐字() {
        assertEquals("线索星级只能是 1~5",
                messageOf(() -> lead().setLevel(9).validateEnums()));
    }

    @Test
    void 枚举校验_星级越界0与6_文案逐字() {
        assertEquals("线索星级只能是 1~5", messageOf(() -> lead().setLevel(0).validateEnums()));
        assertEquals("线索星级只能是 1~5", messageOf(() -> lead().setLevel(6).validateEnums()));
    }

    @Test
    void 枚举校验_公海标记脏值_文案逐字() {
        assertEquals("公共线索标记只能是 0 或 1",
                messageOf(() -> lead().setIsPublic("x").validateEnums()));
    }

    @Test
    void 枚举校验_状态先于星级() {
        assertEquals("线索状态取值不合法",
                messageOf(() -> lead().setStatus("bogus").setLevel(9).validateEnums()));
    }

    @Test
    void 枚举校验_星级先于公海标记() {
        assertEquals("线索星级只能是 1~5",
                messageOf(() -> lead().setLevel(9).setIsPublic("x").validateEnums()));
    }

    // ---------- 创建公海判定 ----------

    @Test
    void 公海判定_未指定归属人_入公海() {
        assertEquals("1", FeCrmLead.resolveCreatePublicFlag(null, null));
        assertEquals("1", FeCrmLead.resolveCreatePublicFlag(null, false));
        assertEquals("1", FeCrmLead.resolveCreatePublicFlag(null, true));
    }

    @Test
    void 公海判定_指定归属人未传标记_私有() {
        assertEquals("0", FeCrmLead.resolveCreatePublicFlag(8002L, null));
    }

    @Test
    void 公海判定_指定归属人显式公海_以入参为准() {
        assertEquals("1", FeCrmLead.resolveCreatePublicFlag(8002L, true));
    }

    @Test
    void 公海判定_指定归属人显式私有_私有() {
        assertEquals("0", FeCrmLead.resolveCreatePublicFlag(8002L, false));
    }

    // ---------- 转客户守卫 ----------

    @Test
    void 转客户守卫_已转客户_报不能重复转换() {
        assertEquals("该线索已转客户，不能重复转换",
                messageOf(() -> lead().setStatus("converted").requireConvertible()));
    }

    void 转客户守卫_其它状态放行() {
        assertDoesNotThrow(() -> {
            lead().setStatus("new").requireConvertible();
            lead().setStatus("following").requireConvertible();
            lead().setStatus("invalid").requireConvertible();
            lead().setStatus(null).requireConvertible();
        });
    }

    // ---------- 领取守卫 ----------

    void 领取守卫_公共线索放行() {
        assertDoesNotThrow(() -> {
            lead().setIsPublic("1").requireClaimable();
        });
    }

    @Test
    void 领取守卫_非公共_报无法领取() {
        assertEquals("该线索不是公共线索，无法领取",
                messageOf(() -> lead().setIsPublic("0").requireClaimable()));
        assertEquals("该线索不是公共线索，无法领取",
                messageOf(() -> lead().setIsPublic(null).requireClaimable()));
        assertEquals("该线索不是公共线索，无法领取",
                messageOf(() -> lead().setIsPublic("x").requireClaimable()));
    }

    // ---------- 归属变更 ----------

    @Test
    void 归属变更_写三件套并移出公海() {
        FeCrmLead lead = lead().setIsPublic("1");
        lead.applyOwnerChange(8002L, "李四", 3002L);
        assertEquals(8002L, lead.getOwnerId());
        assertEquals("李四", lead.getOwnerName());
        assertEquals(3002L, lead.getDeptId());
        assertEquals("0", lead.getIsPublic());
    }

    @Test
    void 归属变更_名称部门为null_原样置空() {
        FeCrmLead lead = lead();
        lead.applyOwnerChange(8002L, null, null);
        assertEquals(8002L, lead.getOwnerId());
        assertNull(lead.getOwnerName());
        assertNull(lead.getDeptId());
        assertEquals("0", lead.getIsPublic());
    }

    // ---------- 转客户标记 ----------

    @Test
    void 转客户标记_返回旧状态并回填转换痕迹() {
        FeCrmLead lead = lead().setStatus("following");
        String oldStatus = lead.markConverted(500L);
        assertEquals("following", oldStatus);
        assertEquals("converted", lead.getStatus());
        assertEquals(500L, lead.getConvertedCustomerId());
        assertNotNull(lead.getConvertTime());
    }

    @Test
    void 转客户标记_旧状态为null_返回null() {
        FeCrmLead lead = lead().setStatus(null);
        assertNull(lead.markConverted(500L));
        assertEquals("converted", lead.getStatus());
    }

    // ---------- 派生新客户 ----------

    @Test
    void 派生客户_全量缺省与归属沿用() {
        FeCrmCustomer customer = lead().toNewCustomer();
        assertTrue(customer.getCustomerNo().startsWith("KH"));
        assertEquals("测试客户", customer.getCustomerName());
        assertEquals("enterprise", customer.getCustomerType());
        assertEquals("phone", customer.getSource());
        assertEquals(3, customer.getLevel());
        assertEquals("potential", customer.getStatus());
        assertEquals("制造", customer.getIndustry());
        assertEquals("上海", customer.getCity());
        assertEquals(7001L, customer.getOwnerId());
        assertEquals("张三", customer.getOwnerName());
        assertEquals(3001L, customer.getDeptId());
        assertEquals("[]", customer.getTeam());
        assertEquals("0", customer.getIsPublic());
        assertEquals("0", customer.getIsKey());
        assertEquals("0", customer.getProtectFlag());
        assertEquals(0, customer.getFollowupCount());
        assertEquals(0, customer.getDealCount());
        assertEquals(BigDecimal.ZERO, customer.getTotalAmount());
        assertEquals("线索备注", customer.getRemark());
        assertEquals("0", customer.getDelFlag());
    }

    @Test
    void 派生客户_客户名为空_回落线索名() {
        FeCrmCustomer customer = lead().setCustomerName(null).toNewCustomer();
        assertEquals("测试线索", customer.getCustomerName());
    }

    @Test
    void 派生客户_客户名空白_回落线索名() {
        FeCrmCustomer customer = lead().setCustomerName("   ").toNewCustomer();
        assertEquals("测试线索", customer.getCustomerName());
    }

    @Test
    void 派生客户_星级为空_默认三星() {
        FeCrmCustomer customer = lead().setLevel(null).toNewCustomer();
        assertEquals(3, customer.getLevel());
    }

    @Test
    void 派生客户_星级非空_沿用线索星级() {
        FeCrmCustomer customer = lead().setLevel(5).toNewCustomer();
        assertEquals(5, customer.getLevel());
    }

    @Test
    void 派生客户_每次生成独立编号() {
        String no1 = lead().toNewCustomer().getCustomerNo();
        String no2 = lead().toNewCustomer().getCustomerNo();
        assertTrue(no1.startsWith("KH"));
        assertTrue(no2.startsWith("KH"));
        assertNotEquals(no1, no2);
    }
}