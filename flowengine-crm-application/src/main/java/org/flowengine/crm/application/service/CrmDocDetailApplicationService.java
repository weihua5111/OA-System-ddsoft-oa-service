package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;
import org.flowengine.crm.domain.enums.CrmDocActionEnum;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.support.CrmDocActionContext;
import org.flowengine.crm.domain.support.CrmDocActionPolicy;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 单据详情组装服务（BP-04）。
 *
 * <p>20261104-chenweihua：原先六个详情页各自去调「单据 + 审批单 + 关联数据」三四个接口，
 * 再在前端把状态翻译成「现在能做什么」。现在统一由服务端一次给全：
 * <b>单据主体 + 状态 + 可执行动作 + 审批轨迹</b>。
 *
 * <p>动作与动作端点用同一套规则（{@link CrmDocActionPolicy}），
 * 所以「页面给了按钮」与「服务端会放行」必然一致 ——
 * 不会出现点一下才报「当前状态不允许」。
 */
@Service("crmDocDetailApplicationService")
@RequiredArgsConstructor
public class CrmDocDetailApplicationService {

    private final FeCrmApprovalRepository approvalRepository;

    private final CrmApprovalFlowApplicationService flowApplicationService;

    /**
     * 组装单据详情。
     *
     * @param cmd 各域传进来的单据信息
     * @return 详情
     */
    public CrmDocDetailVO build(CrmDocDetailCmd cmd) {
        if (cmd == null || cmd.getDomain() == null) {
            return new CrmDocDetailVO();
        }
        CrmDocDetailVO vo = new CrmDocDetailVO();
        vo.setDocType(cmd.getDomain().getCode());
        vo.setDocId(cmd.getDocId());
        vo.setStatus(cmd.getStatus());
        vo.setStatusLabel(cmd.getDomain().statusLabel(cmd.getStatus()));
        vo.setDoc(cmd.getDoc());

        FeCrmApproval approval = resolveApproval(cmd);
        vo.setApproval(approval);

        vo.setActions(resolveActions(cmd, approval));
        vo.setFlow(resolveFlow(cmd));
        return vo;
    }

    /**
     * 找这张单据的审批单。
     *
     * <p>优先用单据上带的 approvalId（回款 / 退款 / 报销有这一列）；
     * 订单没有这一列（它按 biz_type + biz_id 反查），这里统一兜住。
     */
    private FeCrmApproval resolveApproval(CrmDocDetailCmd cmd) {
        if (cmd.getApprovalId() != null) {
            return approvalRepository.selectById(cmd.getApprovalId());
        }
        if (cmd.getDocId() == null) {
            return null;
        }
        ApprovalQuery query = new ApprovalQuery();
        query.setBizType(cmd.getDomain().getCode());
        query.setBizId(cmd.getDocId());
        List<FeCrmApproval> list = approvalRepository.selectList(query);
        if (list == null || list.isEmpty()) {
            return null;
        }
        // 取最近提交的那张：一张单可能被反复提交过多次（驳回后重提）
        FeCrmApproval latest = list.get(0);
        LocalDateTime latestTime = latest.getApplyTime();
        for (FeCrmApproval item : list) {
            LocalDateTime time = item.getApplyTime();
            if (time == null) {
                continue;
            }
            if (latestTime == null || time.isAfter(latestTime)) {
                latest = item;
                latestTime = time;
            }
        }
        return latest;
    }

    /**
     * 算当前可执行的动作。
     *
     * <p>三个事实：有没有在流转的审批单 / 我是不是当前审批人 / 我是不是归属人。
     */
    private List<String> resolveActions(CrmDocDetailCmd cmd, FeCrmApproval approval) {
        CrmDocActionContext context = new CrmDocActionContext();
        Long actorId = currentUserId();
        boolean approving = cmd.getStatus() != null && "approving".equals(cmd.getStatus());
        context.setApprovalPresent(approving && approval != null);
        context.setCurrentApprover(approving && approval != null
                && approval.getCurrentApproverId() != null
                && approval.getCurrentApproverId().equals(actorId));
        context.setOwner(cmd.getOwnerId() != null && cmd.getOwnerId().equals(actorId));
        List<CrmDocActionEnum> actions = CrmDocActionPolicy.resolve(cmd.getDomain(), cmd.getStatus(), context);
        return actions.stream().map(CrmDocActionEnum::getCode).toList();
    }

    /** 审批轨迹 */
    private List<FeCrmApprovalFlow> resolveFlow(CrmDocDetailCmd cmd) {
        if (cmd.getDocId() == null) {
            return List.of();
        }
        List<FeCrmApprovalFlow> flow = flowApplicationService.listByBiz(cmd.getDomain().getCode(), cmd.getDocId());
        return flow == null ? List.of() : flow;
    }

    /** 当前登录人 id；取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
