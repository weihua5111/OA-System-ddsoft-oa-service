package org.flowengine.crm.domain.support;

import org.flowengine.crm.domain.enums.CrmDocActionEnum;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;

import java.util.List;

/**
 * CRM 单据「当前状态 → 可执行动作」策略（BP-04）。
 *
 * <p>20261104-chenweihua：这件事以前只有前端在做 ——
 * 订单靠一张变体表（detailVariants.ts 的 ORDER_VARIANT_META），
 * 工单和任务靠模板里的 v-if。前端算出来的显隐**不是安全边界**：
 * 猜错状态或直接调接口，服务端照样放行。
 *
 * <p>本类是服务端侧的唯一口径：<b>动作端点用它判「这个动作现在能不能做」，
 * 详情端点用它算「把哪些动作下发给前端」</b>。两边同源，才不会出现
 * 「页面给了按钮、点了却报状态不允许」。
 *
 * <p><b>规则必须与各域服务端的状态机一致</b>：
 * 审批型单据用 FinanceApprovalStatusEnum / OrderStatusEnum 的口径，
 * 工单用 WorkOrderStatusEnum.allowedTargets()，任务用 TaskStatusEnum.allowedTargets()。
 * 本类里出现的动作集合，服务端一定放行；服务端放行的动作，本类一定列出来 ——
 * 少列一个，页面上就少一个能用的按钮；多列一个，点了必然报错。
 */
public final class CrmDocActionPolicy {

    private CrmDocActionPolicy() {
    }

    /**
     * 按域与状态算出当前可执行的动作。
     *
     * @param domain 单据域
     * @param status 当前状态码
     * @param context 判定上下文（审批单有无 / 我是不是审批人 / 我是不是归属人）
     * @return 可执行动作码（有序，前端按此顺序渲染）
     */
    public static List<CrmDocActionEnum> resolve(CrmDocDomainEnum domain, String status, CrmDocActionContext context) {
        if (domain == null || status == null) {
            return List.of();
        }
        CrmDocActionContext ctx = context == null ? CrmDocActionContext.none() : context;
        if (domain == CrmDocDomainEnum.WORK_ORDER) {
            return resolveWorkOrder(status);
        }
        if (domain == CrmDocDomainEnum.TASK) {
            return resolveTask(status);
        }
        return resolveApproval(domain, status, ctx);
    }

    /**
     * 审批型单据（订单 / 回款 / 退款 / 报销）。
     *
     * <p>六个状态的口径与 FinanceApprovalStatusEnum / OrderStatusEnum 一致：
     * unsubmitted（未提交）/ approving（审批中）/ approved（已通过）/
     * rejected（被否决）/ revoked（已撤销）/ returned（被驳回）。
     */
    private static List<CrmDocActionEnum> resolveApproval(CrmDocDomainEnum domain, String status, CrmDocActionContext ctx) {
        switch (status) {
            case "unsubmitted":
                return List.of(CrmDocActionEnum.EDIT, CrmDocActionEnum.SUBMIT, CrmDocActionEnum.REMOVE);
            case "approving":
                // 审批中：当前审批人拿审批动作，别人拿「撤销审批」。
                // 原型把「审批中」拆成「待审批」（我是审批人）与「审批中」（已流转出去）
                // 两个导出，服务端用「当前登录人是不是当前审批人」这一个事实把两者分开。
                if (ctx.isCurrentApprover()) {
                    return List.of(CrmDocActionEnum.APPROVE, CrmDocActionEnum.VETO, CrmDocActionEnum.RETURN,
                            CrmDocActionEnum.TRANSFER_APPROVAL, CrmDocActionEnum.EDIT);
                }
                return List.of(CrmDocActionEnum.REVOKE);
            case "approved":
                // 已通过：订单可以驳回审批（原型的已通过变体里有「驳回审批」按钮）。
                //
                // ⚠️ 财务三单据（回款 / 退款 / 报销）**不给**这个动作 ——
                //    回款审批通过时已经把金额冲抵进回款计划（received_amount），
                //    驳回就得把冲抵退回去；而回款计划的已收金额既有审批冲抵来的、
                //    也有种子数据直接写的（received_amount / status），
                //    要退干净只能整体重放分配，那会把种子数据一起冲掉。
                //    与其做一个会把账冲坏的「驳回」，不如不给这个动作。
                //
                // 删除与编辑都不在此列 —— 已通过的单据是凭证，
                // 服务端 remove 会拒绝；财务三单据的 update 也按 isEditable() 拒绝。
                if (domain == CrmDocDomainEnum.ORDER) {
                    return List.of(CrmDocActionEnum.ADD_FOLLOWUP, CrmDocActionEnum.ADD_TASK,
                            CrmDocActionEnum.ADD_WORK_ORDER, CrmDocActionEnum.TEAM, CrmDocActionEnum.TRANSFER,
                            CrmDocActionEnum.RETURN, CrmDocActionEnum.EDIT);
                }
                return List.of();
            case "rejected":
            case "revoked":
            case "returned":
                // 被否决 / 已撤销 / 被驳回：改一改可以重新提交。
                return List.of(CrmDocActionEnum.EDIT, CrmDocActionEnum.SUBMIT, CrmDocActionEnum.REMOVE);
            default:
                return List.of();
        }
    }

