package org.flowengine.crm.infrastructure.report;

import static org.flowengine.crm.infrastructure.report.CrmReportSpec.cnt;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.eq;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.monthOf;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.n;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.seg;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.sum;
import static org.flowengine.crm.infrastructure.report.CrmReportSpec.t;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ChartSeries;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportSource;

/**
 * 业务域型报表的定义（9 张）。
 *
 * <p>：这一组报表的共同点是「跨业务域取数」——
 * 成交金额要把目标表和订单表并起来，办公数据统计要把审批、任务、工作报告三张表并起来。
 */
final class CrmReportDomainCatalog {

    private CrmReportDomainCatalog() {
    }

    /** 全部业务域型报表 */
    static void register() {
        CrmReportCatalog.put(moneyDeal());
        CrmReportCatalog.put(moneyPayment());
        CrmReportCatalog.put(massSms());
        CrmReportCatalog.put(massEmail());
        CrmReportCatalog.put(domainOffice());
        CrmReportCatalog.put(domainWorkOrder());
        CrmReportCatalog.put(domainApproval());
        CrmReportCatalog.put(customerTop10());
        CrmReportCatalog.put(customerContact());
    }

    /** 成交金额 */
    private static CrmReportDefinition moneyDeal() {
        return CrmReportDefinition.of("money-deal", "成交金额")
                .segment(seg(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .group(monthOf("order_date"), "time")
                        .field(n("dealAmount", "COALESCE(SUM(amount), 0)"))
                        .field(n("dealCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.TARGET)
                        .condition(eq("metric", "amount"))
                        .condition(eq("period", "month"))
                        .group(targetPeriod(), "time")
                        .field(n("targetAmount", "COALESCE(SUM(target_amount), 0)")))
                .merge(MergeMode.BY_GROUP, "time")
                .derive(Derivation.ratio("finishRate", "dealAmount", "targetAmount"))
                .derive(Derivation.average("avgAmount", "dealAmount", "dealCount"))
                .chart(new ChartSeries("目标金额", "time", "targetAmount"))
                .chart(new ChartSeries("成交金额", "time", "dealAmount"))
                .summary(new SummaryGroup(CrmReportSource.TARGET)
                        .condition(eq("metric", "amount"))
                        .condition(eq("period", "month"))
                        .item(sum("targetAmount", "目标金额", "target_amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.ORDER)
                        .dateColumn("order_date")
                        .condition(eq("order_status", "approved"))
                        .item(sum("dealAmount", "成交金额", "amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.TARGET)
                        .condition(eq("metric", "amount"))
                        .condition(eq("period", "month"))
                        .item(SummaryItem.derived("finishRate", "完成率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "成交金额", "目标金额")));
    }

    /** 回款金额 */
    private static CrmReportDefinition moneyPayment() {
        return CrmReportDefinition.of("money-payment", "回款金额")
                .segment(seg(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .group(monthOf("payment_date"), "time")
                        .field(n("receivedAmount", "COALESCE(SUM(amount), 0)")))
                .segment(seg(CrmReportSource.TARGET)
                        .condition(eq("metric", "amount"))
                        .condition(eq("period", "month"))
                        .group(targetPeriod(), "time")
                        .field(n("targetAmount", "COALESCE(SUM(target_amount), 0)")))
                .merge(MergeMode.BY_GROUP, "time")
                .derive(Derivation.ratio("finishRate", "receivedAmount", "targetAmount"))
                .chart(new ChartSeries("目标金额", "time", "targetAmount"))
                .chart(new ChartSeries("回款金额", "time", "receivedAmount"))
                .summary(new SummaryGroup(CrmReportSource.TARGET)
                        .condition(eq("metric", "amount"))
                        .condition(eq("period", "month"))
                        .item(sum("targetAmount", "目标金额", "target_amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(sum("receivedAmount", "回款金额", "amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.TARGET)
                        .condition(eq("metric", "amount"))
                        .condition(eq("period", "month"))
                        .item(SummaryItem.derived("finishRate", "完成率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "回款金额", "目标金额")));
    }

    /**
     * 短信群发分析。
     *
     * <p>转化线索数的口径：线索表与群发任务之间没有关联字段，
     * 无法把线索归因到某一次群发，所以这里取同一期间新增的线索数。
     */
    private static CrmReportDefinition massSms() {
        return CrmReportDefinition.of("mass-sms", "短信群发分析")
                .segment(seg(CrmReportSource.SMS_TASK)
                        .dateColumn("send_time")
                        .group(monthOf("send_time"), "time")
                        .field(n("sendCount", "COALESCE(SUM(sent_count), 0)"))
                        .field(n("arriveCount", "COALESCE(SUM(arrive_count), 0)")))
                .segment(seg(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .group(monthOf("create_time"), "time")
                        .field(n("leadCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "time")
                .derive(Derivation.ratio("arriveRate", "arriveCount", "sendCount"))
                .derive(Derivation.ratio("leadRate", "leadCount", "sendCount"))
                .summary(new SummaryGroup(CrmReportSource.SMS_TASK)
                        .dateColumn("send_time")
                        .item(sum("sendCount", "发送条数", "sent_count", null))
                        .item(sum("arriveCount", "短信到达数", "arrive_count", null)))
                .summary(new SummaryGroup(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .item(cnt("leadCount", "转化线索数")))
                .summary(new SummaryGroup(CrmReportSource.SMS_TASK)
                        .dateColumn("send_time")
                        .item(SummaryItem.derived("arriveRate", "到达率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "短信到达数", "发送条数")))
                .summary(new SummaryGroup(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .item(SummaryItem.derived("leadRate", "转化率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "转化线索数", "发送条数")));
    }

    /**
     * 邮件群发分析。
     *
     * <p>转化线索数的口径与短信群发一致：取同一期间新增的线索数。
     */
    private static CrmReportDefinition massEmail() {
        return CrmReportDefinition.of("mass-email", "邮件群发分析")
                .segment(seg(CrmReportSource.EMAIL_TASK)
                        .dateColumn("send_time")
                        .group(monthOf("send_time"), "time")
                        .field(n("sendCount", "COALESCE(SUM(sent_count), 0)"))
                        .field(n("arriveCount", "COALESCE(SUM(arrive_count), 0)")))
                .segment(seg(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .group(monthOf("create_time"), "time")
                        .field(n("leadCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "time")
                .derive(Derivation.ratio("arriveRate", "arriveCount", "sendCount"))
                .derive(Derivation.ratio("leadRate", "leadCount", "sendCount"))
                .chart(new ChartSeries("发送数量", "time", "sendCount"))
                .chart(new ChartSeries("邮件到达数", "time", "arriveCount"))
                .summary(new SummaryGroup(CrmReportSource.EMAIL_TASK)
                        .dateColumn("send_time")
                        .item(sum("sendCount", "发送数量", "sent_count", null))
                        .item(sum("arriveCount", "邮件到达数", "arrive_count", null)))
                .summary(new SummaryGroup(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .item(cnt("leadCount", "转化线索数")))
                .summary(new SummaryGroup(CrmReportSource.EMAIL_TASK)
                        .dateColumn("send_time")
                        .item(SummaryItem.derived("arriveRate", "到达率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "邮件到达数", "发送数量")))
                .summary(new SummaryGroup(CrmReportSource.LEAD)
                        .dateColumn("create_time")
                        .item(SummaryItem.derived("leadRate", "转化率", "%",
                                CrmReportDefinition.SummaryOp.RATIO100, "转化线索数", "发送数量")));
    }

    /**
     * 办公数据统计。
     *
     * <p>「异常考勤」一列仍不提供取值，缺这一项时前端显示「—」而不是 0 ——
     * 填 0 等于对外宣称「本期没有人异常考勤」，与「本期没有考勤数据」是两回事。
     *
     * <p><b>取证结论（20261212 复核）</b>：考勤数据本身已经有了 ——
     * BP-05 落地后 CRM 有 {@code attendance_daily_summary} 表
     * （attendance/persistence/AttendanceDailySummaryPO：absent 旷工 / late_minutes 迟到 /
     * early_leave_minutes 早退 / complete_check 是否完整打卡），
     * 但<b>报表引擎还没有接入考勤取数源</b>：{@code CrmReportSource} 没有考勤枚举值，
     * {@code CrmReportRepositoryImpl#mapperOf} 的 switch 也没有对应分支（default 直接抛
     * 「暂不支持的报表取数源」）。只在定义里加段会让整张报表取数即抛错，比缺列更糟。
     *
     * <p><b>可达的正确实现</b>（需与仓储批协同，超出本目录范围）：
     * ① {@code CrmReportSource} 加 ATTENDANCE；
     * ② {@code CrmReportRepositoryImpl} 注入 AttendanceDailySummaryMapper 并在 mapperOf 加分支；
     * ③ 本定义加第四段：按 user_id 分组、姓名走 sys_user 关联子查询（同 creatorName 写法）、
     * 异常计数按日汇总的旷工 / 迟到 / 早退口径（如 {@code SUM(CASE WHEN absent='1'
     * OR late_minutes>0 OR early_leave_minutes>0 THEN 1 ELSE 0 END)}，
     * 落地时与考勤域「迟到 &gt; 早退 &gt; 其它异常」的判定对齐），并补「异常考勤」摘要项。
     * 注意 check_date 是 varchar 日期，引擎 applyDateRange 绑定的是 LocalDateTime，
     * 接入时要按日期口径适配，不能直接套用现有时间过滤。
     */
    private static CrmReportDefinition domainOffice() {
        return CrmReportDefinition.of("domain-office", "办公数据统计")
                .segment(seg(CrmReportSource.APPROVAL)
                        .dateColumn("apply_time")
                        .ownerColumn("applicant_id")
                        .group("applicant_name", "employeeName")
                        .field(n("approvalCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.TASK)
                        .dateColumn("create_time")
                        .ownerColumn("owner_id")
                        .group("crm_owner_name", "employeeName")
                        // 20261206-chenweihua：任务已并入 collab_task，报表只取 CRM 来源、按 CRM 状态口径统计
                        .condition(eq("source", "CRM"))
                        .condition(eq("crm_del_flag", "0"))
                        .field(n("taskCount", "COALESCE(SUM(CASE WHEN crm_status = 'finished' THEN 1 ELSE 0 END), 0)")))
                .segment(seg(CrmReportSource.WORK_REPORT)
                        .dateColumn("submit_time")
                        .ownerColumn("submitter_id")
                        .group("submitter_name", "employeeName")
                        .field(n("workReportCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "employeeName")
                .chart(new ChartSeries("审批处理", "employeeName", "approvalCount"))
                .chart(new ChartSeries("完成任务", "employeeName", "taskCount"))
                .chart(new ChartSeries("工作报告", "employeeName", "workReportCount"))
                .summary(new SummaryGroup(CrmReportSource.APPROVAL)
                        .dateColumn("apply_time")
                        .item(cnt("c", "审批处理")))
                .summary(new SummaryGroup(CrmReportSource.TASK)
                        .dateColumn("create_time")
                        // 20261206-chenweihua：同上，只统计 CRM 来源任务
                        .condition(eq("source", "CRM"))
                        .condition(eq("crm_del_flag", "0"))
                        .item(SummaryItem.of("taskCount", "完成任务",
                                "COALESCE(SUM(CASE WHEN crm_status = 'finished' THEN 1 ELSE 0 END), 0)", null)))
                .summary(new SummaryGroup(CrmReportSource.WORK_REPORT)
                        .dateColumn("submit_time")
                        .item(cnt("c", "工作报告")));
    }

    /** 工单数据统计 */
    private static CrmReportDefinition domainWorkOrder() {
        return CrmReportDefinition.of("domain-work-order", "工单数据统计")
                .segment(seg(CrmReportSource.WORK_ORDER)
                        .dateColumn("create_time")
                        .ownerColumn("creator_id")
                        .group("creator_name", "employeeName")
                        .field(n("createCount", "COUNT(1)")))
                .segment(seg(CrmReportSource.WORK_ORDER)
                        .dateColumn("finish_time")
                        .ownerColumn("handler_id")
                        .group("handler_name", "employeeName")
                        .field(n("handleCount", "COUNT(1)"))
                        .field(n("avgDuration",
                                "COALESCE(AVG(EXTRACT(EPOCH FROM (finish_time - create_time))), 0)")))
                .merge(MergeMode.BY_GROUP, "employeeName")
                .chart(new ChartSeries("发起工单", "employeeName", "createCount"))
                .chart(new ChartSeries("处理工单", "employeeName", "handleCount"))
                .summary(new SummaryGroup(CrmReportSource.WORK_ORDER)
                        .dateColumn("create_time")
                        .item(cnt("createCount", "发起工单")))
                .summary(new SummaryGroup(CrmReportSource.WORK_ORDER)
                        .dateColumn("finish_time")
                        .item(cnt("handleCount", "处理工单"))
                        .item(SummaryItem.of("avgDuration", "平均时长",
                                "COALESCE(AVG(EXTRACT(EPOCH FROM (finish_time - create_time))), 0)", null)));
    }

    /** 审批数据统计 */
    private static CrmReportDefinition domainApproval() {
        return CrmReportDefinition.of("domain-approval", "审批数据统计")
                .segment(seg(CrmReportSource.APPROVAL)
                        .dateColumn("apply_time")
                        .ownerColumn("applicant_id")
                        .group("applicant_name", "employeeName")
                        .field(n("leave", bizCount("leave")))
                        .field(n("travel", bizCount("travel")))
                        .field(n("request", bizCount("request")))
                        .field(n("visit", bizCount("visit")))
                        .field(n("reimbursement", bizAmount("reimbursement")))
                        .field(n("loan", bizAmount("loan"))))
                .summary(new SummaryGroup(CrmReportSource.APPROVAL)
                        .dateColumn("apply_time")
                        .item(SummaryItem.of("leave", "请假", bizCount("leave"), null))
                        .item(SummaryItem.of("travel", "出差", bizCount("travel"), null))
                        .item(SummaryItem.of("request", "请示", bizCount("request"), null))
                        .item(SummaryItem.of("visit", "拜访", bizCount("visit"), null))
                        .item(SummaryItem.of("reimbursement", "报销", bizAmount("reimbursement"), "¥"))
                        .item(SummaryItem.of("loan", "借款", bizAmount("loan"), "¥")));
    }

    /** 客户成交top10 */
    private static CrmReportDefinition customerTop10() {
        return CrmReportDefinition.of("customer-top10", "客户成交top10")
                .segment(seg(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .group("customer_name", "customerName")
                        .field(n("dealAmount", "COALESCE(SUM(total_amount), 0)")))
                .segment(seg(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .group("customer_name", "customerName")
                        .field(n("receivedAmount", "COALESCE(SUM(amount), 0)")))
                .merge(MergeMode.BY_GROUP, "customerName")
                .derive(Derivation.rankDesc("rank", "dealAmount"))
                .rowLimit(10)
                .summary(new SummaryGroup(CrmReportSource.CUSTOMER)
                        .dateColumn("create_time")
                        .item(sum("dealAmount", "成交总额", "total_amount", "¥")))
                .summary(new SummaryGroup(CrmReportSource.PAYMENT)
                        .dateColumn("payment_date")
                        .condition(eq("status", "approved"))
                        .item(sum("receivedAmount", "回款总额", "amount", "¥")));
    }

    /** 联系数据分析 */
    private static CrmReportDefinition customerContact() {
        return CrmReportDefinition.of("customer-contact", "联系数据分析")
                .segment(seg(CrmReportSource.CALL_RECORD)
                        .dateColumn("call_time")
                        .ownerColumn("caller_id")
                        .group(monthOf("call_time"), "time")
                        .field(n("callCount", "COUNT(1)"))
                        .field(n("outCount", directionCount("out")))
                        .field(n("validOutCount", "COALESCE(SUM(CASE WHEN direction = 'out' "
                                + "AND status = 'connected' THEN 1 ELSE 0 END), 0)"))
                        .field(n("inCount", directionCount("in"))))
                .segment(seg(CrmReportSource.SMS_RECORD)
                        .dateColumn("send_time")
                        .ownerColumn("creator_id")
                        .group(monthOf("send_time"), "time")
                        .field(n("smsCount", "COUNT(1)")))
                .merge(MergeMode.BY_GROUP, "time")
                .chart(new ChartSeries("通话次数", "time", "callCount"))
                .chart(new ChartSeries("呼出次数", "time", "outCount"))
                .chart(new ChartSeries("有效呼出", "time", "validOutCount"))
                .chart(new ChartSeries("呼入次数", "time", "inCount"))
                .chart(new ChartSeries("短信数量", "time", "smsCount"))
                .summary(new SummaryGroup(CrmReportSource.CALL_RECORD)
                        .dateColumn("call_time")
                        .item(cnt("callCount", "通话次数"))
                        .item(SummaryItem.of("outCount", "呼出次数", directionCount("out"), null))
                        .item(SummaryItem.of("validOutCount", "有效呼出",
                                "COALESCE(SUM(CASE WHEN direction = 'out' AND status = 'connected' "
                                        + "THEN 1 ELSE 0 END), 0)", null))
                        .item(SummaryItem.of("inCount", "呼入次数", directionCount("in"), null)))
                .summary(new SummaryGroup(CrmReportSource.SMS_RECORD)
                        .dateColumn("send_time")
                        .item(cnt("smsCount", "短信数量")));
    }

    /** 目标表的周期分组表达式 */
    private static String targetPeriod() {
        return "CASE WHEN year IS NULL OR month IS NULL THEN '未知' "
                + "ELSE TO_CHAR(make_date(year, month, 1), 'YYYY-MM') END";
    }

    /** 审批单按业务类型的计数表达式 */
    private static String bizCount(String bizType) {
        return "COALESCE(SUM(CASE WHEN biz_type = '" + bizType + "' THEN 1 ELSE 0 END), 0)";
    }

    /** 审批单按业务类型的金额表达式 */
    private static String bizAmount(String bizType) {
        return "COALESCE(SUM(CASE WHEN biz_type = '" + bizType + "' THEN biz_amount ELSE 0 END), 0)";
    }

    /** 通话记录按方向的计数表达式 */
    private static String directionCount(String direction) {
        return "COALESCE(SUM(CASE WHEN direction = '" + direction + "' THEN 1 ELSE 0 END), 0)";
    }
}
