package org.flowengine.crm.domain.entity;

import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 回款计划。
 * 20261026-chenweihua：一条计划 = 一个订单下的一笔「该收多少钱、什么时候收」。
 *
 * <p>plan_amount 与 received_amount 都落库而不是现算：回款是逐笔累加的审批动作，
 * 每次审批通过都要在原值上累加，已收金额如果每次现算，一旦历史回款被改写，
 * 计划剩余金额会跟着漂移且无法还原。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（领域层红线 R1/R3），
 * 表映射落在 infrastructure 侧的 FeCrmPaymentPlanPO。
 */
@Data
@Accessors(chain = true)
public class FeCrmPaymentPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，序列化成字符串避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 计划单号 */
    private String planNo;

    /** 客户 id */
    private Long customerId;

    /** 客户名称（冗余落库，列表不再回查客户表） */
    private String customerName;

    /** 订单 id */
    private Long orderId;

    /** 订单号（冗余落库） */
    private String orderNo;

    /** 计划回款金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal planAmount;

    /** 已回款金额，由回款单审批通过累加 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal receivedAmount;

    /** 计划回款日期 */
    private LocalDate planDate;

    /** pending 待回款 / partial 部分回款 / received 已回款 / overdue 逾期，见 PaymentPlanStatusEnum */
    private String status;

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

    /** 回款期次（同订单内按计划回款日期先后，1 起） */
    private Integer period;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

    /**
     * 未回款金额。
     *
     * <p>20261030-chenweihua（BP-11）：计划金额 - 已回款金额，库里没有这一列（存下来会与两列不同步）。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal unreceivedAmount;

    /**
     * 逾期天数。
     *
     * <p>20261030-chenweihua（BP-11）：今天 - 计划回款日期，只对未完成的期次有意义（已回款的是 0）。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer overdueDays;

    /**
     * 订单总金额。
     *
     * <p>20261030-chenweihua（BP-11）：按 order_id 汇总订单表，一次查询取回，不逐行回查。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal orderAmount;

    /**
     * 订单归属人（订单的负责人）。
     *
     * <p>20261030-chenweihua（BP-11）：原型《回款计划》的列是「订单归属人」——
     * 说的是订单的负责人，不是计划的负责人，两者可能是不同的人。
     * 派生字段，由应用层按 order_id 一次查回。
     */
    private String orderOwnerName;

}
