package org.flowengine.crm.infrastructure.report;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportColumnTitles} 列文案与摘要文案逐字锁定。
 *
 * <p>本文件是生成产物（出处是前端 registry.ts），后端契约要求 columns/summary
 * 与前端逐字一致 —— 这里把 39 张报表的 key/文案/数值标记与摘要 label/单位全部钉死，
 * 任何漂移（哪怕一个中文字）都会让前端整列空白或统计条空着。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportColumnTitles 列与摘要文案逐字锁定")
class CrmReportColumnTitlesTest {

    /** 断言列定义：每行 "key|文案|是否数值" */
    private static void assertColumns(String reportKey, String... rows) {
        List<String> actual = new ArrayList<>();
        for (String[] column : CrmReportColumnTitles.columns(reportKey)) {
            assertThat(column).hasSize(3);
            actual.add(String.join("|", column));
        }
        assertThat(actual).as(reportKey + " 列定义").containsExactly(rows);
    }

    /** 断言摘要项：每行 "label|单位"（空单位写作尾部 |），顺序也锁住 */
    private static void assertSummaries(String reportKey, String... rows) {
        List<String> actual = new ArrayList<>();
        for (Map.Entry<String, String> entry : CrmReportColumnTitles.summaries(reportKey).entrySet()) {
            actual.add(entry.getKey() + "|" + entry.getValue());
        }
        assertThat(actual).as(reportKey + " 摘要文案").containsExactly(rows);
    }

    @Test
    @DisplayName("未知 key：columns 返回空列表、summaries 返回空 map，不抛异常")
    void 未知key回落空() {
        assertThat(CrmReportColumnTitles.columns("no-such")).isEmpty();
        assertThat(CrmReportColumnTitles.summaries("no-such")).isEmpty();
        assertThat(CrmReportColumnTitles.columns(null)).isEmpty();
        assertThat(CrmReportColumnTitles.summaries(null)).isEmpty();
    }

    @Test
    @DisplayName("记录型 12 张列文案逐字锁定")
    void 记录型列文案() {
        assertColumns("lead-record",
                "customerName|客户名称|false", "contactName|联系人姓名|false", "status|线索状态|false",
                "createTime|创建时间|false", "creatorName|创建人员|false", "ownerName|负责人员|false");
        assertColumns("customer-record",
                "customerName|客户名称|false", "status|客户状态|false", "level|客户星级|false",
                "firstContact|首联系人|false", "creatorName|创建人员|false", "ownerName|负责人员|false");
        assertColumns("opportunity-record",
                "title|商机标题|false", "customerName|对应客户|false", "stage|商机阶段|false",
                "createTime|创建时间|false", "creatorName|创建人员|false", "ownerName|负责人员|false");
        String[] orderColumns = {
                "title|订单标题|false", "customerName|对应客户|false", "approvalStatus|审批状态|false",
                "createTime|创建时间|false", "creatorName|创建人员|false", "ownerName|负责人员|false"};
        assertColumns("order-record", orderColumns);
        assertColumns("deal-order", orderColumns);
        assertColumns("deal-order-detail",
                "title|订单标题|false", "customerName|对应客户|false", "createTime|创建时间|false",
                "totalAmount|订单总金额|true", "signDate|签单日期|false", "products|关联产品|false");
        assertColumns("deal-opportunity",
                "title|商机标题|false", "customerName|对应客户|false", "stage|商机阶段|false",
                "dealDate|成交日期|false", "source|商机来源|false", "ownerName|负责人员|false");
        assertColumns("invoice-record",
                "orderTitle|关联订单|false", "invoiceDate|开票日期|false", "invoiceType|票据类型|false",
                "amount|开票金额|true", "handlerName|发票经手人员|false", "orderOwnerName|订单所属人员|false");
        assertColumns("payment-record",
                "orderTitle|关联订单|false", "customerName|对应客户|false", "paymentDate|回款日期|false",
                "amount|回款金额|true", "method|付款方式|false", "orderOwnerName|订单所属人员|false");
        assertColumns("payment-plan-record",
                "orderTitle|关联订单|false", "customerName|对应客户|false", "planDate|计划回款日期|false",
                "amount|计划回款金额|true", "period|回款期次|false", "orderOwnerName|订单所属人员|false");
        String[] funnelColumns = {
                "title|商机标题|false", "customerName|对应客户|false", "expectDate|预计签单日期|false",
                "expectAmount|预计销售金额|true", "stage|销售阶段|false", "probability|成交机率|true",
                "probabilityAmount|概率金额|true", "ownerName|负责人员|false"};
        assertColumns("sales-funnel", funnelColumns);
        assertColumns("sales-forecast", funnelColumns);
    }

