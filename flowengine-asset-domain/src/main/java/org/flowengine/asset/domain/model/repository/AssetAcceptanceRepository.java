package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetAcceptance;
import org.flowengine.asset.domain.model.query.AcceptanceQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetAcceptanceRepository {

    AssetAcceptance save(AssetAcceptance entity);

    Optional<AssetAcceptance> findById(String tenantId, Long id);

    Optional<AssetAcceptance> findByAcceptanceNo(String tenantId, String acceptanceNo);

    List<AssetAcceptance> findByOrderId(String tenantId, Long orderId);

    PageResult<AssetAcceptance> selectPage(String tenantId, int pageNum, int pageSize, AcceptanceQuery query);
}
