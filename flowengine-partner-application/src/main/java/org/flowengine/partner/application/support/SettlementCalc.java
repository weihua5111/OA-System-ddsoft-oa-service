package org.flowengine.partner.application.support;

import org.flowengine.partner.application.dto.PartnerMatchResultDTO;
import org.flowengine.partner.application.dto.PartnerPaymentPlanViewDTO;
import org.flowengine.partner.application.dto.PartnerSettlementMetricsDTO;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.flowengine.partner.domain.enums.PartnerInvoiceStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPaymentStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPlanStatusEnum;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 结算域派生口径（契约 02 卷 §2.4，真源 demo/settlement.ts 的 invoiceAmountExTax /
 * invoiceAmountWithTax / deductionTotal / netPayable / dueDateOf / daysToDue /
 * isOverdueInvoice / matchResult / paymentPlanOf / paidAtOf / settlementMetrics /
 * duplicateInvoiceNos）。
 *
 * <p>三单差异、付款净额、对账指标等判定口径<b>只允许出现在这里，页面与服务不得自算</b>。
 * 内部用 double 运算与前端 JS Number 口径一致，金额万元保留 2 位、比对差值与比率保留 4 位
 * （HALF_UP）。deductions/trail 为 text JSON 列，解析失败按空数组兜底。
 * 日期差用 LocalDate（yyyy-MM-dd 无时分，与 demo 的 Math.round(ms/86400000) 等价）；
 * today 由调用方注入便于单测。</p>
 *
 * @author flowengine
 */
public final class SettlementCalc {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 法定税率档位，开票税率必须落在其中（demo TAX_RATE_OPTIONS） */
    public static final List<BigDecimal> TAX_RATE_OPTIONS = List.of(
        new BigDecimal("0.01"), new BigDecimal("0.03"), new BigDecimal("0.06"),
        new BigDecimal("0.09"), new BigDecimal("0.13"));

    /** 税率区间校验上下界（demo TAX_RATE_RANGE） */
    public static final BigDecimal TAX_RATE_MIN = BigDecimal.ZERO;
    public static final BigDecimal TAX_RATE_MAX = new BigDecimal("0.13");

    /** 开票后完成三单匹配的时限（天），超过即视为对账不及时（demo MATCH_SLA_DAYS） */
    public static final int MATCH_SLA_DAYS = 5;

    /** 开票后仍未处理（待匹配/差异待处理）的逾期阈值（天）（demo OVERDUE_INVOICE_DAYS） */
    public static final int OVERDUE_INVOICE_DAYS = 30;

    /** 差异率预警线（demo DIFF_RATE_ALERT） */
    public static final BigDecimal DIFF_RATE_ALERT = new BigDecimal("0.15");

    /** 对账及时率目标线（demo TIMELY_RATE_TARGET） */
    public static final BigDecimal TIMELY_RATE_TARGET = new BigDecimal("0.9");

    private SettlementCalc() {
    }

    // ==================== 金额口径 ====================

    /** 发票未税金额（万元）= 数量 × 单价，保留 2 位（demo invoiceAmountExTax） */
    public static BigDecimal amountExTax(FePartnerInvoice inv) {
        double qty = inv.getQty() == null ? 0 : inv.getQty().doubleValue();
        double price = inv.getUnitPrice() == null ? 0 : inv.getUnitPrice().doubleValue();
        return round2(qty * price);
    }

    /** 发票含税金额（万元）= 未税金额 × (1 + 税率)，保留 2 位（demo invoiceAmountWithTax） */
    public static BigDecimal amountWithTax(FePartnerInvoice inv) {
        double rate = inv.getTaxRate() == null ? 0 : inv.getTaxRate().doubleValue();
        return round2(amountExTax(inv).doubleValue() * (1 + rate));
    }

    /** 抵扣合计（万元）= Σ deductions.amount，保留 2 位（demo deductionTotal） */
    public static BigDecimal deductionTotal(FePartnerInvoice inv) {
        double sum = 0;
        for (JsonNode d : readArray(inv.getDeductions())) {
            sum += d.path("amount").asDouble(0);
        }
        return round2(sum);
    }

    /** 付款净额（万元）= 含税应付 − 抵扣合计，保留 2 位（demo netPayable） */
    public static BigDecimal netPayable(FePartnerInvoice inv) {
        return round2(amountWithTax(inv).doubleValue() - deductionTotal(inv).doubleValue());
    }

