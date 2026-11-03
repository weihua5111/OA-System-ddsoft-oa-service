package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 转他人审批入参（BP-04）。
 *
 * <p>20261104-chenweihua：原型的阶段条是「提交审批 / 1级审批 / 2级审批 / 审批完成」，
 * 而 1 级审批人可以把单子转给 2 级审批人 —— 这一步此前没有后端接口，
 * 页面上「转他人审批」按钮是置灰的（detailActions.ts 里写着「后端尚未提供」）。
 *
 * <p>转办不是审批结果：它只是把「下一棒交给谁」换掉，
 * 所以入参要的是**新的审批人**与**转办理由**，不是 result。
 */
@Data
public class ApprovalTransferCmd {

    /** 新的审批人 id */
    private Long approverId;

    /** 新的审批人姓名（冗余列，页面直接显示） */
    private String approverName;

    /** 转办理由 */
    private String reason;
}
