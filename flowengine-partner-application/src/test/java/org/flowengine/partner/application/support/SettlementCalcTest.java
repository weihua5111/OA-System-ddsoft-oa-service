package org.flowengine.partner.application.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.flowengine.partner.application.dto.PartnerMatchResultDTO;
import org.flowengine.partner.application.dto.PartnerPaymentPlanViewDTO;
import org.flowengine.partner.application.dto.PartnerSettlementMetricsDTO;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 三单匹配/付款计划/看板指标派生口径测试（逐条对齐 demo/settlement.ts）。
 */
@Tag("dev")
@Tag("local")
class SettlementCalcTest {

    private static FePartnerInvoice inv(String status) {
        FePartnerInvoice e = new FePartnerInvoice();
        e.setId(1L);
        e.setInvoiceNo("INV-X");
        e.setQty(new BigDecimal("10"));
        e.setUnitPrice(new BigDecimal("2"));
        e.setTaxRate(new BigDecimal("0.13"));
        e.setInvoiceDate("2026-11-01");
        e.setTermDays(30);
        e.setStatus(status);
        return e;
    }

    private static FePartnerSettlementPo po(BigDecimal qty, BigDecimal price, BigDecimal rate) {
        FePartnerSettlementPo e = new FePartnerSettlementPo();
        e.setQty(qty);
        e.setUnitPrice(price);
        e.setTaxRate(rate);
        return e;
    }

    private static FePartnerSettlementReceipt receipt(BigDecimal qty) {
        FePartnerSettlementReceipt e = new FePartnerSettlementReceipt();
        e.setQty(qty);
        return e;
    }

    @Test
    void 金额链_不含税_含税_抵扣合计与净额() {
        FePartnerInvoice e = inv("posted");
        assertEquals(new BigDecimal("20.00"), SettlementCalc.amountExTax(e));
        assertEquals(new BigDecimal("22.60"), SettlementCalc.amountWithTax(e));
        assertEquals(new BigDecimal("22.60"), SettlementCalc.netPayable(e));
        // 抵扣项为 text JSON 列，求和后净额 = 含税 - 抵扣
        e.setDeductions("[{\"type\":\"quality\",\"amount\":1.5,\"note\":\"质保金\"}]");
        assertEquals(new BigDecimal("1.50"), SettlementCalc.deductionTotal(e));
        assertEquals(new BigDecimal("21.10"), SettlementCalc.netPayable(e));
        // 非法 JSON 按空数组兜底
        e.setDeductions("not-json");
        assertEquals(new BigDecimal("0.00"), SettlementCalc.deductionTotal(e));
    }

    @Test
    void 税率档位判定_仅法定五档() {
        assertTrue(SettlementCalc.isTaxRateOption(new BigDecimal("0.01")));
        assertTrue(SettlementCalc.isTaxRateOption(new BigDecimal("0.13")));
        assertTrue(SettlementCalc.isTaxRateOption(new BigDecimal("0.130")));
        assertFalse(SettlementCalc.isTaxRateOption(BigDecimal.ZERO));
        assertFalse(SettlementCalc.isTaxRateOption(new BigDecimal("0.05")));
        assertFalse(SettlementCalc.isTaxRateOption(new BigDecimal("0.14")));
        assertFalse(SettlementCalc.isTaxRateOption(null));
    }

    @Test
    void 到期日与逾期_开票日加账期_仅pending与diff且超30天() {
        FePartnerInvoice e = inv("pending");
        e.setInvoiceDate("2026-10-01");
        e.setTermDays(30);
        assertEquals("2026-10-31", SettlementCalc.dueDateOf(e));
        assertEquals(-15, SettlementCalc.daysToDue(e, LocalDate.of(2026, 11, 15)));
        assertTrue(SettlementCalc.isOverdue(e, LocalDate.of(2026, 11, 15)));
        // 已挂账/已付不算逾期
        e.setStatus("posted");
        assertFalse(SettlementCalc.isOverdue(e, LocalDate.of(2026, 11, 15)));
        // 恰好 30 天不算（>30 才算）
        e.setStatus("diff");
        e.setInvoiceDate("2026-10-16");
        assertFalse(SettlementCalc.isOverdue(e, LocalDate.of(2026, 11, 15)));
        // 日期缺失兜底
        e.setInvoiceDate("");
        assertEquals("", SettlementCalc.dueDateOf(e));
        assertEquals(0, SettlementCalc.daysToDue(e, LocalDate.of(2026, 11, 15)));
    }

