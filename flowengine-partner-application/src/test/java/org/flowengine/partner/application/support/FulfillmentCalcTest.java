package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 履约域派生口径测试（契约 02 卷 §2.3，真源 demo/fulfillment.ts）。
 * 纯函数无 Spring/数据库；today 注入固定日期保证可复现。
 * 钉住：行金额折算、总量/收货量/进度、逾期天数与判定、OTIF、一次合格率、平均交付周期、里程碑延期。
 */
@Tag("dev")
@Tag("local")
class FulfillmentCalcTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Test
    void 行金额_数量乘单价除一万_保留4位() {
        assertEquals(new BigDecimal("0.0500"), FulfillmentCalc.toAmount(new BigDecimal("100"), new BigDecimal("5")));
        assertEquals(new BigDecimal("0.2000"), FulfillmentCalc.toAmount(new BigDecimal("200"), new BigDecimal("10")));
        assertEquals(new BigDecimal("0.0000"), FulfillmentCalc.toAmount(null, new BigDecimal("5")));
    }

    @Test
    void 订单总量_求和qty_非法JSON兜底0() {
        assertEquals(0, new BigDecimal("150").compareTo(FulfillmentCalc.orderTotalQty("[{\"qty\":100},{\"qty\":50}]")));
        assertEquals(0, BigDecimal.ZERO.compareTo(FulfillmentCalc.orderTotalQty("not-json")));
        assertEquals(0, BigDecimal.ZERO.compareTo(FulfillmentCalc.orderTotalQty("")));
        assertEquals(0, BigDecimal.ZERO.compareTo(FulfillmentCalc.orderTotalQty(null)));
    }

    @Test
    void 累计收货_仅统计已收货ASN() {
        FePartnerAsn received = asn("received", "60");
        FePartnerAsn inTransit = asn("in_transit", "40");
        FePartnerAsn rejected = asn("rejected", "100");
        assertEquals(0, new BigDecimal("60").compareTo(
                FulfillmentCalc.orderReceivedQty(List.of(received, inTransit, rejected))));
    }

    @Test
    void 收货进度_封顶1_总量0返回0() {
        assertEquals(new BigDecimal("0.6000"), FulfillmentCalc.orderProgress(new BigDecimal("100"), new BigDecimal("60")));
        assertEquals(new BigDecimal("1.0000"), FulfillmentCalc.orderProgress(new BigDecimal("100"), new BigDecimal("120")));
        assertEquals(new BigDecimal("0.0000"), FulfillmentCalc.orderProgress(BigDecimal.ZERO, new BigDecimal("50")));
    }

    @Test
    void 逾期天数_已收货按实际_在途按今天_准时为0() {
        assertEquals(4, FulfillmentCalc.orderDelayDays("2026-12-01", "2026-12-05", TODAY));
        assertEquals(14, FulfillmentCalc.orderDelayDays("2026-12-01", null, TODAY));
        assertEquals(0, FulfillmentCalc.orderDelayDays("2026-12-20", "2026-12-18", TODAY));
    }

    @Test
    void 是否逾期_草稿取消否_已收货看实际_在途看承诺() {
        assertFalse(FulfillmentCalc.isDelayedOrder("draft", "2026-12-01", null, TODAY));
        assertFalse(FulfillmentCalc.isDelayedOrder("cancelled", "2026-12-01", null, TODAY));
        assertTrue(FulfillmentCalc.isDelayedOrder("received", "2026-12-01", "2026-12-05", TODAY));
        assertFalse(FulfillmentCalc.isDelayedOrder("received", "2026-12-10", "2026-12-09", TODAY));
        assertTrue(FulfillmentCalc.isDelayedOrder("producing", "2026-12-01", null, TODAY));
        assertFalse(FulfillmentCalc.isDelayedOrder("producing", "2026-12-20", null, TODAY));
    }

    @Test
    void 里程碑延期_已完成按实际_未完成按今天() {
        assertEquals(3, FulfillmentCalc.milestoneDelayDays("2026-12-01", "2026-12-04", TODAY));
        assertEquals(14, FulfillmentCalc.milestoneDelayDays("2026-12-01", null, TODAY));
        assertEquals(0, FulfillmentCalc.milestoneDelayDays("2026-12-20", null, TODAY));
    }

    @Test
    void OTIF_分母已收货已关闭_分子准时且足量() {
        FePartnerPurchaseOrder onTimeFull = order(1L, "received", "2026-12-10", "2026-12-09", 100);
        FePartnerPurchaseOrder late = order(2L, "received", "2026-12-10", "2026-12-12", 100);
        FePartnerPurchaseOrder partial = order(3L, "partial_received", "2026-12-10", null, 100);
        Map<Long, BigDecimal> receivedQty = Map.of(1L, new BigDecimal("100"), 2L, new BigDecimal("100"));
        assertEquals(new BigDecimal("0.5000"),
                FulfillmentCalc.otifRate(List.of(onTimeFull, late, partial), receivedQty));
        assertEquals(new BigDecimal("0.0000"), FulfillmentCalc.otifRate(List.of(), Map.of()));
    }

    @Test
    void 一次合格率_合格记录占比() {
        FePartnerQualityCheck pass1 = check("pass");
        FePartnerQualityCheck pass2 = check("pass");
        FePartnerQualityCheck fail = check("fail");
        assertEquals(new BigDecimal("0.6667"), FulfillmentCalc.qualityPassRate(List.of(pass1, pass2, fail)));
        assertEquals(new BigDecimal("0.0000"), FulfillmentCalc.qualityPassRate(List.of()));
    }

    @Test
    void 平均交付周期_正值平均取整() {
        FePartnerPurchaseOrder o1 = order(1L, "received", "2026-12-10", "2026-12-06", 100);
        o1.setOrderDate("2026-12-01");
        FePartnerPurchaseOrder o2 = order(2L, "received", "2026-12-10", "2026-12-04", 100);
        o2.setOrderDate("2026-12-01");
        assertEquals(4, FulfillmentCalc.avgDeliveryDays(List.of(o1, o2)));
        assertEquals(0, FulfillmentCalc.avgDeliveryDays(List.of()));
    }

    @Test
    void 状态集合_与demo一致() {
        assertTrue(FulfillmentCalc.ACTIVE_ORDER_STATUS.contains("confirmed"));
        assertTrue(FulfillmentCalc.ACTIVE_ORDER_STATUS.contains("partial_received"));
        assertFalse(FulfillmentCalc.ACTIVE_ORDER_STATUS.contains("received"));
        assertTrue(FulfillmentCalc.SETTLED_ORDER_STATUS.contains("received"));
        assertTrue(FulfillmentCalc.SETTLED_ORDER_STATUS.contains("closed"));
        assertEquals(new BigDecimal("0.05"), FulfillmentCalc.TINY_ORDER_AMOUNT);
    }

    // ==================== 夹具 ====================

    private static FePartnerAsn asn(String status, String receivedQty) {
        FePartnerAsn a = new FePartnerAsn();
        a.setStatus(status);
        a.setReceivedQty(new BigDecimal(receivedQty));
        return a;
    }

    private static FePartnerPurchaseOrder order(Long id, String status, String promisedDate, String receivedDate, int qty) {
        FePartnerPurchaseOrder o = new FePartnerPurchaseOrder();
        o.setId(id);
        o.setStatus(status);
        o.setPromisedDate(promisedDate);
        o.setReceivedDate(receivedDate);
        o.setItems("[{\"qty\":" + qty + "}]");
        return o;
    }

    private static FePartnerQualityCheck check(String result) {
        FePartnerQualityCheck c = new FePartnerQualityCheck();
        c.setResult(result);
        return c;
    }
}