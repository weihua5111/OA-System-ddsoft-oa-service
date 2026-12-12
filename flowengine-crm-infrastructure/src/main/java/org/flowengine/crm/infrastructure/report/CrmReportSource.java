package org.flowengine.crm.infrastructure.report;

/**
 * 通用报表的取数源（对应一张 CRM 表）。
 *
 * <p>：枚举名用业务名而不是表名 ——
 * 表名会随迁移变（fe_crm_ 前缀是历史包袱），业务名不会。
 */
public enum CrmReportSource {

    /** 线索 */
    LEAD,

    /** 客户 */
    CUSTOMER,

    /** 商机 */
    OPPORTUNITY,

    /** 订单 */
    ORDER,

    /** 回款单 */
    PAYMENT,

    /** 回款计划 */
    PAYMENT_PLAN,

    /** 发票 */
    INVOICE,

    /** 跟进记录 */
    FOLLOWUP,

    /** 任务 */
    TASK,

    /** 审批单 */
    APPROVAL,

    /** 工作报告 */
    WORK_REPORT,

    /** 工单 */
    WORK_ORDER,

    /** 短信群发任务 */
    SMS_TASK,

    /** 邮件群发任务 */
    EMAIL_TASK,

    /** 通话记录 */
    CALL_RECORD,

    /** 短信发送记录 */
    SMS_RECORD,

    /** 业绩目标 */
    TARGET,

    /** 联系人 */
    CONTACT,

    /** 每日考勤汇总（BP-05 落地 attendance_daily_summary，办公数据统计的「异常考勤」取数源） */
    ATTENDANCE
}
