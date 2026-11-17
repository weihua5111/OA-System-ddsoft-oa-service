package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderFeedback;
import org.flowengine.partner.procurement.domain.query.FeTenderFeedbackQuery;

import java.util.List;

/**
 * 投诉建议仓储端口（契约 06 卷 §6.8）。20261117-chenweihua：提交受理 + 列表；后台回复/推进预留 update。
 */
public interface FeTenderFeedbackRepository {

    FeTenderFeedback selectById(Long id);

    PageResult<FeTenderFeedback> selectPage(int pageNum, int pageSize, FeTenderFeedbackQuery query);

    List<FeTenderFeedback> selectAll();

    int insert(FeTenderFeedback entity);

    int update(FeTenderFeedback entity);
}