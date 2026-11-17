package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.query.FeTenderBidQuery;

import java.util.Collection;
import java.util.List;

/**
 * 投标仓储端口（契约 06 卷 §6.5/§6.6）。20261117-chenweihua：供应商工作台按 supplierId 过滤本人投标。
 */
public interface FeTenderBidRepository {

    FeTenderBid selectById(Long id);

    PageResult<FeTenderBid> selectPage(int pageNum, int pageSize, FeTenderBidQuery query);

    List<FeTenderBid> selectAll();

    List<FeTenderBid> selectByIds(Collection<Long> ids);

    List<FeTenderBid> selectByLotId(Long lotId);

    List<FeTenderBid> selectBySupplierId(Long supplierId);

    List<FeTenderBid> selectByRegistrationId(Long registrationId);

    List<FeTenderBid> selectByLotIdAndSupplierId(Long lotId, Long supplierId);

    int insert(FeTenderBid entity);

    int update(FeTenderBid entity);

    int deleteByIds(Collection<Long> ids);
}