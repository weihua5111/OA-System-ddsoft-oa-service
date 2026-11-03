package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * CRM 审批轨迹记录入参（BP-04）。
 *
 * <p>20261104-chenweihua：动作、状态前后值由调用方给，
 * 步序、步骤名、操作人、操作时间由服务层补 —— 这些是流水自身的结构，
 * 让每个调用方各写一遍必然出现步序跳号、步骤名写错。
 */
@Data
public class CrmApprovalFlowCmd {

    /** 关联审批单 id */
    private Long approvalId;

    /** 业务类型：order / payment / refund / reimbursement / work_order / task */
    private String bizType;

    /** 业务单据 id */
    private Long bizId;

    /** 动作：submit / approve / reject / return / revoke / transfer */
    private String action;

    /** 动作发生前的单据状态 */
    private String fromStatus;

    /** 动作发生后的单据状态 */
    private String toStatus;

    /** 审批意见 / 操作备注 */
    private String remark;

    /** 操作人 id；不传则取当前登录人 */
    private Long operatorId;

    /** 操作人姓名；不传则取当前登录人 */
    private String operatorName;

    /** 申请部门；不传则取当前登录人部门 */
    private Long deptId;
}
