package org.flowengine.crm.infrastructure.report;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ChartSeries;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.DerivationKind;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportDomainCatalog} 业务域型 9 张报表定义锁定。
 *
 * <p>跨域取数口径：成交/回款金额并目标表、群发转化取同期新增线索、
 * 办公统计只算 CRM 来源任务、top10 硬顶 10 行。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportDomainCatalog 业务域型报表定义锁定")
class CrmReportDomainCatalogTest {

    private static final String TARGET_PERIOD =
            "CASE WHEN year IS NULL OR month IS NULL THEN '未知' "
                    + "ELSE TO_CHAR(make_date(year, month, 1), 'YYYY-MM') END";

    /** 异常考勤按日计数口径：旷工 / 迟到 / 早退任一命中记 1（absent 带引号躲 jsqlparser 保留字） */
    private static final String ABNORMAL_ATTENDANCE_COUNT =
            "COALESCE(SUM(CASE WHEN \"absent\" = '1' "
                    + "OR check_in_status IN ('迟到', '早退') OR check_out_status IN ('迟到', '早退') "
                    + "OR late_minutes > 0 OR early_leave_minutes > 0 THEN 1 ELSE 0 END), 0)";

    private static CrmReportDefinition def(String key) {
        CrmReportDefinition def = CrmReportCatalog.find(key);
        assertThat(def).as(key).isNotNull();
        return def;
    }

    private static ReportField field(Segment segment, String key) {
        return segment.getFields().stream()
                .filter(f -> f.getKey().equals(key))
                .findFirst().orElseThrow(() -> new AssertionError("缺列: " + key));
    }

    @Test
    @DisplayName("9 张全部注册且标题逐字")
    void 业务域型全集() {
        Map<String, String> titles = Map.of(
                "money-deal", "成交金额", "money-payment", "回款金额",
                "mass-sms", "短信群发分析", "mass-email", "邮件群发分析",
                "domain-office", "办公数据统计", "domain-work-order", "工单数据统计",
                "domain-approval", "审批数据统计", "customer-top10", "客户成交top10",
                "customer-contact", "联系数据分析");
        titles.forEach((key, title) -> assertThat(def(key).getTitle()).isEqualTo(title));
    }

    @Test
    @DisplayName("成交金额：订单 approved 月折叠 + 目标表 amount/month，BY_GROUP time，完成率与平均客单价派生，双图表系列")
    void 成交金额装配() {
        CrmReportDefinition def = def("money-deal");
        assertThat(def.getSegments()).hasSize(2);
        Segment order = def.getSegments().get(0);
        assertThat(order.getSource()).isEqualTo(CrmReportSource.ORDER);
        assertThat(order.getDateColumn()).isEqualTo("order_date");
        assertThat(order.getConditions()).singleElement()
                .satisfies(c -> assertThat(c.getValues()).containsExactly("approved"));
        assertThat(order.getGroupExpression()).isEqualTo("TO_CHAR(order_date, 'YYYY-MM')");
        assertThat(field(order, "dealAmount").getExpression()).isEqualTo("COALESCE(SUM(amount), 0)");
        assertThat(field(order, "dealCount").getExpression()).isEqualTo("COUNT(1)");

        Segment target = def.getSegments().get(1);
        assertThat(target.getSource()).isEqualTo(CrmReportSource.TARGET);
        assertThat(target.getDateColumn()).isNull();
        assertThat(target.getConditions()).hasSize(2);
        assertThat(target.getConditions().get(0).getValues()).containsExactly("amount");
        assertThat(target.getConditions().get(1).getValues()).containsExactly("month");
        assertThat(target.getGroupExpression()).isEqualTo(TARGET_PERIOD);
        assertThat(field(target, "targetAmount").getExpression()).isEqualTo("COALESCE(SUM(target_amount), 0)");

        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(def.getMergeKey()).isEqualTo("time");
        assertThat(def.getDerivations()).extracting(Derivation::getOutputKey)
                .containsExactly("finishRate", "avgAmount");
        assertThat(def.getDerivations().get(0).getKind()).isEqualTo(DerivationKind.RATIO);
        assertThat(def.getDerivations().get(0).getNumerator()).isEqualTo("dealAmount");
        assertThat(def.getDerivations().get(0).getDenominator()).isEqualTo("targetAmount");
        assertThat(def.getChartSeries()).extracting(ChartSeries::getName).containsExactly("目标金额", "成交金额");
        assertThat(def.getSummaryGroups()).hasSize(3);
        assertThat(def.getSummaryGroups().get(2).getItems().get(0).getLabel()).isEqualTo("完成率");
    }

