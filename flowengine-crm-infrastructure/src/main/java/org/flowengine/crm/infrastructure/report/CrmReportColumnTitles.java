package org.flowengine.crm.infrastructure.report;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用报表的列文案与摘要文案。
 *
 * <p>20261030-chenweihua：本文件是**生成产物**，不要手改 ——
 * 生成器 {@code D:\dev\.work\gen-report-titles.mjs} 读的是前端定义表
 * {@code src/views/crms/stat/report/registry.ts}，那是 39 张报表的列与摘要文案的唯一出处。
 *
 * <p>后端契约要求返回的 columns 与 summary 与前端逐字一致：
 * 前端表格按 key 取值渲染、统计条按 label 取值，对不上就是整列空白或统计条空着。
 * 手抄 39 × 6 条中文文案抄错一个字就是那种症状，而且前端一改就静默对不上 —— 所以生成。
 *
 * <p>改完前端定义表后跑一次生成器，并用 {@code D:\dev\.work\check-report-contract.mjs} 校验没有漂移。
 */
public final class CrmReportColumnTitles {

    /** 报表 key → 列定义（key / 文案 / 是否数值列） */
    private static final Map<String, List<String[]>> COLUMNS = new LinkedHashMap<>();

    /** 报表 key → 摘要项（统计项名称 / 单位） */
    private static final Map<String, Map<String, String>> SUMMARIES = new LinkedHashMap<>();

