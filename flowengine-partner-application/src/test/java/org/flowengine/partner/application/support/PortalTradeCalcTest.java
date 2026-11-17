package org.flowengine.partner.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 门户交易纯计算契约口径测试（契约 05 卷 §5.6，真源 demo/portal.ts portalPriceOf / isQuoteExpired）。
 * 20261116-chenweihua：钉住门户提货价（促销期内促销价否则渠道价、起止边界、缺促销兜底）、
 * 报价过期守卫（仅 quoted + 有效期非空 + 早于今日）、日期解析兜底。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@Tag("dev")
@Tag("local")
class PortalTradeCalcTest {

    private static final LocalDate NOW = LocalDate.now();

    // ==================== ① 门户提货价 ====================

    @Test
    void 提货价_促销期内取促销价() {
        FePartnerPriceItem item = priceItem(new BigDecimal("80"), new BigDecimal("100"), daysAgo(5), daysAhead(5));
        assertEquals(new BigDecimal("80"), PortalTradeCalc.portalPriceOf(item, NOW));
    }

    @Test
    void 提货价_促销起止等于今日取促销价() {
        FePartnerPriceItem item = priceItem(new BigDecimal("80"), new BigDecimal("100"), today(), today());
        assertEquals(new BigDecimal("80"), PortalTradeCalc.portalPriceOf(item, NOW), "起止含今日边界");
    }

    @Test
    void 提货价_促销期外取渠道价() {
        FePartnerPriceItem item = priceItem(new BigDecimal("80"), new BigDecimal("100"), daysAgo(10), daysAgo(1));
        assertEquals(new BigDecimal("100"), PortalTradeCalc.portalPriceOf(item, NOW));
    }

    @Test
    void 提货价_无促销价取渠道价() {
        FePartnerPriceItem item = priceItem(null, new BigDecimal("100"), daysAgo(5), daysAhead(5));
        assertEquals(new BigDecimal("100"), PortalTradeCalc.portalPriceOf(item, NOW));
    }

    @Test
    void 提货价_促销起止缺失取渠道价() {
        FePartnerPriceItem noStart = priceItem(new BigDecimal("80"), new BigDecimal("100"), null, daysAhead(5));
        assertEquals(new BigDecimal("100"), PortalTradeCalc.portalPriceOf(noStart, NOW));
        FePartnerPriceItem noEnd = priceItem(new BigDecimal("80"), new BigDecimal("100"), daysAgo(5), null);
        assertEquals(new BigDecimal("100"), PortalTradeCalc.portalPriceOf(noEnd, NOW));
    }

    @Test
    void 提货价_null_item返回null() {
        assertNull(PortalTradeCalc.portalPriceOf(null, NOW));
    }

    // ==================== ② 报价过期守卫 ====================

    @Test
    void 报价过期_已报价且有效期早于今日() {
        assertTrue(PortalTradeCalc.isQuoteExpired("quoted", daysAgo(1), NOW));
    }

    @Test
    void 报价过期_已报价有效期今日不算过期() {
        assertFalse(PortalTradeCalc.isQuoteExpired("quoted", today(), NOW), "有效期含今日当天");
    }

    @Test
    void 报价过期_已报价有效期未到不算过期() {
        assertFalse(PortalTradeCalc.isQuoteExpired("quoted", daysAhead(3), NOW));
    }

    @Test
    void 报价过期_非quoted状态一律不过期() {
        assertFalse(PortalTradeCalc.isQuoteExpired("submitted", daysAgo(1), NOW));
        assertFalse(PortalTradeCalc.isQuoteExpired("closed", daysAgo(1), NOW));
    }

    @Test
    void 报价过期_有效期空或非法兜底不过期() {
        assertFalse(PortalTradeCalc.isQuoteExpired("quoted", null, NOW));
        assertFalse(PortalTradeCalc.isQuoteExpired("quoted", "  ", NOW));
        assertFalse(PortalTradeCalc.isQuoteExpired("quoted", "not-a-date", NOW));
    }

    // ==================== ③ 日期工具 ====================

    @Test
    void 日期_格式化与解析往返() {
        assertEquals(today(), PortalTradeCalc.formatDate(NOW));
        assertEquals(NOW, PortalTradeCalc.parseDate(today()));
        assertNull(PortalTradeCalc.formatDate(null));
        assertNull(PortalTradeCalc.parseDate(null));
        assertNull(PortalTradeCalc.parseDate("bad"));
    }

    // ==================== 测试辅助 ====================

    private static FePartnerPriceItem priceItem(BigDecimal promoPrice, BigDecimal channelPrice,
                                                String promoStart, String promoEnd) {
        FePartnerPriceItem item = new FePartnerPriceItem();
        item.setSku("SKU-1");
        item.setProduct("产品");
        item.setChannelPrice(channelPrice);
        item.setPromoPrice(promoPrice);
        item.setPromoStart(promoStart);
        item.setPromoEnd(promoEnd);
        item.setStatus("active");
        return item;
    }

    private static String today() {
        return PortalTradeCalc.formatDate(NOW);
    }

    private static String daysAgo(long days) {
        return PortalTradeCalc.formatDate(NOW.minusDays(days));
    }

    private static String daysAhead(long days) {
        return PortalTradeCalc.formatDate(NOW.plusDays(days));
    }
}