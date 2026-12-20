package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.asset.domain.model.query.LocationQuery;

import java.util.List;
import java.util.Optional;

public interface AssetLocationRepository {

    AssetLocation save(AssetLocation location);

    Optional<AssetLocation> findById(Long id);

    List<AssetLocation> findAll(String tenantId, LocationQuery query);

    List<AssetLocation> findByIds(String tenantId, List<Long> ids);

    int countChildren(String tenantId, Long parentId);

    long countAssets(String tenantId, List<Long> locationIds);

    void logicalDeleteById(Long id);
}
