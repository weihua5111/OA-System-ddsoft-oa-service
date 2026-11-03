package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;
import org.flowengine.crm.domain.query.ApprovalFlowQuery;

import java.util.List;

/**
 * CRM 审批动作流水仓储端口（BP-04）。
 *
 * <p>20261104-chenweihua：应用层只认端口，不碰持久化实现。
 */
public interface FeCrmApprovalFlowRepository {

    /** 写一条轨迹 */
    Long insert(FeCrmApprovalFlow entity);

    /** 按条件查轨迹（按步序、时间正序） */
    List<FeCrmApprovalFlow> selectList(ApprovalFlowQuery query);

    /** 查某张单的下一个步序（已存在的最大 step_no + 1） */
    Integer nextStepNo(String bizType, Long bizId);

    /**
     * 查该审批单当前走到了第几级审批。
     *
     * <p>级次的算法：这张审批单上已经发生过的「审批级动作」（转他人审批 / 通过 / 否决 / 驳回）
     * 各占一级，所以级次 = 已有条数 + 1。
     * 第一次审批时是 1 级，转给他人之后对方再批就是 2 级 ——
     * 与原型的阶段条「提交审批 / 1级审批 / 2级审批 / 审批完成」对得上。
     *
     * @param approvalId 审批单 id
     * @return 级次（从 1 开始）
     */
    Integer nextApprovalLevel(Long approvalId);
}