    /** 税率是否落在法定档位内（按数值比较，0.13 与 0.130 等价） */
    public static boolean isTaxRateOption(BigDecimal rate) {
        if (rate == null) {
            return false;
        }
        for (BigDecimal option : TAX_RATE_OPTIONS) {
            if (option.compareTo(rate) == 0) {
                return true;
            }
        }
        return false;
    }

    // ==================== 日期口径 ====================

    /** 账期到期日 = 开票日期 + 账期天数（demo dueDateOf）；日期缺失返回空串 */
    public static String dueDateOf(FePartnerInvoice inv) {
        LocalDate date = parseDate(inv.getInvoiceDate());
        if (date == null) {
            return "";
        }
        int days = inv.getTermDays() == null ? 0 : inv.getTermDays();
        return date.plusDays(days).toString();
    }

    /** 距离到期天数（负数=已逾期）（demo daysToDue） */
    public static int daysToDue(FePartnerInvoice inv, LocalDate today) {
        return daysBetween(today.toString(), dueDateOf(inv));
    }

    /** 发票是否超期未处理：仅待匹配/差异待处理，且开票至今超过逾期阈值（demo isOverdueInvoice） */
    public static boolean isOverdue(FePartnerInvoice inv, LocalDate today) {
        if (!PartnerInvoiceStatusEnum.PENDING.getCode().equals(inv.getStatus())
            && !PartnerInvoiceStatusEnum.DIFF.getCode().equals(inv.getStatus())) {
            return false;
        }
        return daysBetween(inv.getInvoiceDate(), today.toString()) > OVERDUE_INVOICE_DAYS;
    }

    // ==================== 三单匹配 ====================

    /**
     * 三单匹配结果：数量对收货、单价与税率对 PO（demo matchResult）。
     * 应计含税金额基准取<b>收货数量</b>而不是 PO 数量：数量差异本就对收货单，
     * 若基准用 PO 数量，一次到货分批开票就会凭空多出一笔差额。
     * po/receipt 缺失时对应基准按 0 兜底（与 demo 一致）。
     */
    public static PartnerMatchResultDTO match(FePartnerInvoice inv, FePartnerSettlementPo po,
                                              FePartnerSettlementReceipt receipt) {
        double poQty = po == null || po.getQty() == null ? 0 : po.getQty().doubleValue();
        double poUnitPrice = po == null || po.getUnitPrice() == null ? 0 : po.getUnitPrice().doubleValue();
        double poTaxRate = po == null || po.getTaxRate() == null ? 0 : po.getTaxRate().doubleValue();
        double receiptQty = receipt == null || receipt.getQty() == null ? 0 : receipt.getQty().doubleValue();
        double invQty = inv.getQty() == null ? 0 : inv.getQty().doubleValue();
        double invPrice = inv.getUnitPrice() == null ? 0 : inv.getUnitPrice().doubleValue();
        double invRate = inv.getTaxRate() == null ? 0 : inv.getTaxRate().doubleValue();
        BigDecimal qtyDiff = round4(invQty - receiptQty);
        BigDecimal priceDiff = round4(invPrice - poUnitPrice);
        BigDecimal taxDiff = round4(invRate - poTaxRate);
        BigDecimal expectedAmount = round2(receiptQty * poUnitPrice * (1 + poTaxRate));
        BigDecimal diffAmount = round2(amountWithTax(inv).doubleValue() - expectedAmount.doubleValue());
        PartnerMatchResultDTO dto = new PartnerMatchResultDTO();
        dto.setPoQty(BigDecimal.valueOf(poQty));
        dto.setReceiptQty(BigDecimal.valueOf(receiptQty));
        dto.setInvoiceQty(BigDecimal.valueOf(invQty));
        dto.setQtyDiff(qtyDiff);
        dto.setPoUnitPrice(BigDecimal.valueOf(poUnitPrice));
        dto.setInvoiceUnitPrice(BigDecimal.valueOf(invPrice));
        dto.setPriceDiff(priceDiff);
        dto.setPoTaxRate(BigDecimal.valueOf(poTaxRate));
        dto.setInvoiceTaxRate(BigDecimal.valueOf(invRate));
        dto.setTaxDiff(taxDiff);
        dto.setExpectedAmount(expectedAmount);
        dto.setDiffAmount(diffAmount);
        dto.setHasDiff(qtyDiff.compareTo(BigDecimal.ZERO) != 0
            || priceDiff.compareTo(BigDecimal.ZERO) != 0
            || taxDiff.compareTo(BigDecimal.ZERO) != 0);
        return dto;
    }

