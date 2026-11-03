package org.flowengine.crm.infrastructure.report;

import static org.flowengine.crm.infrastructure.report.CrmReportSpec.cnt;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.customerLevelName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.customerSourceName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.customerStatusName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.deptName;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.eq;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.n;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.seg;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.sum;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.t;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportSource;

/**
 * 维度型报表的定义（8 张）。
 *
 * <p>20261030-chenweihua：这一组报表的共同点是「按客户的一个属性把指标摊开」，
 * 其中「回款总额」来自回款单表 —— 回款单上只有 customer_id，没有城市 / 行业，
 * 所以按客户取回两组明细，在内存里按客户映射到维度再合计（{@link MergeMode#BY_CUSTOMER}）。
 */
final class CrmReportDimensionCatalog {

    /** 维度分布报表的取数上限：客户明细在内存里分组，超出上限的部分按上限截断 */
    private static final int DIMENSION_LIMIT = 20000;

    private CrmReportDimensionCatalog() {
    }

    /** 全部维度型报表 */
    static void register() {
        CrmReportCatalog.put(dimCity());
        CrmReportCatalog.put(dimIndustry());
        CrmReportCatalog.put(dimStatus());
        CrmReportCatalog.put(dimLevel());
        CrmReportCatalog.put(dimSource());
        CrmReportCatalog.put(dimFollowTarget());
        CrmReportCatalog.put(dimFollowType());
        CrmReportCatalog.put(dimFollowCount());
    }

    /** 所在城市 */
    private static CrmReportDefinition dimCity() {
        return dimension("dim-city", "所在城市", "city");
    }

    /** 所属行业 */
    private static CrmReportDefinition dimIndustry() {
        return dimension("dim-industry", "所属行业", "industry");
    }

    /** 客户状态 */
    private static CrmReportDefinition dimStatus() {
        return dimension("dim-status", "客户状态", customerStatusName());
    }

    /** 客户星级 */
    private static CrmReportDefinition dimLevel() {
        return dimension("dim-level", "客户星级", customerLevelName());
    }

    /** 客户来源 */
    private static CrmReportDefinition dimSource() {
        return dimension("dim-source", "客户来源", customerSourceName());
    }