    @Test
    @DisplayName("汇总型 10 张列文案逐字锁定（含「未完成金额」列文案与摘要「未成交金额」的口径差）")
    void 汇总型列文案() {
        assertColumns("group-product",
                "name|产品名称|false", "productNo|产品编号|false", "qty|销售数量|false",
                "amount|销售金额|true", "avgUnitPrice|平均单价|true");
        assertColumns("group-category",
                "name|分类名称|false", "qty|销售数量|false", "amount|销售金额|true", "avgUnitPrice|平均单价|true");
        assertColumns("group-time",
                "time|时间|false", "qty|销售数量|false", "amount|销售金额|true", "salesGrowth|销售额环比增长|true");
        String[] employeeColumns = {
                "employeeName|员工姓名|false", "deptName|所在部门|false", "leadCount|新增线索|false",
                "opportunityCount|新增商机|false", "customerCount|新增客户|false", "orderCount|新增订单|false"};
        assertColumns("group-create-by", employeeColumns);
        assertColumns("group-owner", employeeColumns);
        assertColumns("group-create-time",
                "time|时间|false", "leadCount|新增线索|false", "opportunityCount|新增商机|false",
                "customerCount|新增客户|false", "orderCount|新增订单|false");
        assertColumns("group-country",
                "rank|排名|false", "name|国家|false", "newCustomer|新增客户|false", "newRatio|新增占比|true");
        assertColumns("group-province",
                "rank|排名|false", "name|省份|false", "newCustomer|新增客户|false", "newRatio|新增占比|true");
        assertColumns("group-payment-plan",
                "time|时间|false", "targetAmount|目标金额|true", "receivedAmount|已完成金额|true",
                "finishRate|完成率|true", "unfinishedAmount|未完成金额|true", "invoicedAmount|已开票金额|true");
        assertColumns("group-deal-opportunity",
                "time|时间|false", "dealCount|成交数量|false", "dealCountGrowth|成交数量环比增长|true",
                "dealAmount|成交金额|true", "dealAmountGrowth|成交金额环比增长|true", "avgAmount|平均客单价|true");
    }

    @Test
    @DisplayName("维度型 8 张列文案逐字锁定")
    void 维度型列文案() {
        String[] customerDimColumns = {
                "name|名称|false", "newCustomer|新增客户|false", "newRatio|新增占比|true",
                "followupCount|跟进次数|false", "dealCount|成交次数|false",
                "dealAmount|成交总额|true", "receivedAmount|回款总额|true"};
        for (String key : new String[] {"dim-city", "dim-industry", "dim-status", "dim-level", "dim-source"}) {
            assertColumns(key, customerDimColumns);
        }
        assertColumns("dim-follow-target",
                "employeeName|员工姓名|false", "deptName|所在部门|false", "followupCount|跟进次数|false",
                "leadCount|跟进线索次数|false", "customerCount|跟进客户次数|false",
                "opportunityCount|跟进商机次数|false", "orderCount|跟进订单次数|false");
        assertColumns("dim-follow-type",
                "employeeName|员工姓名|false", "deptName|所在部门|false", "followupCount|跟进次数|false",
                "visit|到访|false", "phone|电话|false", "wechat|微信|false", "sms|短信|false",
                "email|邮件|false", "qq|QQ|false", "other|其它|false");
        assertColumns("dim-follow-count",
                "time|时间|false", "targetCount|目标数量|false", "finishCount|完成数量|false", "finishRate|完成率|true");
    }

    @Test
    @DisplayName("业务域型 9 张列文案逐字锁定（异常考勤列已接考勤日汇总取数，#33②）")
    void 业务域型列文案() {
        assertColumns("money-deal",
                "time|时间|false", "targetAmount|目标金额|true", "dealAmount|成交金额|true",
                "dealCount|成交订单|false", "finishRate|完成率|true", "avgAmount|平均客单价|true");
        assertColumns("money-payment",
                "time|时间|false", "targetAmount|目标金额|true", "receivedAmount|回款金额|true", "finishRate|完成率|true");
        assertColumns("mass-sms",
                "time|时间|false", "sendCount|发送条数|false", "arriveCount|短信到达数|false",
                "arriveRate|到达率|true", "leadCount|转化线索数|false", "leadRate|转化率|true");
        assertColumns("mass-email",
                "time|时间|false", "sendCount|发送数量|false", "arriveCount|邮件到达数|false",
                "arriveRate|到达率|true", "leadCount|转化线索数|false", "leadRate|转化率|true");
        assertColumns("domain-office",
                "employeeName|员工姓名|false", "approvalCount|审批处理|false", "taskCount|完成任务|false",
                "workReportCount|工作报告|false", "abnormalAttendance|异常考勤|false");
        assertColumns("domain-work-order",
                "employeeName|员工姓名|false", "createCount|发起工单|false", "handleCount|处理工单|false",
                "avgDuration|平均时长|true");
        assertColumns("domain-approval",
                "employeeName|员工姓名|false", "leave|请假（天）|false", "travel|出差（天）|false",
                "request|请示|false", "visit|拜访|false", "reimbursement|报销（元）|true", "loan|借款（元）|true");
        assertColumns("customer-top10",
                "rank|排名|false", "customerName|客户名称|false", "dealAmount|成交总额|true", "receivedAmount|回款总额|true");
        assertColumns("customer-contact",
                "time|时间|false", "callCount|通话次数|false", "outCount|呼出次数|false",
                "validOutCount|有效呼出|false", "inCount|呼入次数|false", "smsCount|短信数量|false");
    }

