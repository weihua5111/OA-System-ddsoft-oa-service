package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 综合数据统计的原始聚合结果。
 * 20261026-chenweihua：没有考勤字段 —— 数据模型里不存在考勤数据源，
 * 在这一层留一个恒为 null 的位置，等于把「查不出」伪装成「查到了 0」。
 * 考勤口径补齐（新增考勤明细表）后，再在这里加字段并同步补齐出参。
 */
@Data
public class CrmSummaryStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 审批单总数 */
    private Long approvalCount;

    /** 任务总数 */
    private Long taskCount;

    /** 工作报告总数 */
    private Long workReportCount;

    /** 工单总数 */
    private Long workOrderCount;

    /** 短信群发已发送条数 */
    private Long smsSentCount;

    /** 邮件群发已发送条数 */
    private Long emailSentCount;

    /** 通话记录总数 */
    private Long callCount;
}
