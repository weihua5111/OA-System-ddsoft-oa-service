package org.flowengine.crm.infrastructure.report;

import static org.flowengine.crm.infrastructure.report.CrmReportSpec.cnt;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.countryOfProvince;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.creatorName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.eq;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.monthOf;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.n;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.orderProductsCategoryText;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.orderProductsText;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.productSum;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.seg;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.sum;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.t;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportSource;

/**
 * 汇总型报表的定义（10 张）。
 *
 * <p>：这一组报表的共同点是「按某个维度把多张表的数字并到一行上」，
 * 所以分成三种合并方式：
 * <ul>
 *   <li>按产品合并（{@code PRODUCT}）：订单的关联产品是 jsonb 数组，先摊平再分组；</li>
 *   <li>按分组值合并（{@code BY_GROUP}）：四张业务表各自按同一个维度分组，再把分组并成一行
 *       （新增线索 / 新增商机 / 新增客户 / 新增订单 就是这么来的）；</li>
 *   <li>单段分组（{@code NONE} + 分组表达式）：只有一张表要分组。</li>
 * </ul>
 */
final class CrmReportGroupCatalog {

    private CrmReportGroupCatalog() {
    }

    /** 全部汇总型报表 */
    static void register() {
        CrmReportCatalog.put(groupProduct());
        CrmReportCatalog.put(groupCategory());
        CrmReportCatalog.put(groupTime());
        CrmReportCatalog.put(groupCreateBy());
        CrmReportCatalog.put(groupCreateTime());
        CrmReportCatalog.put(groupOwner());
        CrmReportCatalog.put(groupCountry());
        CrmReportCatalog.put(groupProvince());
        CrmReportCatalog.put(groupPaymentPlan());
        CrmReportCatalog.put(groupDealOpportunity());
    }

