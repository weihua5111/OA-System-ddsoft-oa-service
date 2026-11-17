package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderNews;
import org.flowengine.partner.procurement.domain.query.FeTenderNewsQuery;

import java.util.Collection;
import java.util.List;

/**
 * 门户资讯仓储端口（契约 06 卷 §6.8）。20261117-chenweihua：默认 publishAt 倒序。
 */
public interface FeTenderNewsRepository {

    FeTenderNews selectById(Long id);

    PageResult<FeTenderNews> selectPage(int pageNum, int pageSize, FeTenderNewsQuery query);

    List<FeTenderNews> selectAll();

    int insert(FeTenderNews entity);

    int update(FeTenderNews entity);

    int deleteByIds(Collection<Long> ids);
}