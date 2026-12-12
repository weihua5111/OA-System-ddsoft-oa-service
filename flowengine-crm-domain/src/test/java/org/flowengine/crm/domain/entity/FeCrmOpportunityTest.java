package org.flowengine.crm.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 商机实体纯规则测试：阶段 / 状态白名单的文案逐字与缺省、转订单守卫
 * （含未知码与空状态）、置赢单三字段联动、转移归属与备注留痕的全部分支。
 * 与应用层 OpportunityPureRuleBehaviorLockTest 互为表里。
 */
@Tag("dev")
class FeCrmOpportunityTest {

    private FeCrmOpportunity opportunity() {
        return new FeCrmOpportunity()
                .setOppName("测试商机")
                .setStage("initial")
                .setStatus("open")
                .setProbability(20)
                .setOwnerId(7001L)
                .setOwnerName("张三")
                .setDeptId(3001L)
                .setRemark("原备注");
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 阶段白名单 ----------

    @Test
    void 阶段解析_空白取缺省() {
        assertEquals("initial", FeCrmOpportunity.resolveStage(null, "initial"));
        assertEquals("initial", FeCrmOpportunity.resolveStage("", "initial"));
        assertEquals("initial", FeCrmOpportunity.resolveStage("   ", "initial"));
    }

    @Test
    void 阶段解析_合法码归一化() {
        assertEquals("initial", FeCrmOpportunity.resolveStage("initial", "x"));
        assertEquals("communicate", FeCrmOpportunity.resolveStage("communicate", "x"));
        assertEquals("quote", FeCrmOpportunity.resolveStage("quote", "x"));
        assertEquals("won", FeCrmOpportunity.resolveStage("won", "x"));
        assertEquals("lost", FeCrmOpportunity.resolveStage("lost", "x"));
    }

    @Test
    void 阶段解析_非法码_文案逐字带原始值() {
        assertEquals("销售阶段取值非法：bogus",
                messageOf(() -> FeCrmOpportunity.resolveStage("bogus", "initial")));
    }

    // ---------- 状态白名单 ----------

    @Test
    void 状态解析_空白取缺省() {
        assertEquals("open", FeCrmOpportunity.resolveStatus(null, "open"));
        assertEquals("open", FeCrmOpportunity.resolveStatus("", "open"));
        assertEquals("open", FeCrmOpportunity.resolveStatus("   ", "open"));
    }

    @Test
    void 状态解析_合法码归一化() {
        assertEquals("open", FeCrmOpportunity.resolveStatus("open", "x"));
        assertEquals("won", FeCrmOpportunity.resolveStatus("won", "x"));
        assertEquals("lost", FeCrmOpportunity.resolveStatus("lost", "x"));
    }

    @Test
    void 状态解析_非法码_文案逐字带原始值() {
        assertEquals("商机状态取值非法：bogus",
                messageOf(() -> FeCrmOpportunity.resolveStatus("bogus", "open")));
    }

    // ---------- 转订单守卫 ----------

    void 转订单守卫_进行中放行() {
        assertDoesNotThrow(() -> {
            opportunity().setStatus("open").requireConvertibleToOrder();
        });
    }

    @Test
    void 转订单守卫_赢单_报中文名() {
        assertEquals("商机当前状态「赢单」不允许转订单",
                messageOf(() -> opportunity().setStatus("won").requireConvertibleToOrder()));
    }

    @Test
    void 转订单守卫_输单_报中文名() {
        assertEquals("商机当前状态「输单」不允许转订单",
                messageOf(() -> opportunity().setStatus("lost").requireConvertibleToOrder()));
    }

    @Test
    void 转订单守卫_未知码_报原始码() {
        assertEquals("商机当前状态「weird」不允许转订单",
                messageOf(() -> opportunity().setStatus("weird").requireConvertibleToOrder()));
    }

    @Test
    void 转订单守卫_空状态_报null字面量() {
        assertEquals("商机当前状态「null」不允许转订单",
                messageOf(() -> opportunity().setStatus(null).requireConvertibleToOrder()));
    }

    // ---------- 置赢单 ----------

    @Test
    void 置赢单_状态阶段成交日期一起写() {
        FeCrmOpportunity opportunity = opportunity().setStage("quote").setActualCloseDate(null);
        opportunity.markWon();
        assertEquals("won", opportunity.getStatus());
        assertEquals("won", opportunity.getStage());
        assertEquals(LocalDate.now(), opportunity.getActualCloseDate());
    }

    @Test
    void 置赢单_覆盖原有成交日期() {
        FeCrmOpportunity opportunity = opportunity().setActualCloseDate(LocalDate.of(2020, 1, 1));
        opportunity.markWon();
        assertEquals(LocalDate.now(), opportunity.getActualCloseDate());
    }

    // ---------- 转移归属与留痕 ----------

    @Test
    void 转移_全量入参_覆盖归属并追加留痕() {
        FeCrmOpportunity opportunity = opportunity();
        opportunity.applyTransfer(8002L, "李四", 3002L, "客户交接");
        assertEquals(8002L, opportunity.getOwnerId());
        assertEquals("李四", opportunity.getOwnerName());
        assertEquals(3002L, opportunity.getDeptId());
        assertEquals("原备注\n[转交] 客户交接", opportunity.getRemark());
    }

    @Test
    void 转移_名称部门为null_沿用原值() {
        FeCrmOpportunity opportunity = opportunity();
        opportunity.applyTransfer(8002L, null, null, null);
        assertEquals(8002L, opportunity.getOwnerId());
        assertEquals("张三", opportunity.getOwnerName());
        assertEquals(3001L, opportunity.getDeptId());
        assertEquals("原备注", opportunity.getRemark());
    }

    @Test
    void 转移_空备注_留痕即备注() {
        FeCrmOpportunity opportunity = opportunity().setRemark(null);
        opportunity.applyTransfer(8002L, null, null, "客户交接");
        assertEquals("[转交] 客户交接", opportunity.getRemark());
    }

    @Test
    void 转移_空白备注_留痕即备注() {
        FeCrmOpportunity opportunity = opportunity().setRemark("   ");
        opportunity.applyTransfer(8002L, null, null, "客户交接");
        assertEquals("[转交] 客户交接", opportunity.getRemark());
    }

    @Test
    void 转移_空白原因_不动备注() {
        FeCrmOpportunity opportunity = opportunity();
        opportunity.applyTransfer(8002L, null, null, "   ");
        assertEquals("原备注", opportunity.getRemark());
    }

    @Test
    void 转移_原因为null_不动备注() {
        FeCrmOpportunity opportunity = opportunity();
        opportunity.applyTransfer(8002L, null, null, null);
        assertEquals("原备注", opportunity.getRemark());
    }

    @Test
    void 转移_负责人必改即使为null() {
        FeCrmOpportunity opportunity = opportunity();
        opportunity.applyTransfer(null, null, null, null);
        assertNull(opportunity.getOwnerId());
    }
}