    @Test
    void 三单匹配_数量对收货_单价税率对PO() {
        FePartnerInvoice e = inv("pending");
        // 一致：收货 10 × PO 单价 2 × (1+0.13) = 22.6
        PartnerMatchResultDTO ok = SettlementCalc.match(e,
            po(new BigDecimal("10"), new BigDecimal("2"), new BigDecimal("0.13")),
            receipt(new BigDecimal("10")));
        assertEquals(0, ok.getQtyDiff().signum());
        assertEquals(0, ok.getPriceDiff().signum());
        assertEquals(0, ok.getTaxDiff().signum());
        assertFalse(ok.getHasDiff());
        assertEquals(new BigDecimal("22.60"), ok.getExpectedAmount());
        assertEquals(new BigDecimal("0.00"), ok.getDiffAmount());
        // 数量差 10-8=2；单价差 2-2.5=-0.5；税率差 0.13-0.09=0.04
        PartnerMatchResultDTO diff = SettlementCalc.match(e,
            po(new BigDecimal("10"), new BigDecimal("2.5"), new BigDecimal("0.09")),
            receipt(new BigDecimal("8")));
        assertEquals(new BigDecimal("2.0000"), diff.getQtyDiff());
        assertEquals(new BigDecimal("-0.5000"), diff.getPriceDiff());
        assertEquals(new BigDecimal("0.0400"), diff.getTaxDiff());
        assertTrue(diff.getHasDiff());
        // 应计基准取收货数量：8 × 2.5 × 1.09 = 21.8
        assertEquals(new BigDecimal("21.80"), diff.getExpectedAmount());
        assertEquals(new BigDecimal("0.80"), diff.getDiffAmount());
        // po/receipt 缺失按 0 兜底
        PartnerMatchResultDTO none = SettlementCalc.match(e, null, null);
        assertTrue(none.getHasDiff());
        assertEquals(new BigDecimal("0.00"), none.getExpectedAmount());
    }

    @Test
    void 付款计划_仅已挂账与已付款_挂起与申请状态透传() {
        LocalDate today = LocalDate.of(2026, 11, 15);
        FePartnerInvoice posted = inv("posted");
        PartnerPaymentPlanViewDTO p = SettlementCalc.planOf(posted, null, today);
        assertEquals("unpaid", p.getStatus());
        assertEquals("2026-12-01", p.getDueDate());
        assertEquals(16, p.getDaysToDue());
        assertFalse(p.getOverdue());
        assertEquals(new BigDecimal("22.60"), p.getNetAmount());
        assertEquals(new BigDecimal("22.60"), p.getGrossAmount());
        assertEquals("1", p.getInvoiceId());

        // 有申请取申请状态
        FePartnerPaymentPlan req = new FePartnerPaymentPlan();
        req.setId(9L);
        req.setStatus("approving");
        PartnerPaymentPlanViewDTO withReq = SettlementCalc.planOf(posted, req, today);
        assertEquals("approving", withReq.getStatus());
        assertEquals("9", withReq.getRequestId());

        // demo 口径：计划状态以申请为准——已付款发票若无申请记录仍为 unpaid（种子中 paid 必有申请，此边界不暴露）
        assertEquals("unpaid", SettlementCalc.planOf(inv("paid"), null, today).getStatus());
        FePartnerPaymentPlan paidReq = new FePartnerPaymentPlan();
        paidReq.setStatus("paid");
        assertEquals("paid", SettlementCalc.planOf(inv("paid"), paidReq, today).getStatus());
        assertEquals("none", SettlementCalc.planOf(inv("pending"), null, today).getStatus());

        // 补票挂起：已挂账但 paymentSuspended=true
        FePartnerInvoice suspended = inv("posted");
        suspended.setPaymentSuspended(true);
        assertEquals("suspended", SettlementCalc.planOf(suspended, null, today).getStatus());

        // 逾期判定：到期已过且非 paid/returned
        FePartnerInvoice overdue = inv("posted");
        overdue.setInvoiceDate("2026-10-01");
        PartnerPaymentPlanViewDTO op = SettlementCalc.planOf(overdue, null, today);
        assertTrue(op.getOverdue());
        assertEquals(-15, op.getDaysToDue());
    }

    @Test
    void 付款日期_轨迹付款确认优先_否则申请时间() {
        FePartnerPaymentPlan req = new FePartnerPaymentPlan();
        req.setAppliedAt("2026-11-10");
        assertEquals("2026-11-10", SettlementCalc.paidAtOf(req));
        req.setTrail("[{\"stage\":\"财务复核\",\"at\":\"2026-11-11\"},{\"stage\":\"付款确认\",\"at\":\"2026-11-12\"}]");
        assertEquals("2026-11-12", SettlementCalc.paidAtOf(req));
    }

