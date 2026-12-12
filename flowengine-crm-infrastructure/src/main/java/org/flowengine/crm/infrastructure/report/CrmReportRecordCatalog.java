package org.flowengine.crm.infrastructure.report;

import static org.flowengine.crm.infrastructure.report.CrmReportSpec.cnt;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.creatorName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.eq;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.n;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.opportunitySourceName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.orderOwnerName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.orderProducts;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.seg;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.sum;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.t;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportSource;

/**
 * 记录型报表的定义（12 张）。
 *
 * <p>：这一组报表的共同点是「一段时间内产生的业务单据」，
 * 所以口径统一为：按各自的业务时间列过滤，取窗口内的单据明细。
 * 业务时间列各不相同 ——
 * 线索 / 客户 / 商机 / 订单记录报表按创建时间，
 * 成交订单报表按签单日期，开票记录按开票日期，回款记录按回款日期，
 * 计划回款按计划回款日期，销售漏斗与销售预测按预计签单日期。
 */
final class CrmReportRecordCatalog {

    private CrmReportRecordCatalog() {
    }

    /** 全部记录型报表 */
    static void register() {
        CrmReportCatalog.put(leadRecord());
        CrmReportCatalog.put(customerRecord());
        CrmReportCatalog.put(opportunityRecord());
        CrmReportCatalog.put(orderRecord());
        CrmReportCatalog.put(dealOrder());
        CrmReportCatalog.put(dealOrderDetail());
        CrmReportCatalog.put(dealOpportunity());
        CrmReportCatalog.put(invoiceRecord());
        CrmReportCatalog.put(paymentRecord());
        CrmReportCatalog.put(paymentPlanRecord());
        CrmReportCatalog.put(salesFunnel());
        CrmReportCatalog.put(salesForecast());
    }

    /** 线索记录报表 */
    private static CrmReportDefinition leadRecord() {
        return CrmReportDefinition.of("lead-record", "线索记录报表")
                .segment(seg(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .statusColumn("status")
                        .sourceColumn("source")
                        .field(t("customerName", "customer_name"))
                        .field(t("contactName", "contact_name"))
                        .field(t("status", "status"))
                        .field(t("createTime", "create_time"))
                        .field(t("creatorName", creatorName("fe_crm_lead")))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .statusColumn("status")
                        .sourceColumn("source")
                        .item(cnt("cnt", "线索记录")))
                .paged(true);
    }

    /** 客户记录报表 */
    private static CrmReportDefinition customerRecord() {
        return CrmReportDefinition.of("customer-record", "客户记录报表")
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .statusColumn("status")
                        .sourceColumn("source")
                        .field(t("customerName", "customer_name"))
                        .field(t("status", "status"))
                        .field(t("level", "level"))
                        .field(t("firstContact", "first_contact_name"))
                        .field(t("creatorName", creatorName("fe_crm_customer")))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .statusColumn("status")
                        .sourceColumn("source")
                        .item(cnt("cnt", "客户数量")))
                .paged(true);
    }

    /** 商机记录报表 */
    private static CrmReportDefinition opportunityRecord() {
        return CrmReportDefinition.of("opportunity-record", "商机记录报表")
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("create_time")
                        .stageColumn("stage")
                        .field(t("title", "opp_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("stage", "stage"))
                        .field(t("createTime", "create_time"))
                        .field(t("creatorName", creatorName("fe_crm_opportunity")))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY)
                        .dateColumn("create_time")
                        .stageColumn("stage")
                        .item(cnt("cnt", "商机数量")))
                .paged(true);
    }

