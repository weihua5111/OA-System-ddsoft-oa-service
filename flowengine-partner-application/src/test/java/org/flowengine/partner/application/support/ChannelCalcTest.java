package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：渠道门店/报单纯计算测试（真源 demo/channel.ts）。
 * 钉住 checkSellout 仅「门店不存在」早退、其余逐条累积、qty/amount null 跳过判定、
 * coverageOf 比率 scale4 HALF_UP、expandedCoveredSkus=min(target,covered+4)、
 * coveragePercent HALF_UP 取整。
 */
@Tag("dev")
@Tag("local")
class ChannelCalcTest {

    // ==================== checkSellout ====================

    @Test
    void 报单校验_门店不存在早退() {
        List<String> issues = ChannelCalc.checkSellout(null, List.of(), 1L, "整机", "SKU-1", true,
                bd("1"), bd("10"));
        assertEquals(List.of("门店不存在"), issues);
    }

    @Test
    void 报单校验_健康报单无异常() {
        FePartnerTerminalStore store = store(10L, 1L, "active", null);
        List<String> issues = ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", "SKU-1", true,
                bd("2"), bd("20"));
        assertTrue(issues.isEmpty());
    }

    @Test
    void 报单校验_门店不属于该伙伴() {
        FePartnerTerminalStore store = store(10L, 2L, "active", null);
        List<String> issues = ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", "SKU-1", true,
                bd("2"), bd("20"));
        assertEquals(List.of("门店「门店10」不属于该伙伴"), issues);
    }

    @Test
    void 报单校验_闭店与装修中() {
        FePartnerTerminalStore closed = store(10L, 1L, "closed", "商圈调整");
        assertEquals(List.of("门店已闭店：商圈调整"),
                ChannelCalc.checkSellout(closed, List.of("整机"), 1L, "整机", "SKU-1", true, bd("2"), bd("20")));
        FePartnerTerminalStore closedNoReason = store(10L, 1L, "closed", null);
        assertEquals(List.of("门店已闭店：原因未记录"),
                ChannelCalc.checkSellout(closedNoReason, List.of("整机"), 1L, "整机", "SKU-1", true, bd("2"), bd("20")));
        FePartnerTerminalStore renovating = store(10L, 1L, "renovating", null);
        assertEquals(List.of("门店装修中，暂停下单"),
                ChannelCalc.checkSellout(renovating, List.of("整机"), 1L, "整机", "SKU-1", true, bd("2"), bd("20")));
    }

    @Test
    void 报单校验_产品线未铺货_已铺清单渲染() {
        FePartnerTerminalStore store = store(10L, 1L, "active", null);
        assertEquals(List.of("产品线「整机」未在该门店铺货（已铺：无）"),
                ChannelCalc.checkSellout(store, List.of(), 1L, "整机", "SKU-1", true, bd("2"), bd("20")));
        assertEquals(List.of("产品线「整机」未在该门店铺货（已铺：配件 / 耗材）"),
                ChannelCalc.checkSellout(store, List.of("配件", "耗材"), 1L, "整机", "SKU-1", true, bd("2"), bd("20")));
        assertEquals(List.of("产品线「整机」未在该门店铺货（已铺：无）"),
                ChannelCalc.checkSellout(store, null, 1L, "整机", "SKU-1", true, bd("2"), bd("20")));
    }

    @Test
    void 报单校验_SKU未选与不在价盘() {
        FePartnerTerminalStore store = store(10L, 1L, "active", null);
        assertEquals(List.of("未选择 SKU"),
                ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", " ", true, bd("2"), bd("20")));
        assertEquals(List.of("未选择 SKU"),
                ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", null, false, bd("2"), bd("20")));
        assertEquals(List.of("SKU「SKU-9」不在价盘内"),
                ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", "SKU-9", false, bd("2"), bd("20")));
    }

    @Test
    void 报单校验_数量金额必须大于0_null跳过() {
        FePartnerTerminalStore store = store(10L, 1L, "active", null);
        assertEquals(List.of("数量必须大于 0", "金额必须大于 0"),
                ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", "SKU-1", true, bd("0"), bd("-1")));
        // demo 语义：undefined 不判（服务层新建把 null 归一为 0 后才命中）
        assertTrue(ChannelCalc.checkSellout(store, List.of("整机"), 1L, "整机", "SKU-1", true, null, null).isEmpty());
    }

    @Test
    void 报单校验_多异常按demo顺序累积() {
        FePartnerTerminalStore store = store(10L, 2L, "closed", null);
        List<String> issues = ChannelCalc.checkSellout(store, List.of(), 1L, "整机", null, false, bd("0"), bd("0"));
        assertEquals(List.of(
                "门店「门店10」不属于该伙伴",
                "门店已闭店：原因未记录",
                "产品线「整机」未在该门店铺货（已铺：无）",
                "未选择 SKU",
                "数量必须大于 0",
                "金额必须大于 0"), issues);
    }

    // ==================== 铺货率 ====================

    @Test
    void 铺货率_比率scale4_HALF_UP() {
        assertEquals(new BigDecimal("0.3750"), ChannelCalc.coverageOf(3, 8));
        assertEquals(new BigDecimal("0.3333"), ChannelCalc.coverageOf(1, 3));
        assertEquals(new BigDecimal("0.6667"), ChannelCalc.coverageOf(2, 3));
        assertEquals(new BigDecimal("1.0000"), ChannelCalc.coverageOf(8, 8));
    }

    @Test
    void 铺货率_target非正返回0() {
        assertEquals(new BigDecimal("0.0000"), ChannelCalc.coverageOf(3, 0));
        assertEquals(new BigDecimal("0.0000"), ChannelCalc.coverageOf(3, -1));
        assertEquals(0L, ChannelCalc.coveragePercent(3, 0));
    }

    @Test
    void 扩铺_min目标与covered加4() {
        assertEquals(7, ChannelCalc.expandedCoveredSkus(3, 10));
        assertEquals(10, ChannelCalc.expandedCoveredSkus(8, 10), "不超过目标");
        assertEquals(10, ChannelCalc.expandedCoveredSkus(10, 10));
        assertEquals(4, ChannelCalc.expandedCoveredSkus(0, 10));
    }

    @Test
    void 铺货率百分比_HALF_UP取整() {
        assertEquals(38L, ChannelCalc.coveragePercent(3, 8), "37.5 → 38");
        assertEquals(33L, ChannelCalc.coveragePercent(1, 3));
        assertEquals(100L, ChannelCalc.coveragePercent(8, 8));
        assertEquals(0L, ChannelCalc.coveragePercent(0, 8));
    }

    // ==================== 测试辅助 ====================

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static FePartnerTerminalStore store(Long id, Long partnerId, String status, String closeReason) {
        FePartnerTerminalStore s = new FePartnerTerminalStore();
        s.setId(id);
        s.setPartnerId(partnerId);
        s.setName("门店" + id);
        s.setStatus(status);
        s.setCloseReason(closeReason);
        return s;
    }
}