    // ==================== 付款计划 ====================

    /**
     * 某张发票的付款计划（demo paymentPlanOf）：只有已挂账/已付款的发票才具备付款计划，
     * 其余一律 none；挂账但补票挂起 → suspended；有申请取申请状态，无申请 → unpaid。
     * req 传该发票最新一条付款申请（无则 null）。
     */
    public static PartnerPaymentPlanViewDTO planOf(FePartnerInvoice inv, FePartnerPaymentPlan req, LocalDate today) {
        int days = daysToDue(inv, today);
        String status = PartnerPlanStatusEnum.NONE.getCode();
        if (PartnerInvoiceStatusEnum.POSTED.getCode().equals(inv.getStatus())
            || PartnerInvoiceStatusEnum.PAID.getCode().equals(inv.getStatus())) {
            if (Boolean.TRUE.equals(inv.getPaymentSuspended())) {
                status = PartnerPlanStatusEnum.SUSPENDED.getCode();
            } else if (req != null) {
                status = req.getStatus();
            } else {
                status = PartnerPlanStatusEnum.UNPAID.getCode();
            }
        }
        PartnerPaymentPlanViewDTO dto = new PartnerPaymentPlanViewDTO();
        dto.setInvoiceId(inv.getId() == null ? null : String.valueOf(inv.getId()));
        dto.setInvoiceNo(inv.getInvoiceNo());
        dto.setPartnerId(inv.getPartnerId() == null ? null : String.valueOf(inv.getPartnerId()));
        dto.setTermDays(inv.getTermDays());
        dto.setDueDate(dueDateOf(inv));
        dto.setGrossAmount(amountWithTax(inv));
        dto.setDeductionTotal(deductionTotal(inv));
        dto.setNetAmount(netPayable(inv));
        dto.setDaysToDue(days);
        dto.setOverdue(days < 0
            && !PartnerInvoiceStatusEnum.PAID.getCode().equals(inv.getStatus())
            && !PartnerInvoiceStatusEnum.RETURNED.getCode().equals(inv.getStatus()));
        dto.setStatus(status);
        dto.setRequestId(req == null || req.getId() == null ? null : String.valueOf(req.getId()));
        return dto;
    }

    /** 付款日期：取审批轨迹里的「付款确认」时间，没有则退回申请时间（demo paidAtOf） */
    public static String paidAtOf(FePartnerPaymentPlan req) {
        for (JsonNode step : readArray(req.getTrail())) {
            if ("付款确认".equals(step.path("stage").asText(""))) {
                String at = step.path("at").asText("");
                if (!at.isBlank()) {
                    return at;
                }
            }
        }
        return req.getAppliedAt();
    }

    // ==================== 指标 ====================

