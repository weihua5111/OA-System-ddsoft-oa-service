package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：价盘域纯计算测试（真源 demo/pricebook.ts）。
 * 钉住一致性 9 判定（促销价 else-if 链 + 日期独立 if）、
 * 层级倒挂首条错误、变更投影四字段（standardPrice 为契约扩展，promoPrice 返 null）。
 */
@Tag("dev")
@Tag("local")
class PricebookCalcTest {

    private static final String TODAY = "2026-11-16";

    // ==================== consistencyIssuesOf ====================

    @Test
    void 一致性_健康价盘无异常() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setStatus("active");
        p.setPolicyId(1930001L);
        assertTrue(PricebookCalc.consistencyIssuesOf(p, TODAY).isEmpty());
    }

    @Test
    void 一致性_层级倒挂两条独立判定() {
        FePartnerPriceItem p = item("100", "110", "120");
        List<String> issues = PricebookCalc.consistencyIssuesOf(p, TODAY);
        assertEquals(List.of("渠道价高于标准价（层级倒挂）", "授权价高于渠道价（层级倒挂）"), issues);
    }

    @Test
    void 一致性_促销价elseIf链_零负值优先() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setPromoPrice(bd("0"));
        p.setPromoStart("2026-02-01");
        p.setPromoEnd("2026-03-01");
        // 0 同时低于授权价，但 else-if 链只报第一条
        assertEquals(List.of("促销价为零或负值"), PricebookCalc.consistencyIssuesOf(p, TODAY));
        p.setPromoPrice(bd("-5"));
        assertEquals(List.of("促销价为零或负值"), PricebookCalc.consistencyIssuesOf(p, TODAY));
    }

    @Test
    void 一致性_促销价低于授权价下限() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setPromoPrice(bd("70"));
        p.setPromoStart("2026-02-01");
        p.setPromoEnd("2026-03-01");
        assertEquals(List.of("促销价低于授权价下限"), PricebookCalc.consistencyIssuesOf(p, TODAY));
    }

    @Test
    void 一致性_促销价不低于渠道价_无折扣() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setPromoPrice(bd("90"));
        p.setPromoStart("2026-02-01");
        p.setPromoEnd("2026-03-01");
        assertEquals(List.of("促销价不低于渠道价（无折扣）"), PricebookCalc.consistencyIssuesOf(p, TODAY));
        p.setPromoPrice(bd("95"));
        assertEquals(List.of("促销价不低于渠道价（无折扣）"), PricebookCalc.consistencyIssuesOf(p, TODAY));
    }

    @Test
    void 一致性_促销日期缺失独立判定_与价格判定并存() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setPromoPrice(bd("85"));
        // 价格合法但缺日期 ⇒ 只报日期
        assertEquals(List.of("促销价缺少起止日期"), PricebookCalc.consistencyIssuesOf(p, TODAY));
        // 价格非法且缺日期 ⇒ 两条都报（日期是独立 if）
        p.setPromoPrice(bd("70"));
        assertEquals(List.of("促销价低于授权价下限", "促销价缺少起止日期"),
                PricebookCalc.consistencyIssuesOf(p, TODAY));
    }

    @Test
    void 一致性_促销期超出价盘有效期() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setPromoPrice(bd("85"));
        p.setPromoStart("2025-12-01");
        p.setPromoEnd("2026-03-01");
        assertEquals(List.of("促销期超出价盘有效期"), PricebookCalc.consistencyIssuesOf(p, TODAY));
        p.setPromoStart("2026-02-01");
        p.setPromoEnd("2027-01-01");
        assertEquals(List.of("促销期超出价盘有效期"), PricebookCalc.consistencyIssuesOf(p, TODAY));
        // 恰好落在边界内不报
        p.setPromoStart("2026-01-01");
        p.setPromoEnd("2026-12-31");
        assertTrue(PricebookCalc.consistencyIssuesOf(p, TODAY).isEmpty());
    }

    @Test
    void 一致性_过期仍生效与未绑政策() {
        FePartnerPriceItem p = item("100", "90", "80");
        p.setStatus("active");
        p.setEffectiveTo("2026-11-15");
        assertEquals(List.of("已过有效期仍标「生效中」", "授权价未绑定返利政策"),
                PricebookCalc.consistencyIssuesOf(p, TODAY));
        // draft 不查这两条
        p.setStatus("draft");
        assertTrue(PricebookCalc.consistencyIssuesOf(p, TODAY).isEmpty());
    }

    // ==================== hierarchyError ====================

    @Test
    void 层级倒挂_首条错误与合法null() {
        assertEquals("渠道价不能高于标准价", PricebookCalc.hierarchyError(bd("100"), bd("110"), bd("120")));
        assertEquals("授权价不能高于渠道价", PricebookCalc.hierarchyError(bd("100"), bd("90"), bd("95")));
        assertNull(PricebookCalc.hierarchyError(bd("100"), bd("90"), bd("80")));
        assertNull(PricebookCalc.hierarchyError(bd("100"), bd("100"), bd("100")), "相等不算倒挂");
    }

    // ==================== hierarchyErrorAfterChange ====================

    @Test
    void 变更投影_标准价契约扩展() {
        FePartnerPriceItem p = item("100", "90", "80");
        // 标准价降到 85 < 渠道价 90 ⇒ 倒挂
        assertEquals("渠道价不能高于标准价", PricebookCalc.hierarchyErrorAfterChange(p, "standardPrice", bd("85")));
        assertNull(PricebookCalc.hierarchyErrorAfterChange(p, "standardPrice", bd("120")));
    }

    @Test
    void 变更投影_渠道价与授权价() {
        FePartnerPriceItem p = item("100", "90", "80");
        assertEquals("渠道价不能高于标准价", PricebookCalc.hierarchyErrorAfterChange(p, "channelPrice", bd("110")));
        assertEquals("授权价不能高于渠道价", PricebookCalc.hierarchyErrorAfterChange(p, "channelPrice", bd("70")));
        assertEquals("授权价不能高于渠道价", PricebookCalc.hierarchyErrorAfterChange(p, "authPrice", bd("95")));
        assertNull(PricebookCalc.hierarchyErrorAfterChange(p, "authPrice", bd("75")));
    }

    @Test
    void 变更投影_促销价不影响三档层级() {
        FePartnerPriceItem p = item("100", "90", "80");
        assertNull(PricebookCalc.hierarchyErrorAfterChange(p, "promoPrice", bd("1")));
        assertNull(PricebookCalc.hierarchyErrorAfterChange(p, "promoPrice", bd("999")));
    }

    // ==================== 测试辅助 ====================

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    /** 默认有效期 2026-01-01 ~ 2026-12-31，draft、未绑政策、无促销 */
    private static FePartnerPriceItem item(String standard, String channel, String auth) {
        FePartnerPriceItem p = new FePartnerPriceItem();
        p.setSku("SKU-1");
        p.setStandardPrice(bd(standard));
        p.setChannelPrice(bd(channel));
        p.setAuthPrice(bd(auth));
        p.setEffectiveFrom("2026-01-01");
        p.setEffectiveTo("2026-12-31");
        p.setStatus("draft");
        return p;
    }
}
