package org.flowengine.crm.domain.support;

import lombok.Data;

/**
 * CRM 单据动作判定上下文（BP-04）。
 *
 * <p>20261104-chenweihua：同一个状态对不同的人给出的动作是不一样的 ——
 * 订单在「审批中」时，**当前审批人**看到的是「通过 / 否决 / 驳回 / 转他人审批」，
 * 别人看到的是「撤销审批」。这三个事实以前只有前端知道（它自己查审批单自己判断），
 * 现在要由服务端算出来下发，就得先把「判断需要哪些事实」显式化。
 *
 * <p>事实只有三条，缺一不可：
 * <ul>
 *   <li>有没有在流转的审批单 —— 没有审批单就没有审批动作；</li>
 *   <li>当前登录人是不是这张单的当前审批人 —— 决定给不给审批动作；</li>
 *   <li>当前登录人是不是单据的归属人 —— 决定给不给「撤销 / 撤回」这类本人动作。</li>
 * </ul>
 */
@Data
public class CrmDocActionContext {

    /** 有没有在流转的审批单 */
    private boolean approvalPresent;

    /** 当前登录人是不是这张单的当前审批人 */
    private boolean currentApprover;

    /** 当前登录人是不是单据的归属人（负责人 / 申请人） */
    private boolean owner;

    /** 三个事实全为否的空上下文 */
    public static CrmDocActionContext none() {
        return new CrmDocActionContext();
    }
}
