package org.flowengine.crm.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.springframework.stereotype.Component;

/**
 * CRM 审批动作的越权守卫（BP-04）。
 *
 * <p>20261104-chenweihua：订单服务里早有一段「审批人身份校验」，
 * 但提交时根本不写 current_approver_id，那段校验实际是死代码；
 * 回款 / 退款 / 报销三个域连这段都没有。结果就是
 * 「谁能审批」只看权限码 —— 任何持 {@code crm:order:approve} 的人都能批任意单。
 *
 * <p>本类把这段逻辑抽出来共用，并明确两条口径：
 * <ul>
 *   <li><b>已指派 ⇒ 必须是指派人</b>：不是指派人来审批，直接 403 拒绝；</li>
 *   <li><b>未指派 ⇒ 放行但打 WARN</b>：部门没配负责人时不能把整条审批流堵死，
 *       但「这个单子没有审批人」这件事必须进日志，不能装作有规则。</li>
 * </ul>
 */
@Slf4j
@Component("crmApprovalActorGuard")
public class CrmApprovalActorGuard {

    /**
     * 断言当前登录人有权审批这张审批单。
     *
     * @param approval 审批单；为 null 表示还没提交审批
     * @param actorId 当前登录人 id
     * @param docLabel 单据中文名（用于报错文案）
     */
    public void assertCanApprove(FeCrmApproval approval, Long actorId, String docLabel) {
        if (approval == null) {
            throw new ServiceException("该" + docLabel + "没有待审批的审批单，请先提交审批");
        }
        Long assigned = approval.getCurrentApproverId();
        if (assigned == null) {
            log.warn("[CMR·审批] 审批单未指派审批人，任何持审批权限者均可审批：approvalId={}, bizType={}, bizId={}",
                    approval.getId(), approval.getBizType(), approval.getBizId());
            return;
        }
        if (!assigned.equals(actorId)) {
            log.warn("[CMR·审批] 非指派审批人尝试审批，已拒绝：approvalId={}, 指派人={}, 当前人={}",
                    approval.getId(), assigned, actorId);
            throw new ServiceException("该审批单不是指派给您审批的", 403);
        }
    }

    /**
     * 断言当前登录人有权撤销审批。
     *
     * <p>撤销是**申请人自己**的动作 —— 审批人无权替申请人撤回，
     * 否则「撤回」就变成了「否决」，两件事在审计时分不开。
     *
     * <p>20261104-chenweihua：除了申请人（单据归属人），<b>实际按下提交按钮的人</b>
     * （审批单的 create_by）也能撤 —— 订单的申请人是订单负责人，
     * 而代他人提交审批的往往是管理员本人；不让他撤，就会出现
     * 「我提交的、我却撤不掉」。
     *
     * @param approval 审批单
     * @param actorId 当前登录人 id
     * @param docLabel 单据中文名（用于报错文案）
     */
    public void assertCanRevoke(FeCrmApproval approval, Long actorId, String docLabel) {
        if (approval == null) {
            throw new ServiceException("该" + docLabel + "没有待审批的审批单，无法撤销审批");
        }
        if (approval.getApplicantId() != null && approval.getApplicantId().equals(actorId)) {
            return;
        }
        if (approval.getCreateBy() != null && approval.getCreateBy().equals(actorId)) {
            return;
        }
        log.warn("[CMR·审批] 非提交人尝试撤销审批，已拒绝：approvalId={}, 提交人={}, 当前人={}",
                approval.getId(), approval.getApplicantId(), actorId);
        throw new ServiceException("只有审批单的提交人可以撤销审批", 403);
    }
}
