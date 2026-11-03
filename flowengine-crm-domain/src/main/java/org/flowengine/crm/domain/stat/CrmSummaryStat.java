package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 综合数据统计的原始聚合结果。
 * 20261031-chenweihua：考勤口径原先缺位 —— 当时数据模型里不存在考勤数据源，
 * 在这一层留一个恒为 null 的位置，等于把「查不出」伪装成「查到了 0」。
 * BP-05 收尾后事实源确定在宿主 attendance 模块（CRM 域不重复建表），
 * 考勤数改读打卡记录条数 —— 有记录就是条数，一条都没有才是 0（真事实）。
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

    /** 考勤打卡记录总数（事实源：宿主 attendance_checkin_record） */
    private Long attendanceCount;

    /** 工单总数 */
    private Long workOrderCount;

    /** 短信群发已发送条数 */
    private Long smsSentCount;

    /** 邮件群发已发送条数 */
    private Long emailSentCount;

    /** 通话记录总数 */
    private Long callCount;
}
