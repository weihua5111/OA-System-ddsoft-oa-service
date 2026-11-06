package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.query.ApprovalFlowQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalFlowRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 审批动作流水应用服务（BP-04）。
 *
 * <p>20261104-chenweihua：单据的每一次提交 / 审批 / 否决 / 驳回 / 撤销 / 转他人审批
 * 都要留下可还原的一行。轨迹是**单据详情页动态区的唯一数据源** ——
 * 前端不该再自己按状态拼「已提交」「审批结果」两条。
 *
 * <p><b>写流水失败不阻断主流程</b>：审批已经成功了，因为写不下一条轨迹就让整个审批回滚，
 * 那是拿「记账」的事去卡「办事」的事 —— 账本坏了可以补，审批不能重来。
 * 所以这里只告警。
 */
@Slf4j
@Service("crmApprovalFlowApplicationService")
@RequiredArgsConstructor
public class CrmApprovalFlowApplicationService {

    private final FeCrmApprovalFlowRepository flowRepository;

    /**
     * 记一条轨迹。
     *
     * @param cmd 轨迹内容
     */
    public void record(CrmApprovalFlowCmd cmd) {
        if (cmd == null) {
            return;
        }
        try {
            if (StringUtils.isBlank(cmd.getBizType()) || cmd.getBizId() == null
                    || StringUtils.isBlank(cmd.getAction())) {
                log.warn("[CRM·审批流水] 轨迹参数不全，跳过：bizType={}, bizId={}, action={}",
                        cmd.getBizType(), cmd.getBizId(), cmd.getAction());
                return;
            }
            FeCrmApprovalFlow flow = new FeCrmApprovalFlow();
            flow.setApprovalId(cmd.getApprovalId());
            flow.setBizType(cmd.getBizType());
            flow.setBizId(cmd.getBizId());
            flow.setStepNo(flowRepository.nextStepNo(cmd.getBizType(), cmd.getBizId()));
            flow.setStepName(resolveStepName(cmd));
            flow.setAction(cmd.getAction());
            flow.setFromStatus(cmd.getFromStatus());
            flow.setToStatus(cmd.getToStatus());
            flow.setOperatorId(cmd.getOperatorId() == null ? currentUserId() : cmd.getOperatorId());
            flow.setOperatorName(cmd.getOperatorName() == null ? currentUserName() : cmd.getOperatorName());
            flow.setDeptId(cmd.getDeptId() == null ? currentDeptId() : cmd.getDeptId());
            flow.setRemark(cmd.getRemark());
            flow.setOperateTime(LocalDateTime.now());
            flow.setDelFlag("0");
            flowRepository.insert(flow);
        } catch (Exception e) {
            // 写流水失败不影响主流程 —— 审批已经发生的事，不能因为记账失败被回滚。
            log.warn("[CRM·审批流水] 记录轨迹失败（不影响主流程）：bizType={}, bizId={}, action={}, err={}",
                    cmd.getBizType(), cmd.getBizId(), cmd.getAction(), e.getMessage());
        }
    }

    /**
     * 取某张单据的整条轨迹。
     *
     * @param bizType 业务类型
     * @param bizId 单据 id
     * @return 轨迹（按步序正序）
     */
    public List<FeCrmApprovalFlow> listByBiz(String bizType, Long bizId) {
        if (StringUtils.isBlank(bizType) || bizId == null) {
            return List.of();
        }
        ApprovalFlowQuery query = new ApprovalFlowQuery();
        query.setBizType(bizType);
        query.setBizId(bizId);
        return flowRepository.selectList(query);
    }

    /**
     * 步骤名。
     *
     * <p>20261104-chenweihua：原型阶段条是「提交审批 / 1级审批 / 2级审批 / 审批完成」，
     * 所以审批类动作要带上级次 —— 级次取「这张审批单上已经发生过的审批级动作数 + 1」，
     * 第一次审批是 1 级，转给他人之后对方再批就是 2 级。
     */
    private String resolveStepName(CrmApprovalFlowCmd cmd) {
        CrmFlowActionEnum action = CrmFlowActionEnum.ofCode(cmd.getAction());
        if (action == null) {
            return cmd.getAction();
        }
        switch (action) {
            case SUBMIT:
                return "提交审批";
            case REVOKE:
                return "撤销审批";
            case APPROVE, REJECT, RETURN, TRANSFER:
                Integer level = flowRepository.nextApprovalLevel(cmd.getApprovalId());
                int value = level == null ? 1 : level;
                return value + "级审批";
            default:
                // 工单 / 任务这类流程型单据没有「级次」，直接用动作自己的文案。
                return action.getLabel();
        }
    }

    /** 当前登录人 id；取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人展示名；取不到返回 null */
    private String currentUserName() {
        try {
            String nickName = LoginHelper.getNickName();
            if (StringUtils.isNotBlank(nickName)) {
                return nickName;
            }
            return LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人部门 id；取不到返回 null */
    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }
}