    /** 订单记录报表 */
    private static CrmReportDefinition orderRecord() {
        return CrmReportDefinition.of("order-record", "订单记录报表")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("create_time")
                        .statusColumn("order_status")
                        .field(t("title", "order_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("approvalStatus", "order_status"))
                        .field(t("createTime", "create_time"))
                        .field(t("creatorName", creatorName("fe_crm_order")))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("create_time")
                        .statusColumn("order_status")
                        .item(cnt("cnt", "订单数量"))
                        .item(sum("totalAmount", "订单总金额", "amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(sum("paidAmount", "已回款金额", "amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(SummaryItem.derived("unpaidAmount", "未回款金额", "¥",
                                CrmReportDefinition.SummaryOp.MINUS, "订单总金额", "已回款金额")))
                .paged(true);
    }

    /** 成交订单报表 */
    private static CrmReportDefinition dealOrder() {
        return CrmReportDefinition.of("deal-order", "成交订单报表")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .statusColumn("order_status")
                        .field(t("title", "order_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("approvalStatus", "order_status"))
                        .field(t("createTime", "create_time"))
                        .field(t("creatorName", creatorName("fe_crm_order")))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .item(cnt("cnt", "新增订单"))
                        .item(sum("totalAmount", "订单总金额", "amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(sum("paidAmount", "已回款金额", "amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(SummaryItem.derived("unpaidAmount", "未回款金额", "¥",
                                CrmReportDefinition.SummaryOp.MINUS, "订单总金额", "已回款金额")))
                .paged(true);
    }

    /** 成交订单报表（产品明细） */
    private static CrmReportDefinition dealOrderDetail() {
        return CrmReportDefinition.of("deal-order-detail", "成交订单报表（产品明细）")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .statusColumn("order_status")
                        .field(t("title", "order_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("createTime", "create_time"))
                        .field(n("totalAmount", "amount"))
                        .field(t("signDate", "order_date"))
                        .field(t("products", orderProducts("fe_crm_order"))))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .item(cnt("cnt", "订单数量"))
                        .item(sum("totalAmount", "订单总金额", "amount", "¥")))
                .paged(true);
    }

    /**
     * 成交商机报表。
     *
     * <p>「商机来源」列取 fe_crm_opportunity.source ——
     * BP-09（V20261030_02）已把这一列补进商机表，编码与线索 / 客户来源同一套，
     * 所以展示口径跟随《客户来源》维度报表翻成中文（{@link CrmReportSpec#opportunitySourceName()}），
     * 而不是把 visit / referral 这样的编码原样丢给页面。
     * 来源筛选与线索 / 客户记录报表同口径：筛选入参 source 落到 source 列。
     */
    private static CrmReportDefinition dealOpportunity() {
        return CrmReportDefinition.of("deal-opportunity", "成交商机报表")
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("actual_close_date")
                        .condition(eq("stage", "won"))
                        .stageColumn("stage")
                        .sourceColumn("source")
                        .field(t("title", "opp_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("stage", "stage"))
                        .field(t("dealDate", "actual_close_date"))
                        .field(t("source", opportunitySourceName()))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY)
                        .dateColumn("actual_close_date")
                        .condition(eq("stage", "won"))
                        .sourceColumn("source")
                        .item(cnt("cnt", "新增商机")))
                .paged(true);
    }

    /** 开票记录报表 */
    private static CrmReportDefinition invoiceRecord() {
        return CrmReportDefinition.of("invoice-record", "开票记录报表")
                .segment(seg(CrmReportSource.INVOICE)
                        .dateColumn("invoice_date")
                        .condition(eq("status", "issued"))
                        .field(t("orderTitle", "order_no"))
                        .field(t("invoiceDate", "invoice_date"))
                        .field(t("invoiceType", "invoice_type"))
                        .field(n("amount", "amount"))
                        .field(t("handlerName", "owner_name"))
                        .field(t("orderOwnerName", orderOwnerName("fe_crm_invoice"))))
                .summary(new SummaryGroup(CrmReportSource.INVOICE)
                        .dateColumn("invoice_date")
                        .condition(eq("status", "issued"))
                        .item(sum("totalAmount", "已开票金额", "amount", "¥")))
                .paged(true);
    }

    /** 回款记录报表 */
    private static CrmReportDefinition paymentRecord() {
        return CrmReportDefinition.of("payment-record", "回款记录报表")
                .segment(seg(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .field(t("orderTitle", "order_no"))
                        .field(t("customerName", "customer_name"))
                        .field(t("paymentDate", "payment_date"))
                        .field(n("amount", "amount"))
                        .field(t("method", "method"))
                        .field(t("orderOwnerName", orderOwnerName("fe_crm_payment"))))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(sum("totalAmount", "已完成金额", "amount", "¥")))
                .paged(true);
    }

    /** 计划回款报表 */
    private static CrmReportDefinition paymentPlanRecord() {
        return CrmReportDefinition.of("payment-plan-record", "计划回款报表")
                .segment(seg(CrmReportSource.PAYMENT_PLAN)
                        .dateColumn("plan_date")
                        .field(t("orderTitle", "order_no"))
                        .field(t("customerName", "customer_name"))
                        .field(t("planDate", "plan_date"))
                        .field(n("amount", "plan_amount"))
                        .field(t("period", "'第' || ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY plan_date) "
                                + "|| '期(共' || COUNT(*) OVER (PARTITION BY order_id) || '期)'"))
                        .field(t("orderOwnerName", orderOwnerName("fe_crm_payment_plan"))))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT_PLAN)
                        .dateColumn("plan_date")
                        .item(sum("totalAmount", "计划回款金额", "plan_amount", "¥")))
                .paged(true);
    }

    /**
     * 销售漏斗报表。
     *
     * <p><b>与《销售预测报表》定义同构是有意设计，不是漏写</b>：
     * 前端定义表（registry.ts）里 sales-funnel 与 sales-forecast 两条定义的
     * 列 / 统计条 / 筛选 / 说明角标逐字相同 —— 两张「记录报表」本来就是同一张商机明细表。
     * 漏斗与预测的口径差异在另外两张「分析」页上：
     * 《销售漏斗分析》走 {@code /crm/stat/funnel}（按销售阶段算转化率），
     * 《销售预测分析》走 {@code /crm/stat/forecast}（按预计签单月份分组），
     * 不经过本定义表。给这两张记录报表造出不同的取数口径反而会与前端契约对不上。
     */
    private static CrmReportDefinition salesFunnel() {
        return CrmReportDefinition.of("sales-funnel", "销售漏斗报表")
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("expected_close_date")
                        .stageColumn("stage")
                        .field(t("title", "opp_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("expectDate", "expected_close_date"))
                        .field(n("expectAmount", "amount"))
                        .field(t("stage", "stage"))
                        .field(n("probability", "probability"))
                        .field(n("probabilityAmount", "amount * probability / 100"))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY)
                        .dateColumn("expected_close_date")
                        .stageColumn("stage")
                        .item(cnt("cnt", "商机数量"))
                        .item(sum("expectAmount", "预计销售金额", "amount", "¥"))
                        .item(SummaryItem.of("probabilityAmount", "概率金额",
                                "COALESCE(SUM(amount * probability / 100), 0)", "¥")))
                .paged(true);
    }

    /**
     * 销售预测报表。
     *
     * <p>与《销售漏斗报表》定义同构是有意设计（取证见 {@link #salesFunnel()} 的说明）：
     * 前端两张记录报表的定义逐字相同，预测的「按预计签单月份分组」口径
     * 在《销售预测分析》页（{@code /crm/stat/forecast}）上，不在本定义里。
     */
    private static CrmReportDefinition salesForecast() {
        return CrmReportDefinition.of("sales-forecast", "销售预测报表")
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("expected_close_date")
                        .stageColumn("stage")
                        .field(t("title", "opp_name"))
                        .field(t("customerName", "customer_name"))
                        .field(t("expectDate", "expected_close_date"))
                        .field(n("expectAmount", "amount"))
                        .field(t("stage", "stage"))
                        .field(n("probability", "probability"))
                        .field(n("probabilityAmount", "amount * probability / 100"))
                        .field(t("ownerName", "owner_name")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY)
                        .dateColumn("expected_close_date")
                        .stageColumn("stage")
                        .item(cnt("cnt", "商机数量"))
                        .item(sum("expectAmount", "预计销售金额", "amount", "¥"))
                        .item(SummaryItem.of("probabilityAmount", "概率金额",
                                "COALESCE(SUM(amount * probability / 100), 0)", "¥")))
                .paged(true);
    }
}