    /** 按产品汇总 */
    private static CrmReportDefinition groupProduct() {
        return CrmReportDefinition.of("group-product", "按产品汇总")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .hidden(t("productsJson", orderProductsText()))
                        .hidden(t("orderMonth", monthOf("order_date"))))
                .product("name", "productNo", null, "qty", "amount")
                .derive(Derivation.average("avgUnitPrice", "amount", "qty"))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .item(SummaryItem.of("qty", "销售数量", productSum("products", "quantity"), null))
                        .item(SummaryItem.of("amount", "销售金额", productSum("products", "amount"), "¥")));
    }

    /**
     * 按分类汇总。
     *
     * <p>：产品主数据表与产品分类树建好之后，
     * 这张报表从「明确报未实现」变成真能出数。
     * 口径与《按产品汇总》一致（只算已审批通过的订单），差别只在分组维度：
     * 订单的关联产品摊平后按一级分类分组。
     *
     * <p>为什么按一级分类：产品挂在分类树的第三级，按最细一级汇总会退化成
     * 「一行一个产品」—— 那不是汇总，是把《按产品汇总》换个名字。
     */
    private static CrmReportDefinition groupCategory() {
        return CrmReportDefinition.of("group-category", "按分类汇总")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .hidden(t("productsJson", orderProductsCategoryText()))
                        .hidden(t("orderMonth", monthOf("order_date"))))
                .productCategory("name", "qty", "amount")
                .derive(Derivation.average("avgUnitPrice", "amount", "qty"))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .item(SummaryItem.of("qty", "销售数量", productSum("products", "quantity"), null))
                        .item(SummaryItem.of("amount", "销售金额", productSum("products", "amount"), "¥")));
    }

    /** 按时间汇总 */
    private static CrmReportDefinition groupTime() {
        return CrmReportDefinition.of("group-time", "按时间汇总")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .hidden(t("productsJson", orderProductsText()))
                        .hidden(t("orderMonth", monthOf("order_date"))))
                .product(null, null, "time", "qty", "amount")
                .derive(Derivation.growth("salesGrowth", "amount"))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .item(SummaryItem.of("qty", "销售数量", productSum("products", "quantity"), null))
                        .item(SummaryItem.of("amount", "销售金额", productSum("products", "amount"), "¥")));
    }

    /** 按创建人员汇总 */
    private static CrmReportDefinition groupCreateBy() {
        return CrmReportDefinition.of("group-create-by", "按创建人员汇总")
                .segment(seg(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .group(creatorName("fe_crm_lead"), "employeeName")
                        .groupBy("create_by")
                        .field(n("leadCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("create_time")
                        .group(creatorName("fe_crm_opportunity"), "employeeName")
                        .groupBy("create_by")
                        .field(n("opportunityCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group(creatorName("fe_crm_customer"), "employeeName")
                        .groupBy("create_by")
                        .field(t("deptName", "MAX(dept_name)"))
                        .field(n("customerCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("create_time")
                        .group(creatorName("fe_crm_order"), "employeeName")
                        .groupBy("create_by")
                        .field(n("orderCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "employeeName")
                .summary(new SummaryGroup(CrmReportSource.LEAD).dateColumn("create_time").item(cnt("c", "新增线索")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY).dateColumn("create_time")
                        .item(cnt("c", "新增商机")))
                .summary(new SummaryGroup(CrmReportSource.CUSTOMER).dateColumn("create_time")
                        .item(cnt("c", "新增客户")))
                .summary(new SummaryGroup(CrmReportSource.ORDER).dateColumn("create_time")
                        .item(cnt("c", "新增订单")));
    }

    /** 按创建时间汇总 */
    private static CrmReportDefinition groupCreateTime() {
        return CrmReportDefinition.of("group-create-time", "按创建时间汇总")
                .segment(seg(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .group(monthOf("create_time"), "time")
                        .field(n("leadCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("create_time")
                        .group(monthOf("create_time"), "time")
                        .field(n("opportunityCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group(monthOf("create_time"), "time")
                        .field(n("customerCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("create_time")
                        .group(monthOf("create_time"), "time")
                        .field(n("orderCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "time")
                .summary(new SummaryGroup(CrmReportSource.LEAD).dateColumn("create_time").item(cnt("c", "新增线索")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY).dateColumn("create_time")
                        .item(cnt("c", "新增商机")))
                .summary(new SummaryGroup(CrmReportSource.CUSTOMER).dateColumn("create_time")
                        .item(cnt("c", "新增客户")))
                .summary(new SummaryGroup(CrmReportSource.ORDER).dateColumn("create_time")
                        .item(cnt("c", "新增订单")));
    }

    /** 按负责人员汇总 */
    private static CrmReportDefinition groupOwner() {
        return CrmReportDefinition.of("group-owner", "按负责人员汇总")
                .segment(seg(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .group("owner_name", "employeeName")
                        .field(n("leadCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("create_time")
                        .group("owner_name", "employeeName")
                        .field(n("opportunityCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group("owner_name", "employeeName")
                        .field(t("deptName", "MAX(dept_name)"))
                        .field(n("customerCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("create_time")
                        .group("owner_name", "employeeName")
                        .field(n("orderCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "employeeName")
                .summary(new SummaryGroup(CrmReportSource.LEAD).dateColumn("create_time").item(cnt("c", "新增线索")))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY).dateColumn("create_time")
                        .item(cnt("c", "新增商机")))
                .summary(new SummaryGroup(CrmReportSource.CUSTOMER).dateColumn("create_time")
                        .item(cnt("c", "新增客户")))
                .summary(new SummaryGroup(CrmReportSource.ORDER).dateColumn("create_time")
                        .item(cnt("c", "新增订单")));
    }

    /** 按国家分布 */
    private static CrmReportDefinition groupCountry() {
        return CrmReportDefinition.of("group-country", "按国家分布")
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group(countryOfProvince(), "name")
                        .field(n("newCustomer", "COUNT(1)")))
                .derive(Derivation.shareTotal("newRatio", "newCustomer"))
                .derive(Derivation.rankDesc("rank", "newCustomer"));
    }

    /** 按省份分布 */
    private static CrmReportDefinition groupProvince() {
        return CrmReportDefinition.of("group-province", "按省份分布")
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group("province", "name")
                        .field(n("newCustomer", "COUNT(1)")))
                .derive(Derivation.shareTotal("newRatio", "newCustomer"))
                .derive(Derivation.rankDesc("rank", "newCustomer"));
    }

    /**
     * 回款计划汇总。
     *
     * <p><b>「未完成金额」（列）与「未成交金额」（摘要）两处文案不同是有意保留，不是笔误</b>：
     * 前端定义表（registry.ts，20261030 注释）写明「原型表头是 …未完成金额…，
     * 汇总条却写 …未成交金额… —— 原型自己两处文案不同，两处都按原文保留」。
     * 而契约要求后端逐字跟随前端：统计条按 label 取值（CrmReportPage.vue 把
     * summary 列表按 label 折成字典），列文案表是由前端定义表生成的产物 ——
     * 后端把任何一处改成与另一处相同，都会让前端对应位置取不到值（统计条空着）
     * 或契约校验（check-report-contract.mjs）报漂移。
     * 统一文案必须前端先改定义表、后端再跑生成器跟随，单改后端做不到。
     * 两处数值口径相同：计划回款金额 − 已完成金额（MINUS）。
     */
    private static CrmReportDefinition groupPaymentPlan() {
        return CrmReportDefinition.of("group-payment-plan", "回款计划汇总")
                .segment(seg(CrmReportSource.PAYMENT_PLAN)
                        .dateColumn("plan_date")
                        .group(monthOf("plan_date"), "time")
                        .field(n("targetAmount", "COALESCE(SUM(plan_amount), 0)"))
                        .field(n("receivedAmount", "COALESCE(SUM(received_amount), 0)")))
                .segment(seg(CrmReportSource.INVOICE)
                        .dateColumn("invoice_date")
                        .condition(eq("status", "issued"))
                        .group(monthOf("invoice_date"), "time")
                        .field(n("invoicedAmount", "COALESCE(SUM(amount), 0)")))
                .merge(MergeMode.BY_GROUP, "time")
                .derive(Derivation.ratio("finishRate", "receivedAmount", "targetAmount"))
                .derive(Derivation.minus("unfinishedAmount", "targetAmount", "receivedAmount"))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT_PLAN)
                        .dateColumn("plan_date")
                        .item(sum("planAmount", "计划回款金额", "plan_amount", "¥"))
                        .item(sum("receivedAmount", "已完成金额", "received_amount", "¥"))
                        .item(SummaryItem.derived("finishRate", "完成率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "已完成金额", "计划回款金额"))
                        .item(SummaryItem.derived("unfinishedAmount", "未成交金额", "¥",
                                CrmReportDefinition.SummaryOp.MINUS, "计划回款金额", "已完成金额")))
                .summary(new SummaryGroup(CrmReportSource.INVOICE)
                        .dateColumn("invoice_date")
                        .condition(eq("status", "issued"))
                        .item(sum("invoicedAmount", "已开票金额", "amount", "¥")));
    }

    /** 成交商机汇总 */
    private static CrmReportDefinition groupDealOpportunity() {
        return CrmReportDefinition.of("group-deal-opportunity", "成交商机汇总")
                .segment(seg(CrmReportSource.OPPORTUNITY)
                        .dateColumn("actual_close_date")
                        .condition(eq("stage", "won"))
                        .group(monthOf("actual_close_date"), "time")
                        .field(n("dealCount", "COUNT(1)"))
                        .field(n("dealAmount", "COALESCE(SUM(amount), 0)")))
                .derive(Derivation.growth("dealCountGrowth", "dealCount"))
                .derive(Derivation.growth("dealAmountGrowth", "dealAmount"))
                .derive(Derivation.average("avgAmount", "dealAmount", "dealCount"))
                .summary(new SummaryGroup(CrmReportSource.OPPORTUNITY)
                        .dateColumn("actual_close_date")
                        .condition(eq("stage", "won"))
                        .item(cnt("c", "成交商机"))
                        .item(sum("amount", "成交金额", "amount", "¥")));
    }
}
