package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcRack;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.IdcRackQuery;

import java.util.List;
import java.util.Optional;

public interface AssetIdcRackRepository {

    AssetIdcRack save(AssetIdcRack entity);

    Optional<AssetIdcRack> findById(String tenantId, Long id);

    PageResult<AssetIdcRack> selectPage(String tenantId, int pageNum, int pageSize, IdcRackQuery query);
    java.util.Optional<AssetIdcRack> findByRackCode(String tenantId, String rackCode);
}
