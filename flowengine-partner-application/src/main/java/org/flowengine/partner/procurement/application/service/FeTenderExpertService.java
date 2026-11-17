package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderExpertDrawCmd;
import org.flowengine.partner.procurement.application.view.DrawResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.query.FeTenderExpertQuery;

import java.util.List;

/**
 * 评标专家应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 抽取 + §6.5.3 主档 CRUD）。
 * 20261117-chenweihua：抽取 = 单数≥5 → 评标预建 → 不重复组建 → 库容 → 种子洗牌 → 回避剔除 → 凑满 count。
 */
public interface FeTenderExpertService {

    PageResult<FeTenderExpert> pageExpert(int pageNum, int pageSize, FeTenderExpertQuery query);

    Long createExpert(FeTenderExpert entity);

    void updateExpert(FeTenderExpert entity);

    void deleteExpert(List<Long> ids);

    DrawResult draw(TenderExpertDrawCmd cmd);
}