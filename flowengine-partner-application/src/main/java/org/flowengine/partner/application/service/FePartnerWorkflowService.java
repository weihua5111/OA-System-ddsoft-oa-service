package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerWorkflowHandleCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.domain.query.FePartnerApprovalTaskQuery;

/**
 * 统一审批待办应用服务（契约 05 卷 §5.9 专项族 workflow / 附录 A.100.20，真源 demo/workflow.ts）。
 *
 * <p>20261116-chenweihua：SLA 后端派生 slaResult（normal/due/overdue，附录无此列 ⇒ transient）；
 * 列表按 SLA 权重内存排序+分页（超时→临期→常规→已处理，同级剩余天数升序；跨 source 派生计算零裸 SQL）。
 * handle 统一四动作 approve/reject/delegate/withdraw，守卫逐条拦截（非 join），轨迹只追加，返回各动作成功文案。
 * keyword 过滤 title/bizNo/submitter（demo 含 partnerName，后端省略，§5.13 注明）。</p>
 */
public interface FePartnerWorkflowService {

    /** 审批待办分页（source/status/keyword 过滤；SLA 权重内存排序+分页，逐条设 slaResult） */
    PageResult<FePartnerApprovalTask> pageTask(int pageNum, int pageSize, FePartnerApprovalTaskQuery query);

    /** 处理审批：approve/reject/delegate/withdraw 四动作，置状态 + 追加轨迹，返回成功文案 */
    String handle(Long id, PartnerWorkflowHandleCmd cmd);
}
