package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.query.FeTenderAwardQuery;

import java.util.Collection;
import java.util.List;

/**
 * 定标仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：每标段一条定标记录，selectByLotId 单条；selectAll 供成交/集中度指标。
 */
public interface FeTenderAwardRepository {

    FeTenderAward selectById(Long id);

    PageResult<FeTenderAward> selectPage(int pageNum, int pageSize, FeTenderAwardQuery query);

    List<FeTenderAward> selectAll();

    List<FeTenderAward> selectByIds(Collection<Long> ids);

    FeTenderAward selectByLotId(Long lotId);

    List<FeTenderAward> selectByLotIds(Collection<Long> lotIds);

    int insert(FeTenderAward entity);

    int update(FeTenderAward entity);

    int deleteByIds(Collection<Long> ids);
}