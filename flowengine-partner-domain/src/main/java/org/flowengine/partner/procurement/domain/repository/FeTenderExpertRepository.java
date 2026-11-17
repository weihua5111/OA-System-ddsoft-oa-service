package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.query.FeTenderExpertQuery;

import java.util.Collection;
import java.util.List;

/**
 * 评标专家仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：selectAll 供抽取洗牌/专家数/冲突回避率指标。
 */
public interface FeTenderExpertRepository {

    FeTenderExpert selectById(Long id);

    PageResult<FeTenderExpert> selectPage(int pageNum, int pageSize, FeTenderExpertQuery query);

    List<FeTenderExpert> selectAll();

    List<FeTenderExpert> selectByIds(Collection<Long> ids);

    int insert(FeTenderExpert entity);

    int update(FeTenderExpert entity);

    int deleteByIds(Collection<Long> ids);
}