    @Test
    @DisplayName("回款金额：回款 approved 月折叠 + 目标表，完成率 = receivedAmount/targetAmount")
    void 回款金额装配() {
        CrmReportDefinition def = def("money-payment");
        Segment payment = def.getSegments().get(0);
        assertThat(payment.getSource()).isEqualTo(CrmReportSource.PAYMENT);
        assertThat(payment.getDateColumn()).isEqualTo("payment_date");
        assertThat(payment.getConditions()).singleElement()
                .satisfies(c -> assertThat(c.getValues()).containsExactly("approved"));
        assertThat(field(payment, "receivedAmount").getExpression()).isEqualTo("COALESCE(SUM(amount), 0)");
        assertThat(def.getSegments().get(1).getGroupExpression()).isEqualTo(TARGET_PERIOD);
        assertThat(def.getDerivations()).singleElement().satisfies(d -> {
            assertThat(d.getOutputKey()).isEqualTo("finishRate");
            assertThat(d.getNumerator()).isEqualTo("receivedAmount");
            assertThat(d.getDenominator()).isEqualTo("targetAmount");
        });
        assertThat(def.getChartSeries()).extracting(ChartSeries::getName).containsExactly("目标金额", "回款金额");
    }

    @Test
    @DisplayName("短信/邮件群发：转化线索数取同期新增线索（无归因字段），到达率/转化率 RATIO 派生")
    void 群发分析转化口径() {
        for (String key : new String[] {"mass-sms", "mass-email"}) {
            CrmReportDefinition def = def(key);
            assertThat(def.getSegments()).hasSize(2);
            Segment task = def.getSegments().get(0);
            assertThat(task.getSource()).isEqualTo(
                    key.equals("mass-sms") ? CrmReportSource.SMS_TASK : CrmReportSource.EMAIL_TASK);
            assertThat(task.getDateColumn()).isEqualTo("send_time");
            assertThat(task.getGroupExpression()).isEqualTo("TO_CHAR(send_time, 'YYYY-MM')");
            assertThat(field(task, "sendCount").getExpression()).isEqualTo("COALESCE(SUM(sent_count), 0)");
            assertThat(field(task, "arriveCount").getExpression()).isEqualTo("COALESCE(SUM(arrive_count), 0)");

            Segment lead = def.getSegments().get(1);
            assertThat(lead.getSource()).isEqualTo(CrmReportSource.LEAD);
            assertThat(lead.getDateColumn()).isEqualTo("create_time");
            assertThat(field(lead, "leadCount").getExpression()).isEqualTo("COUNT(1)");

            assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
            assertThat(def.getMergeKey()).isEqualTo("time");
            assertThat(def.getDerivations()).extracting(Derivation::getOutputKey)
                    .containsExactly("arriveRate", "leadRate");
            assertThat(def.getDerivations().get(1).getNumerator()).isEqualTo("leadCount");
            assertThat(def.getDerivations().get(1).getDenominator()).isEqualTo("sendCount");
            assertThat(def.getSummaryGroups()).hasSize(4);
        }
        assertThat(def("mass-email").getChartSeries()).extracting(ChartSeries::getName)
                .containsExactly("发送数量", "邮件到达数");
        assertThat(def("mass-sms").getChartSeries()).isEmpty();
    }

