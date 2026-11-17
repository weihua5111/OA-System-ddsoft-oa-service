package org.flowengine.partner.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 统一审批轨迹条目（契约 05 卷附录 A.100.20 ApprovalTask.trail，demo/workflow.ts ApprovalTrail）。
 * 20261116-chenweihua：落 fe_partner_approval_task.trail text JSON 数组的元素形状；
 * at 为 yyyy-MM-dd，node 为节点名（岗位）。轨迹只追加不修改（可追溯）。
 */
@Data
@Accessors(chain = true)
public class FePartnerApprovalTrail implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 留痕日期 yyyy-MM-dd */
    private String at;

    /** 操作人 */
    private String actor;

    /** 动作（提交申请 / 审批通过 / 审批驳回 / 转办给 X / 撤回申请） */
    private String action;

    /** 意见 */
    private String opinion;

    /** 节点名（岗位） */
    private String node;
}