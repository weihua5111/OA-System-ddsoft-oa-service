package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 费用命令对象。
 * 20261026-chenweihua：字段对齐 fe_crm_expense 的业务列（审计列由框架填充，前端不提交）。
 *
 * <p>status 与 reimbursementId 服务端不采信前端传值 ——
 * 费用是否已报销由报销单审批通过决定，关联关系也只能由服务端建立。
 */
@Data
public class ExpenseCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 费用单号 */
    private String expenseNo;

    /**
     * 费用名称（原型列表默认列）。
     *
     * <p>20261123-chenweihua：实体与表都有这一列，Cmd 却没收 —— 表单填了也进不了库，
     * 列表里「费用名称」永远显示「—」。
     */
    private String expenseName;

    /** 费用描述（与备注并列的明细说明） */
    private String description;

    /** 客户 id */
    private Long customerId;

    /** 客户名称 */
    private String customerName;

    /** 商机 id */
    private Long opportunityId;

    /** 商机名称 */
    private String opportunityName;

    /** 订单 id */
    private Long orderId;

    /** 费用类型 */
    private String expenseType;

    /** 费用金额 */
    private BigDecimal amount;

    /** 费用发生日期 */
    private LocalDate expenseDate;

    /** 报销状态（服务端忽略前端传值） */
    private String status;

    /** 关联报销单 id（服务端忽略前端传值） */
    private Long reimbursementId;

    /** 负责人 id */
    private Long ownerId;

    /** 负责人姓名 */
    private String ownerName;

    /** 备注 */
    private String remark;
}