    /** 重复发票号清单：同一发票号出现多次即为重复报销风险（demo duplicateInvoiceNos） */
    public static List<String> duplicateInvoiceNos(List<FePartnerInvoice> invoices) {
        Map<String, Integer> counter = new LinkedHashMap<>();
        for (FePartnerInvoice inv : invoices) {
            counter.merge(inv.getInvoiceNo(), 1, Integer::sum);
        }
        List<String> duplicates = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counter.entrySet()) {
            if (entry.getValue() > 1) {
                duplicates.add(entry.getKey());
            }
        }
        return duplicates;
    }

    /**
     * 发票对账域指标卡口径（demo settlementMetrics）。
     * 本期口径为自然月（yyyy-MM）；待付款金额只统计计划状态非 paid/suspended/none 的净额。
     * payments 需与 invoices 同范围（owner/dept 收敛后）。
     */
    public static PartnerSettlementMetricsDTO metrics(List<FePartnerInvoice> invoices,
                                                      List<FePartnerPaymentPlan> payments, LocalDate today) {
        Map<Long, FePartnerPaymentPlan> firstByInvoice = new HashMap<>();
        for (FePartnerPaymentPlan req : payments) {
            firstByInvoice.putIfAbsent(req.getInvoiceId(), req);
        }
        int invoiceCount = invoices.size();
        int pendingMatchCount = 0;
        int diffCount = 0;
        int completedCount = 0;
        int timelyCount = 0;
        int overdueCount = 0;
        double pendingPayAmount = 0;
        for (FePartnerInvoice inv : invoices) {
            if (PartnerInvoiceStatusEnum.PENDING.getCode().equals(inv.getStatus())) {
                pendingMatchCount++;
            }
            if (PartnerInvoiceStatusEnum.DIFF.getCode().equals(inv.getStatus())) {
                diffCount++;
            }
            if (PartnerInvoiceStatusEnum.MATCHED.getCode().equals(inv.getStatus())
                || PartnerInvoiceStatusEnum.POSTED.getCode().equals(inv.getStatus())
                || PartnerInvoiceStatusEnum.PAID.getCode().equals(inv.getStatus())) {
                completedCount++;
                if (inv.getHandledAt() != null && !inv.getHandledAt().isBlank()
                    && daysBetween(inv.getInvoiceDate(), inv.getHandledAt()) <= MATCH_SLA_DAYS) {
                    timelyCount++;
                }
            }
            if (isOverdue(inv, today)) {
                overdueCount++;
            }
            if (PartnerInvoiceStatusEnum.POSTED.getCode().equals(inv.getStatus())
                || PartnerInvoiceStatusEnum.PAID.getCode().equals(inv.getStatus())) {
                PartnerPaymentPlanViewDTO plan = planOf(inv, firstByInvoice.get(inv.getId()), today);
                if (!PartnerPlanStatusEnum.PAID.getCode().equals(plan.getStatus())
                    && !PartnerPlanStatusEnum.SUSPENDED.getCode().equals(plan.getStatus())
                    && !PartnerPlanStatusEnum.NONE.getCode().equals(plan.getStatus())) {
                    pendingPayAmount += plan.getNetAmount().doubleValue();
                }
            }
        }
        String period = today.toString().substring(0, 7);
        double paidTotalAmount = 0;
        double paidPeriodAmount = 0;
        for (FePartnerPaymentPlan req : payments) {
            if (!PartnerPaymentStatusEnum.PAID.getCode().equals(req.getStatus())) {
                continue;
            }
            double amount = req.getAmount() == null ? 0 : req.getAmount().doubleValue();
            paidTotalAmount += amount;
            String paidAt = paidAtOf(req);
            if (paidAt != null && paidAt.length() >= 7 && period.equals(paidAt.substring(0, 7))) {
                paidPeriodAmount += amount;
            }
        }
        PartnerSettlementMetricsDTO dto = new PartnerSettlementMetricsDTO();
        dto.setInvoiceCount(invoiceCount);
        dto.setPendingMatchCount(pendingMatchCount);
        dto.setDiffCount(diffCount);
        dto.setDiffRate(invoiceCount == 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
            : round4((double) diffCount / invoiceCount));
        dto.setReconcileTimelyRate(completedCount == 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
            : round4((double) timelyCount / completedCount));
        dto.setPendingPayAmount(round2(pendingPayAmount));
        dto.setPaidPeriodAmount(round2(paidPeriodAmount));
        dto.setPaidTotalAmount(round2(paidTotalAmount));
        dto.setOverdueInvoiceCount(overdueCount);
        dto.setDuplicateInvoiceCount(duplicateInvoiceNos(invoices).size());
        return dto;
    }

    // ==================== 内部工具 ====================

    /** 金额统一保留两位（demo round2） */
    public static BigDecimal round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** 比对差值与比率保留四位避免浮点噪声（demo round4） */
    public static BigDecimal round4(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP);
    }

    private static int daysBetween(String from, String to) {
        LocalDate start = parseDate(from);
        LocalDate end = parseDate(to);
        if (start == null || end == null) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(start, end);
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static List<JsonNode> readArray(String json) {
        List<JsonNode> list = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return list;
        }
        try {
            JsonNode node = JSON.readTree(json);
            if (node != null && node.isArray()) {
                node.forEach(list::add);
            }
        } catch (Exception e) {
            // 非法 JSON 按空数组兜底，不让派生口径抛 500
        }
        return list;
    }
}