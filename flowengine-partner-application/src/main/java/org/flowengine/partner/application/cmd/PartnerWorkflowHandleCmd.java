package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 统一审批处理入参（契约 05 卷 §5.9 POST /partner/workflow/task/{id}/handle，真源 demo/workflow.ts approve/reject/delegate/withdraw）。
 * 20261116-chenweihua：四动作统一 cmd——action=approve/reject/delegate/withdraw；
 * approve/reject 用 actor+opinion；delegate 用 actor+delegateTo+opinion(可空，空回落「转办处理」)；withdraw 用 actor+reason。
 * 各动作守卫逐条拦截（非 join），文案逐字复刻 demo。
 */
@Data
@Accessors(chain = true)
public class PartnerWorkflowHandleCmd {

    /** 审批动作（必填）：approve/reject/delegate/withdraw */
    private String action;

    /** 操作人（approve/reject/delegate 必填；withdraw 须等于提交人） */
    private String actor;

    /** 意见（approve 必填审批意见；reject 必填驳回原因；delegate 可空） */
    private String opinion;

    /** 转办对象（delegate 必填） */
    private String delegateTo;

    /** 撤回原因（withdraw 必填） */
    private String reason;
}