    @Test
    void 重复发票号_同号出现多次即重复_不区分状态() {
        List<FePartnerInvoice> list = new ArrayList<>();
        FePartnerInvoice a = inv("posted");
        a.setInvoiceNo("INV-1");
        FePartnerInvoice b = inv("pending");
        b.setInvoiceNo("INV-1");
        FePartnerInvoice c = inv("returned");
        c.setInvoiceNo("INV-2");
        FePartnerInvoice d = inv("returned");
        d.setInvoiceNo("INV-2");
        FePartnerInvoice single = inv("posted");
        single.setInvoiceNo("INV-3");
        list.add(a);
        list.add(b);
        list.add(c);
        list.add(d);
        list.add(single);
        List<String> dup = SettlementCalc.duplicateInvoiceNos(list);
        assertEquals(2, dup.size());
        assertEquals("INV-1", dup.get(0));
        assertEquals("INV-2", dup.get(1));
    }

    @Test
    void 看板指标_口径逐项对齐demo() {
        LocalDate today = LocalDate.of(2026, 11, 15);
        List<FePartnerInvoice> invoices = new ArrayList<>();
        // i1：posted，当月到期未付，净额 22.6，无申请 ⇒ unpaid 计入待付；处理及时（2 天）
        FePartnerInvoice i1 = inv("posted");
        i1.setId(1L);
        i1.setInvoiceNo("INV-1");
        i1.setInvoiceDate("2026-10-20");
        i1.setTermDays(30); // due 2026-11-19 当月
        i1.setHandledAt("2026-10-22");
        // i2：paid，当月付款 5，处理及时（1 天）
        FePartnerInvoice i2 = inv("paid");
        i2.setId(2L);
        i2.setInvoiceNo("INV-2");
        i2.setQty(new BigDecimal("5"));
        i2.setUnitPrice(new BigDecimal("1"));
        i2.setTaxRate(BigDecimal.ZERO);
        i2.setHandledAt("2026-11-02");
        // i3：diff，不计入已完成对账
        FePartnerInvoice i3 = inv("diff");
        i3.setId(3L);
        i3.setInvoiceNo("INV-3");
        i3.setHandledAt("2026-11-04");
        // i4：pending，开票超 30 天（逾期）
        FePartnerInvoice i4 = inv("pending");
        i4.setId(4L);
        i4.setInvoiceNo("INV-4");
        i4.setInvoiceDate("2026-10-01");
        invoices.add(i1);
        invoices.add(i2);
        invoices.add(i3);
        invoices.add(i4);

        List<FePartnerPaymentPlan> payments = new ArrayList<>();
        FePartnerPaymentPlan paidReq = new FePartnerPaymentPlan();
        paidReq.setId(100L);
        paidReq.setInvoiceId(2L);
        paidReq.setAmount(new BigDecimal("5"));
        paidReq.setStatus("paid");
        paidReq.setAppliedAt("2026-11-10");
        paidReq.setTrail("[{\"stage\":\"付款确认\",\"at\":\"2026-11-12\"}]");
        payments.add(paidReq);

        PartnerSettlementMetricsDTO m = SettlementCalc.metrics(invoices, payments, today);
        assertEquals(4, m.getInvoiceCount());
        assertEquals(1, m.getPendingMatchCount());
        assertEquals(1, m.getDiffCount());
        assertEquals(new BigDecimal("0.2500"), m.getDiffRate());
        assertEquals(new BigDecimal("1.0000"), m.getReconcileTimelyRate());
        assertEquals(new BigDecimal("22.60"), m.getPendingPayAmount());
        assertEquals(new BigDecimal("5.00"), m.getPaidPeriodAmount());
        assertEquals(new BigDecimal("5.00"), m.getPaidTotalAmount());
        assertEquals(1, m.getOverdueInvoiceCount());
        assertEquals(0, m.getDuplicateInvoiceCount());
        // 空集兜底：比率 0 不抛除零
        PartnerSettlementMetricsDTO empty = SettlementCalc.metrics(new ArrayList<>(), new ArrayList<>(), today);
        assertEquals(0, empty.getInvoiceCount());
        assertEquals(new BigDecimal("0.0000"), empty.getDiffRate());
        assertEquals(new BigDecimal("0.0000"), empty.getReconcileTimelyRate());
    }

    @Test
    void 金额与比率舍入_2位与4位() {
        assertEquals(new BigDecimal("1.24"), SettlementCalc.round2(1.235));
        assertEquals(new BigDecimal("0.3333"), SettlementCalc.round4(1.0 / 3));
        assertEquals(new BigDecimal("0.00"), SettlementCalc.round2(0));
        assertEquals(new BigDecimal("0.0000"), SettlementCalc.round4(0));
    }
}