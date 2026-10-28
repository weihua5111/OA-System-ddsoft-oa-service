package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 审批动作命令对象。
 * 20261026-chenweihua：订单审批与审批单审批是同一个动作（改的都是「这条单子批不批」），
 * 共用一个入参对象，避免两处各写一遍 result 的取值校验 —— 那是最容易出现口径分叉的地方。
 */
@Data
public class ApprovalActionCmd {

    /** 审批结果：approved / rejected / returned */
    private String result;

    /** 审批意见 */
    private String remark;
}
