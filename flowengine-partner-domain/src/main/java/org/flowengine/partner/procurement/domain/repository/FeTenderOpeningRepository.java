package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderOpeningQuery;

import java.util.Collection;
import java.util.List;

/**
 * 开标记录仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：selectAll 供废标率/已开标标段数指标。
 */
public interface FeTenderOpeningRepository {

    FeTenderOpening selectById(Long id);

    PageResult<FeTenderOpening> selectPage(int pageNum, int pageSize, FeTenderOpeningQuery query);

    List<FeTenderOpening> selectAll();

    List<FeTenderOpening> selectByIds(Collection<Long> ids);

    List<FeTenderOpening> selectByLotId(Long lotId);

    int insert(FeTenderOpening entity);

    int update(FeTenderOpening entity);

    int deleteByIds(Collection<Long> ids);
}