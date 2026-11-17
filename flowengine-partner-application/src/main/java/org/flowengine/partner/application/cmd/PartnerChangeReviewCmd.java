package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 变更审批入参（契约 05 卷 §5.9 POST /partner/change/{id}/review，真源 demo/change.ts ReviewInput）。
 * 20261116-chenweihua：decision 审批结论 approved/rejected（后端加枚举校验）；
 * approver 必填且不得与提交人相同（不相容职务分离），opinion 必填。
 */
@Data
@Accessors(chain = true)
public class PartnerChangeReviewCmd {

    /** 审批结论（必填）：approved/rejected */
    private String decision;

    /** 审批人（必填，不得与提交人相同） */
    private String approver;

    /** 审批意见（必填） */
    private String opinion;
}
