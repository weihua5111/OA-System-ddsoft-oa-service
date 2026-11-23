package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 退款单命令对象。
 * 20261026-chenweihua：字段对齐 fe_crm_refund 的业务列（审计列由框架填充，前端不提交）。
 *
 * <p>status 与 approvalId 服务端不采信前端传值 —— 退款状态只能由提交/审批动作推进。
 */
@Data
public class RefundCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 退款单号 */
    private String refundNo;

    /** 客户 id */
    private Long customerId;

    /** 客户名称 */
    private String customerName;

    /** 订单 id */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 退款金额 */
    private BigDecimal amount;

    /** 退款日期 */
    private LocalDate refundDate;

    /** 退款原因 */
    private String reason;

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

    /**
     * 退款方式（转账 / 现金 / 支票 / 其它，取值域与付款方式一致）。
     *
     * <p>20261123-chenweihua：表与实体都有 method 列、列表也有「退款方式」列，
     * Cmd 却没收 —— 表单填了进不了库，这一列永远「—」。
     */
    private String method;

    /** 联系人（退款经办对接人） */
    private String contactName;

    /** 退款描述 */
    private String description;
}
