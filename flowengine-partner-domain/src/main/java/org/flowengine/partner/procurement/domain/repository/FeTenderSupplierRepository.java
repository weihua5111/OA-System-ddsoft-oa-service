package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderSupplierQuery;

import java.util.Collection;
import java.util.List;

/**
 * 投标供应商仓储端口（契约 06 卷 §6.5）。20261117-chenweihua：selectAll 供黑名单数/供应商集中度指标。
 */
public interface FeTenderSupplierRepository {

    FeTenderSupplier selectById(Long id);

    PageResult<FeTenderSupplier> selectPage(int pageNum, int pageSize, FeTenderSupplierQuery query);

    List<FeTenderSupplier> selectAll();

    List<FeTenderSupplier> selectByIds(Collection<Long> ids);

    int insert(FeTenderSupplier entity);

    int update(FeTenderSupplier entity);

    int deleteByIds(Collection<Long> ids);
}