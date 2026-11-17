package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 退出审批入参（契约 05 卷 §5.8 POST /partner/exit/{id}/approve，真源 demo/exit.ts ExitApproveInput）。
 * 20261116-chenweihua：approver/opinion；审批人不得与发起人相同（不相容职务分离），意见必填。
 */
@Data
@Accessors(chain = true)
public class PartnerExitApproveCmd {

    /** 审批人（必填，不得与发起人相同） */
    private String approver;

    /** 审批意见（必填） */
    private String opinion;
}