    /**
     * 客户维度分布报表。
     *
     * <p>父段取客户明细（带维度值与客户 id），子段取回款明细（带客户 id 与金额），
     * 引擎按客户 id 把回款挂回客户，再按维度值合计。
     */
    private static CrmReportDefinition dimension(String key, String title, String dimensionExpression) {
        return CrmReportDefinition.of(key, title)
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group(dimensionExpression, "name")
                        .limit(DIMENSION_LIMIT)
                        .hidden(t("customerId", "id"))
                        .field(n("followupCount", "followup_count"))
                        .field(n("dealCount", "deal_count"))
                        .field(n("dealAmount", "total_amount")))
                .segment(seg(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .limit(DIMENSION_LIMIT)
                        .hidden(t("customerId", "customer_id"))
                        .field(n("receivedAmount", "amount")))
                .merge(MergeMode.BY_CUSTOMER, "name")
                .mergeCount("newCustomer")
                .derive(Derivation.shareTotal("newRatio", "newCustomer"))
                .summary(new SummaryGroup(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .item(cnt("c", "新增客户")));
    }

    /** 跟进对象 */
    private static CrmReportDefinition dimFollowTarget() {
        return CrmReportDefinition.of("dim-follow-target", "跟进对象")
                .segment(seg(CrmReportSource.FOLLOWUP)
                        .dateColumn("follow_time")
                        .ownerColumn("creator_id")
                        .group("creator_name", "employeeName")
                        .field(t("deptName", "MAX(" + deptName("fe_crm_followup") + ")"))
                        .field(n("followupCount", "COUNT(1)"))
                        .field(n("leadCount", followCountOf("lead")))
                        .field(n("customerCount", followCountOf("customer")))
                        .field(n("opportunityCount", followCountOf("opportunity")))
                        .field(n("orderCount", followCountOf("order"))))
                .summary(new SummaryGroup(CrmReportSource.FOLLOWUP)
                        .dateColumn("follow_time")
                        .item(cnt("c", "跟进次数"))
                        .item(SummaryItem.of("leadCount", "跟进线索次数", followCountOf("lead"), null))
                        .item(SummaryItem.of("customerCount", "跟进客户次数", followCountOf("customer"), null))
                        .item(SummaryItem.of("opportunityCount", "跟进商机次数", followCountOf("opportunity"), null))
                        .item(SummaryItem.of("orderCount", "跟进订单次数", followCountOf("order"), null)));
    }

    /** 跟进类型 */
    private static CrmReportDefinition dimFollowType() {
        return CrmReportDefinition.of("dim-follow-type", "跟进类型")
                .segment(seg(CrmReportSource.FOLLOWUP)
                        .dateColumn("follow_time")
                        .ownerColumn("creator_id")
                        .group("creator_name", "employeeName")
                        .field(t("deptName", "MAX(" + deptName("fe_crm_followup") + ")"))
                        .field(n("followupCount", "COUNT(1)"))
                        .field(n("visit", typeCountOf("visit")))
                        .field(n("phone", typeCountOf("phone")))
                        .field(n("wechat", typeCountOf("wechat")))
                        .field(n("sms", typeCountOf("sms")))
                        .field(n("email", typeCountOf("email")))
                        .field(n("qq", typeCountOf("qq")))
                        .field(n("other", typeCountOf("other"))))
                .summary(new SummaryGroup(CrmReportSource.FOLLOWUP)
                        .dateColumn("follow_time")
                        .item(cnt("c", "跟进次数"))
                        .item(SummaryItem.of("visit", "到访", typeCountOf("visit"), null))
                        .item(SummaryItem.of("phone", "电话", typeCountOf("phone"), null))
                        .item(SummaryItem.of("wechat", "微信", typeCountOf("wechat"), null))
                        .item(SummaryItem.of("sms", "短信", typeCountOf("sms"), null))
                        .item(SummaryItem.of("email", "邮件", typeCountOf("email"), null))
                        .item(SummaryItem.of("qq", "QQ", typeCountOf("qq"), null))
                        .item(SummaryItem.of("other", "其它", typeCountOf("other"), null)));
    }

    /**
     * 跟进次数（目标与完成）。
     *
     * <p>口径取业绩目标表里的「跟进次数」指标：目标数量取目标值，完成数量取已达成值。
     */
    private static CrmReportDefinition dimFollowCount() {
        String period = "CASE WHEN year IS NULL OR month IS NULL THEN '未知' "
                + "ELSE TO_CHAR(make_date(year, month, 1), 'YYYY-MM') END";
        return CrmReportDefinition.of("dim-follow-count", "跟进次数")
                .segment(seg(CrmReportSource.TARGET)
                        .condition(eq("metric", "followup"))
                        .condition(eq("period", "month"))
                        .group(period, "time")
                        .field(n("targetCount", "COALESCE(SUM(target_count), 0)"))
                        .field(n("finishCount", "COALESCE(SUM(achieved_count), 0)")))
                .derive(Derivation.ratio("finishRate", "finishCount", "targetCount"))
                .summary(new SummaryGroup(CrmReportSource.TARGET)
                        .condition(eq("metric", "followup"))
                        .condition(eq("period", "month"))
                        .item(SummaryItem.of("targetCount", "目标数量", "COALESCE(SUM(target_count), 0)", null))
                        .item(SummaryItem.of("finishCount", "完成数量", "COALESCE(SUM(achieved_count), 0)", null))
                        .item(SummaryItem.derived("finishRate", "完成率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "完成数量", "目标数量")));
    }

    /** 跟进对象计数表达式 */
    private static String followCountOf(String bizType) {
        return "COALESCE(SUM(CASE WHEN biz_type = '" + bizType + "' THEN 1 ELSE 0 END), 0)";
    }

    /** 跟进类型计数表达式 */
    private static String typeCountOf(String followType) {
        return "COALESCE(SUM(CASE WHEN follow_type = '" + followType + "' THEN 1 ELSE 0 END), 0)";
    }
}
