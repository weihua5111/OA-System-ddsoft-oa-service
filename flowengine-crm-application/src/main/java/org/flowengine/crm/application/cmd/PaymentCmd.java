package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 回款单命令对象。
 * 20261026-chenweihua：字段对齐 fe_crm_payment 的业务列（审计列由框架填充，前端不提交）。
 *
 * <p>status 与 approvalId 服务端不采信前端传值 —— 单据状态只能由提交/审批动作推进，
 * 否则前端改一下 status 就能绕过审批直接变成「已通过」，审批流形同虚设。
 */
@Data
public class PaymentCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 回款单号 */
    private String paymentNo;

    /** 客户 id */
    private Long customerId;

    /** 客户名称 */
    private String customerName;

    /** 订单 id */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 回款金额 */
    private BigDecimal amount;

    /** 回款日期 */
    private LocalDate paymentDate;

    /** 回款方式 */
    private String method;

    /** 状态（服务端忽略前端传值） */
    private String status;

    /** 关联审批单 id（服务端忽略前端传值） */
    private Long approvalId;

    /** 负责人 id */
    private Long ownerId;

    /** 负责人姓名 */
    private String ownerName;

    /** 备注 */
    private String remark;
}
