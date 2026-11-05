package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.crm.domain.support.CrmFlagSerializer;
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

    /** 回款期次（对应回款计划的第几期，1 起） */
    private Integer period;

    /** 回款类型：full 全款 / partial 部分回款 */
    private String paymentType;

    /** 提交时间（单据提交进入审批的时刻） */
    private LocalDateTime applyTime;

    /** 审批时间（审批通过或驳回的时刻） */
    private LocalDateTime approveTime;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

    /**
     * 订单总金额。
     *
     * <p>20261030-chenweihua（BP-11）：<b>不是回款单表上的列</b> —— 订单总金额在 fe_crm_order，
     * 回款单在 fe_crm_payment，两者不在一张表里。由应用层按本页 order_id 一次性汇总回填。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal orderAmount;

    /**
     * 逾期状态：normal 正常 / overdue 逾期。
     *
     * <p>20261030-chenweihua（BP-11）：按该订单的回款计划里「已过计划日且未收齐」的期次判定 ——
     * 有这样的期次就是逾期，否则正常。没有回款计划的回款单按正常处理。
     */
    private String overdue;

    /**
     * 逾期天数。
     *
     * <p>20261030-chenweihua（BP-11）：该订单未收齐期次里最久的一档（今天 - 计划回款日期）。
     * 没有逾期时是 0 —— 与「没填」不同，逾期天数是确定的量，不是缺失信息。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer overdueDays;
    /**
     * 1 置顶。
     *
     * <p>20261105-chenweihua（BP-14）：原型《客户列表》《销售线索》《公共线索》《全部商机》
     * 《全部订单》《回款管理》《公海客户》《垃圾客户》的行内动作与底栏「更多操作」里都有
     * 「置顶 / 置顶记录」，此前因库里没有对应字段只能如实提示「后端未接入」。
     * 现在补上 is_top 标记列：置顶的记录在列表里排最前（与 is_key 重点客户同性质的标志位）。
     */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isTop;

}