    @Test
    @DisplayName("39 张摘要文案逐字锁定（label/单位/顺序；group-country 与 group-province 无摘要）")
    void 摘要文案全集() {
        assertSummaries("lead-record", "线索记录|");
        assertSummaries("customer-record", "客户数量|");
        assertSummaries("opportunity-record", "商机数量|");
        String[] orderSummaries = {"订单数量|", "订单总金额|¥", "已回款金额|¥", "未回款金额|¥"};
        assertSummaries("order-record", orderSummaries);
        assertSummaries("deal-order", "新增订单|", "订单总金额|¥", "已回款金额|¥", "未回款金额|¥");
        assertSummaries("deal-order-detail", "订单数量|", "订单总金额|¥");
        assertSummaries("deal-opportunity", "新增商机|");
        assertSummaries("invoice-record", "已开票金额|¥");
        assertSummaries("payment-record", "已完成金额|¥");
        assertSummaries("payment-plan-record", "计划回款金额|¥");
        String[] productSummaries = {"销售数量|", "销售金额|¥"};
        assertSummaries("group-product", productSummaries);
        assertSummaries("group-category", productSummaries);
        assertSummaries("group-time", productSummaries);
        String[] newBizSummaries = {"新增线索|", "新增商机|", "新增客户|", "新增订单|"};
        assertSummaries("group-create-by", newBizSummaries);
        assertSummaries("group-create-time", newBizSummaries);
        assertSummaries("group-owner", newBizSummaries);
        assertThat(CrmReportColumnTitles.summaries("group-country")).isEmpty();
        assertThat(CrmReportColumnTitles.summaries("group-province")).isEmpty();
        assertSummaries("group-payment-plan",
                "计划回款金额|¥", "已完成金额|¥", "完成率|%", "未成交金额|¥", "已开票金额|¥");
        assertSummaries("group-deal-opportunity", "成交商机|", "成交金额|¥");
        for (String key : new String[] {"dim-city", "dim-industry", "dim-status", "dim-level", "dim-source"}) {
            assertSummaries(key, "新增客户|");
        }
        assertSummaries("dim-follow-target",
                "跟进次数|", "跟进线索次数|", "跟进客户次数|", "跟进商机次数|", "跟进订单次数|");
        assertSummaries("dim-follow-type",
                "跟进次数|", "到访|", "电话|", "微信|", "短信|", "邮件|", "QQ|", "其它|");
        assertSummaries("dim-follow-count", "目标数量|", "完成数量|", "完成率|%");
        assertSummaries("money-deal", "目标金额|¥", "成交金额|¥", "完成率|%");
        assertSummaries("money-payment", "目标金额|¥", "回款金额|¥", "完成率|%");
        assertSummaries("mass-sms", "发送条数|", "短信到达数|", "到达率|%", "转化线索数|", "转化率|%");
        assertSummaries("mass-email", "发送数量|", "邮件到达数|", "到达率|%", "转化线索数|", "转化率|%");
        assertSummaries("domain-office", "审批处理|", "完成任务|", "工作报告|", "异常考勤|");
        assertSummaries("domain-work-order", "发起工单|", "处理工单|", "平均时长|");
        assertSummaries("domain-approval", "请假|", "出差|", "请示|", "拜访|", "报销|¥", "借款|¥");
        assertSummaries("customer-top10", "成交总额|¥", "回款总额|¥");
        assertSummaries("customer-contact", "通话次数|", "呼出次数|", "有效呼出|", "呼入次数|", "短信数量|");
        String[] funnelSummaries = {"商机数量|", "预计销售金额|¥", "概率金额|¥"};
        assertSummaries("sales-funnel", funnelSummaries);
        assertSummaries("sales-forecast", funnelSummaries);
    }
}