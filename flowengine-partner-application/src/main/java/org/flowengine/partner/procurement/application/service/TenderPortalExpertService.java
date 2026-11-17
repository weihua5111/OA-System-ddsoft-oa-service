package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.view.BidOption;
import org.flowengine.partner.procurement.application.view.EvalOverview;
import org.flowengine.partner.procurement.application.view.ExpertAssignment;
import org.flowengine.partner.procurement.application.view.PendingTodo;

import java.util.List;

/**
 * 专家/评委工作台只读服务（契约 06 卷 §6.6，token 身份 = expert/judge）。
 * 20261117-chenweihua：仅本人参与的评标与打分；投标人选项匿名编号（P9 不暴露供应商名）；
 * avoidHint 只提示需回避，不暴露关联供应商。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
public interface TenderPortalExpertService {

    PageResult<ExpertAssignment> assignments(int pageNum, int pageSize, Long expertId);

    PageResult<PendingTodo> todos(int pageNum, int pageSize, Long expertId);

    EvalOverview overview(Long evaluationId, Long expertId);

    List<BidOption> bidOptions(Long evaluationId, Long expertId);
}