    /**
     * 工单。
     *
     * <p>口径严格照 WorkOrderStatusEnum.allowedTargets()：
     * pending → finished / returned；returned → pending；finished 是终态。
     * 「被退回的工单不能直接完结」这条规则也照抄 —— 退回的动作在服务端同样被拒。
     */
    private static List<CrmDocActionEnum> resolveWorkOrder(String status) {
        switch (status) {
            case "pending":
                return List.of(CrmDocActionEnum.FINISH, CrmDocActionEnum.WORK_ORDER_RETURN,
                        CrmDocActionEnum.WORK_ORDER_TRANSFER, CrmDocActionEnum.EDIT);
            case "returned":
                // 被退回 → 重新提交回待处理队列。
                return List.of(CrmDocActionEnum.REOPEN, CrmDocActionEnum.EDIT, CrmDocActionEnum.REMOVE);
            case "finished":
                return List.of(CrmDocActionEnum.REMOVE);
            default:
                return List.of();
        }
    }

    /**
     * 任务。
     *
     * <p>口径严格照 TaskStatusEnum.allowedTargets()：
     * not_started → doing / cancelled；doing → finished / unfinished / cancelled / timeout；
     * unfinished 与 timeout → doing / finished / cancelled；finished 与 cancelled 是终态。
     */
    private static List<CrmDocActionEnum> resolveTask(String status) {
        switch (status) {
            case "not_started":
                // 未开始只能进「进行中」或取消 —— 不能直接完成。
                return List.of(CrmDocActionEnum.TASK_START, CrmDocActionEnum.CANCEL,
                        CrmDocActionEnum.EDIT, CrmDocActionEnum.REMOVE);
            case "doing":
                return List.of(CrmDocActionEnum.FINISH, CrmDocActionEnum.UNFINISH, CrmDocActionEnum.CANCEL,
                        CrmDocActionEnum.EDIT, CrmDocActionEnum.REMOVE);
            case "timeout":
                // 超时只能回到进行中 / 完成 / 取消 —— 不能标「未完成」。
                return List.of(CrmDocActionEnum.TASK_START, CrmDocActionEnum.FINISH, CrmDocActionEnum.CANCEL,
                        CrmDocActionEnum.EDIT, CrmDocActionEnum.REMOVE);
            case "unfinished":
                return List.of(CrmDocActionEnum.TASK_START, CrmDocActionEnum.FINISH, CrmDocActionEnum.CANCEL,
                        CrmDocActionEnum.EDIT, CrmDocActionEnum.REMOVE);
            case "finished":
            case "cancelled":
                return List.of(CrmDocActionEnum.REMOVE);
            default:
                return List.of();
        }
    }
}
