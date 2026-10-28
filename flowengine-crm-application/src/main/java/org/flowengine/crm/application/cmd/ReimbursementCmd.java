package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报销单命令对象。
 * 20261026-chenweihua：字段对齐 fe_crm_reimbursement 的业务列（审计列由框架填充，前端不提交）。
 *
 * <p>expenseIds 对应库里的 jsonb 数组（契约 §2.1），前端按 string[] 传。
 *
 * <p>status、approveTime、approvalId 服务端不采信前端传值 ——
 * 报销状态与审批时间只能由审批动作产生。
 */
@Data
public class ReimbursementCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 报销单号 */
    private String reimbursementNo;

    /** 申请人 id */
    private Long applicantId;

    /** 申请人姓名 */
    private String applicantName;

    /** 申请部门 id */
    private Long deptId;

    /** 报销总金额 */
    private BigDecimal amount;

    /** 状态（服务端忽略前端传值） */
    private String status;

    /** 申请时间（为空时取当前时间） */
    private LocalDateTime applyTime;

    /** 审批通过时间（服务端忽略前端传值） */
    private LocalDateTime approveTime;

    /** 关联审批单 id（服务端忽略前端传值） */
    private Long approvalId;

    /** 关联费用 id 列表 */
    private List<String> expenseIds;

    /** 备注 */
    private String remark;
}
