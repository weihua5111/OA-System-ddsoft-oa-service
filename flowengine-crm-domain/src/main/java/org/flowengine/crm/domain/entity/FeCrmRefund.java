package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

/**
 * CRM 退款单。
 * 20261026-chenweihua：退款同样走审批，审批单 biz_type='refund'，
 * 单据状态与审批单状态逐字一致，便于审批中心统一处理。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmRefund implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，序列化成字符串避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 退款单号 */
    private String refundNo;

    /** 客户 id */
    private Long customerId;

    /** 客户名称（冗余落库） */
    private String customerName;

    /** 订单 id */
    private Long orderId;

    /** 订单号（冗余落库） */
    private String orderNo;

    /** 退款金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** 退款日期 */
    private LocalDate refundDate;

    /** 退款原因 */
    private String reason;

    /** approving / approved / rejected / revoked / returned，见 FinanceApprovalStatusEnum */
    private String status;

    /** 关联审批单 id */
    private Long approvalId;

    /** 负责人 id */
    private Long ownerId;

    /** 负责人姓名（冗余落库） */
    private String ownerName;

    /** 备注 */
    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /** 退款方式：transfer 转账 / cash 现金 / check 支票 / other 其它 */
    private String method;

    /** 联系人姓名 */
    private String contactName;

    /** 退款描述（与 reason 退款原因并列） */
    private String description;

    /** 提交时间 */
    private LocalDateTime applyTime;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

}
