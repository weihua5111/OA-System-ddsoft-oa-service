package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.common.JsonbTextSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CRM 审批单（通用）。
 * 20261026-chenweihua：订单、回款、退款、报销、请假、出差、借款、请示、拜访共用一张审批表，
 * 用 biz_type 区分来源业务 —— 每种单据各建一张审批表，会让审批流代码按单据类型复制九份，
 * 每次改审批规则都要改九处。
 *
 * <p><b>表单快照 form_data</b>：提交审批时把业务表单内容冻结成 jsonb，
 * 审批人看到的是提交那一刻的内容，而不是业务表当前值 —— 否则审批过程中改了金额，
 * 审批人批的是一个数、最终生效的是另一个数。
 *
 * <p><b>状态取值与订单审批结果同码</b>（approved / rejected / returned / revoked）：
 * 订单状态与审批单状态必须一致，同码是让「两边一致」不需要额外映射表的最省事做法。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>，表映射在 infrastructure 侧的
 * FeCrmApprovalPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmApproval implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度后「按 id 查不到记录」 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 审批单号 */
    private String serialNo;

    /** 业务类型：order / payment / refund / reimbursement / leave / travel / loan / request / visit */
    private String bizType;

    /** 业务单据 id */
    private Long bizId;

    /** 业务单据名称（冗余列，列表页直接读，不回查业务表） */
    private String bizName;

    /** 业务金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal bizAmount;

    /** 申请人 */
    private Long applicantId;

    /** 申请人姓名（冗余列） */
    private String applicantName;

    /** 申请部门 */
    private Long deptId;

    /** 审批状态：approving / approved / rejected / revoked / returned */
    private String status;

    /** 当前审批人 */
    private Long currentApproverId;

    /** 当前审批人姓名（冗余列） */
    private String currentApproverName;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 审批完成时间 */
    private LocalDateTime approveTime;

    /** 审批意见 */
    private String approveRemark;

    /**
     * 业务表单快照，jsonb 文本（契约 §2.1 形状：Record&lt;string, unknown&gt;）。
     * 20261026-chenweihua：出参用 JsonbTextSerializer 还原成对象，前端按契约形状直接用。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String formData;

    /* ---------------------------------------------------------------------
     * 办公申请单专有字段（BP-03）
     *
     * 20261103-chenweihua：这些字段原来是只放在 form_data(jsonb) 里的，
     * 结果是原型的列头筛选一个都实现不了（jsonb 上筛要写 SQL 片段，
     * 与 CRM 域「零裸 SQL」的规范冲突），排序也做不了（BP-02 的排序白名单走列引用）。
     * 五种办公申请的字段是固定 schema、不是任意 JSON，所以提升成真实列。
     *
     * <p><b>form_data 仍然保留</b>：它是「提交那一刻的表单快照」，
     * 列是为了能筛能排 —— 两者不是一回事。
     *
     * <p><b>只有五种办公申请单会写这些列</b>：订单 / 回款 / 退款 / 报销走各自的业务表，
     * 它们的审批单填这些列只是噪音。
     * --------------------------------------------------------------------- */

    /** 申请单起止时间（请假 / 出差） */
    private LocalDateTime startTime;

    /** 申请单结束时间（请假 / 出差） */
    private LocalDateTime endTime;

    /** 紧急状态（借款 / 请示）：一般 / 紧急 / 非常紧急 */
    private String urgency;

    /** 请假类型：事假 / 病假 / 产假 / 年假 / 调休假 */
    private String leaveType;

    /** 请假天数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal leaveDays;

    /** 请假原因 */
    private String leaveReason;

    /** 出差天数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal travelDays;

    /** 出差原因 */
    private String travelReason;

    /** 出差地址 */
    private String travelAddress;

    /** 出差费用预算 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal travelBudget;

    /** 借款类型：个人借款 / 差旅借款 / 采购借款 / 备用金 */
    private String loanType;

    /** 借款金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal loanAmount;

    /** 借款原因 */
    private String loanReason;

    /** 请示内容（biz_type = request） */
    private String instructContent;

    /** 拜访客户名称 */
    private String visitCustomer;

    /** 拜访事由 */
    private String visitReason;

    /** 拜访时间 */
    private LocalDateTime visitTime;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
