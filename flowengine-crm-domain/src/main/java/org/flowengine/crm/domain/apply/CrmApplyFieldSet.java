package org.flowengine.crm.domain.apply;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 办公申请单专有字段（BP-03）。
 *
 * <p>20261103-chenweihua：五种办公申请单（请假 / 出差 / 借款 / 请示 / 拜访）的字段是
 * **固定 schema**，不是任意 JSON —— 所以它们是真实列（见 FeCrmApproval），
 * form_data 只留「提交那一刻的表单快照」用于留痕。
 *
 * <p>本类是那批列的**载体**：校验器把表单里的值解析成这一份，
 * 应用层再把它写进实体 —— 中间不直接碰实体，
 * 于是「哪些列属于哪种申请单」这件事只有一处说了算。
 *
 * <p><b>bizType 决定哪些列会被写</b>：请假单只写请假那几列，
 * 其它列保持原值 —— 不会因为「这次提交没带出差地址」就把出差地址清空。
 */
@Data
@Accessors(chain = true)
public class CrmApplyFieldSet {

    /** 这组字段属于哪种申请单（null 表示不是办公申请单，不写任何列） */
    private String bizType;

    /** 申请单起止时间（请假 / 出差） */
    private LocalDateTime startTime;

    /** 申请单结束时间（请假 / 出差） */
    private LocalDateTime endTime;

    /** 紧急状态（借款 / 请示） */
    private String urgency;

    /** 请假类型 */
    private String leaveType;

    /** 请假天数 */
    private BigDecimal leaveDays;

    /** 请假原因 */
    private String leaveReason;

    /** 出差天数 */
    private BigDecimal travelDays;

    /** 出差原因 */
    private String travelReason;

    /** 出差地址 */
    private String travelAddress;

    /** 出差费用预算 */
    private BigDecimal travelBudget;

    /** 借款类型 */
    private String loanType;

    /** 借款金额 */
    private BigDecimal loanAmount;

    /** 借款原因 */
    private String loanReason;

    /** 请示内容 */
    private String instructContent;

    /** 拜访客户名称 */
    private String visitCustomer;

    /** 拜访事由 */
    private String visitReason;

    /** 拜访时间 */
    private LocalDateTime visitTime;

    /** 空字段组：不是办公申请单时用它 */
    public static CrmApplyFieldSet empty() {
        return new CrmApplyFieldSet();
    }
}