    @Test
    @DisplayName("办公数据统计：任务段只算 CRM 来源（source=CRM + crm_del_flag=0 + crm_status=finished），异常考勤接考勤日汇总取数")
    void 办公统计任务口径与异常考勤取数() {
        CrmReportDefinition def = def("domain-office");
        assertThat(def.getSegments()).hasSize(4);
        Segment approval = def.getSegments().get(0);
        assertThat(approval.getSource()).isEqualTo(CrmReportSource.APPROVAL);
        assertThat(approval.getDateColumn()).isEqualTo("apply_time");
        assertThat(approval.getOwnerColumn()).isEqualTo("applicant_id");
        assertThat(approval.getGroupExpression()).isEqualTo("applicant_name");

        Segment task = def.getSegments().get(1);
        assertThat(task.getSource()).isEqualTo(CrmReportSource.TASK);
        assertThat(task.getOwnerColumn()).isEqualTo("owner_id");
        assertThat(task.getGroupExpression()).isEqualTo("crm_owner_name");
        assertThat(task.getConditions()).hasSize(2);
        assertThat(task.getConditions().get(0).getSql()).isEqualTo("source = {0}");
        assertThat(task.getConditions().get(0).getValues()).containsExactly("CRM");
        assertThat(task.getConditions().get(1).getSql()).isEqualTo("crm_del_flag = {0}");
        assertThat(task.getConditions().get(1).getValues()).containsExactly("0");
        assertThat(field(task, "taskCount").getExpression())
                .isEqualTo("COALESCE(SUM(CASE WHEN crm_status = 'finished' THEN 1 ELSE 0 END), 0)");

        Segment workReport = def.getSegments().get(2);
        assertThat(workReport.getSource()).isEqualTo(CrmReportSource.WORK_REPORT);
        assertThat(workReport.getDateColumn()).isEqualTo("submit_time");
        assertThat(workReport.getOwnerColumn()).isEqualTo("submitter_id");
        assertThat(workReport.getGroupExpression()).isEqualTo("submitter_name");

        // #33②：异常考勤段接考勤日汇总（BP-05）——check_date 是 yyyy-MM-dd 的 varchar，
        // 必须走 textDateColumn 按日期字符串过滤；姓名走 sys_user 关联子查询、GROUP BY 落回 user_id；
        // 表没有 dept_id 列，部门筛选显式置空
        Segment attendance = def.getSegments().get(3);
        assertThat(attendance.getSource()).isEqualTo(CrmReportSource.ATTENDANCE);
        assertThat(attendance.getDateColumn()).isEqualTo("check_date");
        assertThat(attendance.isTextDate()).isTrue();
        assertThat(attendance.getOwnerColumn()).isEqualTo("user_id");
        assertThat(attendance.getDeptColumn()).isNull();
        assertThat(attendance.getGroupExpression()).isEqualTo(
                "(SELECT u.nick_name FROM sys_user u WHERE u.del_flag = '0' "
                        + "AND u.user_id = attendance_daily_summary.user_id)");
        assertThat(attendance.getGroupKey()).isEqualTo("employeeName");
        assertThat(attendance.getGroupByExpression()).isEqualTo("user_id");
        assertThat(field(attendance, "abnormalAttendance").getExpression())
                .isEqualTo(ABNORMAL_ATTENDANCE_COUNT);
        // absent 是 jsqlparser 5.2 保留字，表达式里必须带引号（租户拦截器逐条解析 SQL）
        assertThat(field(attendance, "abnormalAttendance").getExpression()).contains("\"absent\"");

        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(def.getMergeKey()).isEqualTo("employeeName");
        assertThat(def.getChartSeries()).extracting(ChartSeries::getName)
                .containsExactly("审批处理", "完成任务", "工作报告");

        // 摘要组第四组补「异常考勤」，与段共用同一份计数表达式（口径不许漂移）
        assertThat(def.getSummaryGroups()).hasSize(4);
        SummaryGroup attendanceSummary = def.getSummaryGroups().get(3);
        assertThat(attendanceSummary.getSource()).isEqualTo(CrmReportSource.ATTENDANCE);
        assertThat(attendanceSummary.getDateColumn()).isEqualTo("check_date");
        assertThat(attendanceSummary.isTextDate()).isTrue();
        assertThat(attendanceSummary.getOwnerColumn()).isEqualTo("user_id");
        assertThat(attendanceSummary.getDeptColumn()).isNull();
        assertThat(attendanceSummary.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getLabel()).isEqualTo("异常考勤");
            assertThat(item.getExpression()).isEqualTo(ABNORMAL_ATTENDANCE_COUNT);
            assertThat(item.getUnit()).isNull();
        });
    }

    @Test
    @DisplayName("工单数据统计：发起/处理两段同源不同时间列与归属列，平均时长 EPOCH 秒")
    void 工单统计装配() {
        CrmReportDefinition def = def("domain-work-order");
        Segment create = def.getSegments().get(0);
        assertThat(create.getSource()).isEqualTo(CrmReportSource.WORK_ORDER);
        assertThat(create.getDateColumn()).isEqualTo("create_time");
        assertThat(create.getOwnerColumn()).isEqualTo("creator_id");
        assertThat(create.getGroupExpression()).isEqualTo("creator_name");
        Segment handle = def.getSegments().get(1);
        assertThat(handle.getDateColumn()).isEqualTo("finish_time");
        assertThat(handle.getOwnerColumn()).isEqualTo("handler_id");
        assertThat(handle.getGroupExpression()).isEqualTo("handler_name");
        assertThat(field(handle, "avgDuration").getExpression())
                .isEqualTo("COALESCE(AVG(EXTRACT(EPOCH FROM (finish_time - create_time))), 0)");
        assertThat(def.getSummaryGroups()).hasSize(2);
        assertThat(def.getSummaryGroups().get(1).getItems()).extracting(SummaryItem::getLabel)
                .containsExactly("处理工单", "平均时长");
    }

    @Test
    @DisplayName("审批数据统计：四类计数 biz_type + 两类金额 biz_amount，报销/借款单位 ¥")
    void 审批统计六类口径() {
        CrmReportDefinition def = def("domain-approval");
        Segment segment = def.getSegments().get(0);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.APPROVAL);
        assertThat(segment.getDateColumn()).isEqualTo("apply_time");
        for (String bizType : new String[] {"leave", "travel", "request", "visit"}) {
            assertThat(field(segment, bizType).getExpression())
                    .isEqualTo("COALESCE(SUM(CASE WHEN biz_type = '" + bizType + "' THEN 1 ELSE 0 END), 0)");
        }
        for (String bizType : new String[] {"reimbursement", "loan"}) {
            assertThat(field(segment, bizType).getExpression())
                    .isEqualTo("COALESCE(SUM(CASE WHEN biz_type = '" + bizType + "' THEN biz_amount ELSE 0 END), 0)");
        }
        assertThat(def.getSummaryGroups().get(0).getItems()).extracting(SummaryItem::getLabel)
                .containsExactly("请假", "出差", "请示", "拜访", "报销", "借款");
        assertThat(def.getSummaryGroups().get(0).getItems().get(4).getUnit()).isEqualTo("¥");
        assertThat(def.getSummaryGroups().get(0).getItems().get(5).getUnit()).isEqualTo("¥");
    }

    @Test
    @DisplayName("客户成交top10：两段 BY_GROUP customerName，RANK_DESC(dealAmount) + rowLimit 10 硬顶")
    void 客户top10装配() {
        CrmReportDefinition def = def("customer-top10");
        Segment customer = def.getSegments().get(0);
        assertThat(customer.getSource()).isEqualTo(CrmReportSource.CUSTOMER);
        assertThat(customer.getGroupExpression()).isEqualTo("customer_name");
        assertThat(customer.getGroupKey()).isEqualTo("customerName");
        assertThat(field(customer, "dealAmount").getExpression()).isEqualTo("COALESCE(SUM(total_amount), 0)");
        Segment payment = def.getSegments().get(1);
        assertThat(payment.getSource()).isEqualTo(CrmReportSource.PAYMENT);
        assertThat(payment.getConditions()).singleElement()
                .satisfies(c -> assertThat(c.getValues()).containsExactly("approved"));
        assertThat(field(payment, "receivedAmount").getExpression()).isEqualTo("COALESCE(SUM(amount), 0)");
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(def.getMergeKey()).isEqualTo("customerName");
        assertThat(def.getDerivations()).singleElement().satisfies(d -> {
            assertThat(d.getKind()).isEqualTo(DerivationKind.RANK_DESC);
            assertThat(d.getOutputKey()).isEqualTo("rank");
            assertThat(d.getNumerator()).isEqualTo("dealAmount");
        });
        assertThat(def.getRowLimit()).isEqualTo(10);
    }

    @Test
    @DisplayName("联系数据分析：通话四计数 + 短信计数 BY_GROUP time，有效呼出 = out 且 connected，五图表系列")
    void 联系数据分析装配() {
        CrmReportDefinition def = def("customer-contact");
        Segment call = def.getSegments().get(0);
        assertThat(call.getSource()).isEqualTo(CrmReportSource.CALL_RECORD);
        assertThat(call.getDateColumn()).isEqualTo("call_time");
        assertThat(call.getOwnerColumn()).isEqualTo("caller_id");
        assertThat(call.getGroupExpression()).isEqualTo("TO_CHAR(call_time, 'YYYY-MM')");
        assertThat(field(call, "callCount").getExpression()).isEqualTo("COUNT(1)");
        assertThat(field(call, "outCount").getExpression())
                .isEqualTo("COALESCE(SUM(CASE WHEN direction = 'out' THEN 1 ELSE 0 END), 0)");
        assertThat(field(call, "validOutCount").getExpression())
                .isEqualTo("COALESCE(SUM(CASE WHEN direction = 'out' AND status = 'connected' THEN 1 ELSE 0 END), 0)");
        assertThat(field(call, "inCount").getExpression())
                .isEqualTo("COALESCE(SUM(CASE WHEN direction = 'in' THEN 1 ELSE 0 END), 0)");
        Segment sms = def.getSegments().get(1);
        assertThat(sms.getSource()).isEqualTo(CrmReportSource.SMS_RECORD);
        assertThat(sms.getDateColumn()).isEqualTo("send_time");
        assertThat(sms.getOwnerColumn()).isEqualTo("creator_id");
        assertThat(field(sms, "smsCount").getExpression()).isEqualTo("COUNT(1)");
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(def.getMergeKey()).isEqualTo("time");
        assertThat(def.getChartSeries()).extracting(ChartSeries::getName)
                .containsExactly("通话次数", "呼出次数", "有效呼出", "呼入次数", "短信数量");
    }
}