    static {
        COLUMNS.put("lead-record", List.of(
            new String[] {"customerName", "客户名称", "false"},
            new String[] {"contactName", "联系人姓名", "false"},
            new String[] {"status", "线索状态", "false"},
            new String[] {"createTime", "创建时间", "false"},
            new String[] {"creatorName", "创建人员", "false"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("customer-record", List.of(
            new String[] {"customerName", "客户名称", "false"},
            new String[] {"status", "客户状态", "false"},
            new String[] {"level", "客户星级", "false"},
            new String[] {"firstContact", "首联系人", "false"},
            new String[] {"creatorName", "创建人员", "false"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("opportunity-record", List.of(
            new String[] {"title", "商机标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"stage", "商机阶段", "false"},
            new String[] {"createTime", "创建时间", "false"},
            new String[] {"creatorName", "创建人员", "false"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("order-record", List.of(
            new String[] {"title", "订单标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"approvalStatus", "审批状态", "false"},
            new String[] {"createTime", "创建时间", "false"},
            new String[] {"creatorName", "创建人员", "false"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("deal-order", List.of(
            new String[] {"title", "订单标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"approvalStatus", "审批状态", "false"},
            new String[] {"createTime", "创建时间", "false"},
            new String[] {"creatorName", "创建人员", "false"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("deal-order-detail", List.of(
            new String[] {"title", "订单标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"createTime", "创建时间", "false"},
            new String[] {"totalAmount", "订单总金额", "true"},
            new String[] {"signDate", "签单日期", "false"},
            new String[] {"products", "关联产品", "false"}
        ));
        COLUMNS.put("deal-opportunity", List.of(
            new String[] {"title", "商机标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"stage", "商机阶段", "false"},
            new String[] {"dealDate", "成交日期", "false"},
            new String[] {"source", "商机来源", "false"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("invoice-record", List.of(
            new String[] {"orderTitle", "关联订单", "false"},
            new String[] {"invoiceDate", "开票日期", "false"},
            new String[] {"invoiceType", "票据类型", "false"},
            new String[] {"amount", "开票金额", "true"},
            new String[] {"handlerName", "发票经手人员", "false"},
            new String[] {"orderOwnerName", "订单所属人员", "false"}
        ));
        COLUMNS.put("payment-record", List.of(
            new String[] {"orderTitle", "关联订单", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"paymentDate", "回款日期", "false"},
            new String[] {"amount", "回款金额", "true"},
            new String[] {"method", "付款方式", "false"},
            new String[] {"orderOwnerName", "订单所属人员", "false"}
        ));
        COLUMNS.put("payment-plan-record", List.of(
            new String[] {"orderTitle", "关联订单", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"planDate", "计划回款日期", "false"},
            new String[] {"amount", "计划回款金额", "true"},
            new String[] {"period", "回款期次", "false"},
            new String[] {"orderOwnerName", "订单所属人员", "false"}
        ));
        COLUMNS.put("group-product", List.of(
            new String[] {"name", "产品名称", "false"},
            new String[] {"productNo", "产品编号", "false"},
            new String[] {"qty", "销售数量", "false"},
            new String[] {"amount", "销售金额", "true"},
            new String[] {"avgUnitPrice", "平均单价", "true"}
        ));
        COLUMNS.put("group-category", List.of(
            new String[] {"name", "分类名称", "false"},
            new String[] {"qty", "销售数量", "false"},
            new String[] {"amount", "销售金额", "true"},
            new String[] {"avgUnitPrice", "平均单价", "true"}
        ));
        COLUMNS.put("group-time", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"qty", "销售数量", "false"},
            new String[] {"amount", "销售金额", "true"},
            new String[] {"salesGrowth", "销售额环比增长", "true"}
        ));
        COLUMNS.put("group-create-by", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"deptName", "所在部门", "false"},
            new String[] {"leadCount", "新增线索", "false"},
            new String[] {"opportunityCount", "新增商机", "false"},
            new String[] {"customerCount", "新增客户", "false"},
            new String[] {"orderCount", "新增订单", "false"}
        ));
        COLUMNS.put("group-create-time", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"leadCount", "新增线索", "false"},
            new String[] {"opportunityCount", "新增商机", "false"},
            new String[] {"customerCount", "新增客户", "false"},
            new String[] {"orderCount", "新增订单", "false"}
        ));
        COLUMNS.put("group-owner", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"deptName", "所在部门", "false"},
            new String[] {"leadCount", "新增线索", "false"},
            new String[] {"opportunityCount", "新增商机", "false"},
            new String[] {"customerCount", "新增客户", "false"},
            new String[] {"orderCount", "新增订单", "false"}
        ));
        COLUMNS.put("group-country", List.of(
            new String[] {"rank", "排名", "false"},
            new String[] {"name", "国家", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"}
        ));
        COLUMNS.put("group-province", List.of(
            new String[] {"rank", "排名", "false"},
            new String[] {"name", "省份", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"}
        ));
        COLUMNS.put("group-payment-plan", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"targetAmount", "目标金额", "true"},
            new String[] {"receivedAmount", "已完成金额", "true"},
            new String[] {"finishRate", "完成率", "true"},
            new String[] {"unfinishedAmount", "未完成金额", "true"},
            new String[] {"invoicedAmount", "已开票金额", "true"}
        ));
        COLUMNS.put("group-deal-opportunity", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"dealCount", "成交数量", "false"},
            new String[] {"dealCountGrowth", "成交数量环比增长", "true"},
            new String[] {"dealAmount", "成交金额", "true"},
            new String[] {"dealAmountGrowth", "成交金额环比增长", "true"},
            new String[] {"avgAmount", "平均客单价", "true"}
        ));
        COLUMNS.put("dim-city", List.of(
            new String[] {"name", "名称", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"dealCount", "成交次数", "false"},
            new String[] {"dealAmount", "成交总额", "true"},
            new String[] {"receivedAmount", "回款总额", "true"}
        ));
        COLUMNS.put("dim-industry", List.of(
            new String[] {"name", "名称", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"dealCount", "成交次数", "false"},
            new String[] {"dealAmount", "成交总额", "true"},
            new String[] {"receivedAmount", "回款总额", "true"}
        ));
        COLUMNS.put("dim-status", List.of(
            new String[] {"name", "名称", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"dealCount", "成交次数", "false"},
            new String[] {"dealAmount", "成交总额", "true"},
            new String[] {"receivedAmount", "回款总额", "true"}
        ));
        COLUMNS.put("dim-level", List.of(
            new String[] {"name", "名称", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"dealCount", "成交次数", "false"},
            new String[] {"dealAmount", "成交总额", "true"},
            new String[] {"receivedAmount", "回款总额", "true"}
        ));
        COLUMNS.put("dim-source", List.of(
            new String[] {"name", "名称", "false"},
            new String[] {"newCustomer", "新增客户", "false"},
            new String[] {"newRatio", "新增占比", "true"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"dealCount", "成交次数", "false"},
            new String[] {"dealAmount", "成交总额", "true"},
            new String[] {"receivedAmount", "回款总额", "true"}
        ));
        COLUMNS.put("dim-follow-target", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"deptName", "所在部门", "false"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"leadCount", "跟进线索次数", "false"},
            new String[] {"customerCount", "跟进客户次数", "false"},
            new String[] {"opportunityCount", "跟进商机次数", "false"},
            new String[] {"orderCount", "跟进订单次数", "false"}
        ));
        COLUMNS.put("dim-follow-type", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"deptName", "所在部门", "false"},
            new String[] {"followupCount", "跟进次数", "false"},
            new String[] {"visit", "到访", "false"},
            new String[] {"phone", "电话", "false"},
            new String[] {"wechat", "微信", "false"},
            new String[] {"sms", "短信", "false"},
            new String[] {"email", "邮件", "false"},
            new String[] {"qq", "QQ", "false"},
            new String[] {"other", "其它", "false"}
        ));
        COLUMNS.put("dim-follow-count", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"targetCount", "目标数量", "false"},
            new String[] {"finishCount", "完成数量", "false"},
            new String[] {"finishRate", "完成率", "true"}
        ));
        COLUMNS.put("money-deal", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"targetAmount", "目标金额", "true"},
            new String[] {"dealAmount", "成交金额", "true"},
            new String[] {"dealCount", "成交订单", "false"},
            new String[] {"finishRate", "完成率", "true"},
            new String[] {"avgAmount", "平均客单价", "true"}
        ));
        COLUMNS.put("money-payment", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"targetAmount", "目标金额", "true"},
            new String[] {"receivedAmount", "回款金额", "true"},
            new String[] {"finishRate", "完成率", "true"}
        ));
        COLUMNS.put("mass-sms", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"sendCount", "发送条数", "false"},
            new String[] {"arriveCount", "短信到达数", "false"},
            new String[] {"arriveRate", "到达率", "true"},
            new String[] {"leadCount", "转化线索数", "false"},
            new String[] {"leadRate", "转化率", "true"}
        ));
        COLUMNS.put("mass-email", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"sendCount", "发送数量", "false"},
            new String[] {"arriveCount", "邮件到达数", "false"},
            new String[] {"arriveRate", "到达率", "true"},
            new String[] {"leadCount", "转化线索数", "false"},
            new String[] {"leadRate", "转化率", "true"}
        ));
        COLUMNS.put("domain-office", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"approvalCount", "审批处理", "false"},
            new String[] {"taskCount", "完成任务", "false"},
            new String[] {"workReportCount", "工作报告", "false"},
            new String[] {"abnormalAttendance", "异常考勤", "false"}
        ));
        COLUMNS.put("domain-work-order", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"createCount", "发起工单", "false"},
            new String[] {"handleCount", "处理工单", "false"},
            new String[] {"avgDuration", "平均时长", "true"}
        ));
        COLUMNS.put("domain-approval", List.of(
            new String[] {"employeeName", "员工姓名", "false"},
            new String[] {"leave", "请假（天）", "false"},
            new String[] {"travel", "出差（天）", "false"},
            new String[] {"request", "请示", "false"},
            new String[] {"visit", "拜访", "false"},
            new String[] {"reimbursement", "报销（元）", "true"},
            new String[] {"loan", "借款（元）", "true"}
        ));
        COLUMNS.put("customer-top10", List.of(
            new String[] {"rank", "排名", "false"},
            new String[] {"customerName", "客户名称", "false"},
            new String[] {"dealAmount", "成交总额", "true"},
            new String[] {"receivedAmount", "回款总额", "true"}
        ));
        COLUMNS.put("customer-contact", List.of(
            new String[] {"time", "时间", "false"},
            new String[] {"callCount", "通话次数", "false"},
            new String[] {"outCount", "呼出次数", "false"},
            new String[] {"validOutCount", "有效呼出", "false"},
            new String[] {"inCount", "呼入次数", "false"},
            new String[] {"smsCount", "短信数量", "false"}
        ));
        COLUMNS.put("sales-funnel", List.of(
            new String[] {"title", "商机标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"expectDate", "预计签单日期", "false"},
            new String[] {"expectAmount", "预计销售金额", "true"},
            new String[] {"stage", "销售阶段", "false"},
            new String[] {"probability", "成交机率", "true"},
            new String[] {"probabilityAmount", "概率金额", "true"},
            new String[] {"ownerName", "负责人员", "false"}
        ));
        COLUMNS.put("sales-forecast", List.of(
            new String[] {"title", "商机标题", "false"},
            new String[] {"customerName", "对应客户", "false"},
            new String[] {"expectDate", "预计签单日期", "false"},
            new String[] {"expectAmount", "预计销售金额", "true"},
            new String[] {"stage", "销售阶段", "false"},
            new String[] {"probability", "成交机率", "true"},
            new String[] {"probabilityAmount", "概率金额", "true"},
            new String[] {"ownerName", "负责人员", "false"}
        ));

        // 摘要项的 key 不参与前端取值（前端按 label 取），这里只留 label 与单位
        SUMMARIES.put("lead-record", summaryMap(
"线索记录", ""
        ));
        SUMMARIES.put("customer-record", summaryMap(
"客户数量", ""
        ));
        SUMMARIES.put("opportunity-record", summaryMap(
"商机数量", ""
        ));
        SUMMARIES.put("order-record", summaryMap(
"订单数量", "",
"订单总金额", "¥",
"已回款金额", "¥",
"未回款金额", "¥"
        ));
        SUMMARIES.put("deal-order", summaryMap(
"新增订单", "",
"订单总金额", "¥",
"已回款金额", "¥",
"未回款金额", "¥"
        ));
        SUMMARIES.put("deal-order-detail", summaryMap(
"订单数量", "",
"订单总金额", "¥"
        ));
        SUMMARIES.put("deal-opportunity", summaryMap(
"新增商机", ""
        ));
        SUMMARIES.put("invoice-record", summaryMap(
"已开票金额", "¥"
        ));
        SUMMARIES.put("payment-record", summaryMap(
"已完成金额", "¥"
        ));
        SUMMARIES.put("payment-plan-record", summaryMap(
"计划回款金额", "¥"
        ));
        SUMMARIES.put("group-product", summaryMap(
"销售数量", "",
"销售金额", "¥"
        ));
        SUMMARIES.put("group-category", summaryMap(
"销售数量", "",
"销售金额", "¥"
        ));
        SUMMARIES.put("group-time", summaryMap(
"销售数量", "",
"销售金额", "¥"
        ));
        SUMMARIES.put("group-create-by", summaryMap(
"新增线索", "",
"新增商机", "",
"新增客户", "",
"新增订单", ""
        ));
        SUMMARIES.put("group-create-time", summaryMap(
"新增线索", "",
"新增商机", "",
"新增客户", "",
"新增订单", ""
        ));
        SUMMARIES.put("group-owner", summaryMap(
"新增线索", "",
"新增商机", "",
"新增客户", "",
"新增订单", ""
        ));
        SUMMARIES.put("group-payment-plan", summaryMap(
"计划回款金额", "¥",
"已完成金额", "¥",
"完成率", "%",
"未成交金额", "¥",
"已开票金额", "¥"
        ));
        SUMMARIES.put("group-deal-opportunity", summaryMap(
"成交商机", "",
"成交金额", "¥"
        ));
        SUMMARIES.put("dim-city", summaryMap(
"新增客户", ""
        ));
        SUMMARIES.put("dim-industry", summaryMap(
"新增客户", ""
        ));
        SUMMARIES.put("dim-status", summaryMap(
"新增客户", ""
        ));
        SUMMARIES.put("dim-level", summaryMap(
"新增客户", ""
        ));
        SUMMARIES.put("dim-source", summaryMap(
"新增客户", ""
        ));
        SUMMARIES.put("dim-follow-target", summaryMap(
"跟进次数", "",
"跟进线索次数", "",
"跟进客户次数", "",
"跟进商机次数", "",
"跟进订单次数", ""
        ));
        SUMMARIES.put("dim-follow-type", summaryMap(
"跟进次数", "",
"到访", "",
"电话", "",
"微信", "",
"短信", "",
"邮件", "",
"QQ", "",
"其它", ""
        ));
        SUMMARIES.put("dim-follow-count", summaryMap(
"目标数量", "",
"完成数量", "",
"完成率", "%"
        ));
        SUMMARIES.put("money-deal", summaryMap(
"目标金额", "¥",
"成交金额", "¥",
"完成率", "%"
        ));
        SUMMARIES.put("money-payment", summaryMap(
"目标金额", "¥",
"回款金额", "¥",
"完成率", "%"
        ));
        SUMMARIES.put("mass-sms", summaryMap(
"发送条数", "",
"短信到达数", "",
"到达率", "%",
"转化线索数", "",
"转化率", "%"
        ));
        SUMMARIES.put("mass-email", summaryMap(
"发送数量", "",
"邮件到达数", "",
"到达率", "%",
"转化线索数", "",
"转化率", "%"
        ));
        SUMMARIES.put("domain-office", summaryMap(
"审批处理", "",
"完成任务", "",
"工作报告", "",
"异常考勤", ""
        ));
        SUMMARIES.put("domain-work-order", summaryMap(
"发起工单", "",
"处理工单", "",
"平均时长", ""
        ));
        SUMMARIES.put("domain-approval", summaryMap(
"请假", "",
"出差", "",
"请示", "",
"拜访", "",
"报销", "¥",
"借款", "¥"
        ));
        SUMMARIES.put("customer-top10", summaryMap(
"成交总额", "¥",
"回款总额", "¥"
        ));
        SUMMARIES.put("customer-contact", summaryMap(
"通话次数", "",
"呼出次数", "",
"有效呼出", "",
"呼入次数", "",
"短信数量", ""
        ));
        SUMMARIES.put("sales-funnel", summaryMap(
"商机数量", "",
"预计销售金额", "¥",
"概率金额", "¥"
        ));
        SUMMARIES.put("sales-forecast", summaryMap(
"商机数量", "",
"预计销售金额", "¥",
"概率金额", "¥"
        ));
    }

    private CrmReportColumnTitles() {
    }

    /** 取报表的列定义；取不到返回空列表 */
    public static List<String[]> columns(String reportKey) {
        return COLUMNS.getOrDefault(reportKey, List.of());
    }

    /** 取报表的摘要项（统计项名称 → 单位） */
    public static Map<String, String> summaries(String reportKey) {
        return SUMMARIES.getOrDefault(reportKey, Map.of());
    }

    /** 构造摘要项映射（成对的 label / 单位） */
    private static Map<String, String> summaryMap(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            map.put(pairs[index], pairs[index + 1]);
        }
        return map;
    }
}
