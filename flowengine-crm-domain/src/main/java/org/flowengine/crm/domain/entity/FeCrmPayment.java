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

/**
 * CRM 回款单。
 * 20261026-chenweihua：回款单是「实际收到了钱」的单据，必须走审批，
 * 审批通过才允许计入回款计划，因此 status 与审批单状态保持逐字一致。
 *
 * <p>金额一律 BigDecimal：回款金额是财务口径，二进制浮点在累加几十万笔后
 * 会出现 0.1+0.2=0.30000000000000004 这类尾差，账目对不上无法排查。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmPayment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，序列化成字符串避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 回款单号 */
    private String paymentNo;

    /** 客户 id */
    private Long customerId;

    /** 客户名称（冗余落库） */
    private String customerName;

    /** 订单 id，审批通过时据此联动回款计划 */
    private Long orderId;

    /** 订单号（冗余落库） */
    private String orderNo;

    /** 回款金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** 回款日期 */
    private LocalDate paymentDate;

    /** transfer 转账 / cash 现金 / check 支票 / other 其它，见 PaymentMethodEnum */
    private String method;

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
}
