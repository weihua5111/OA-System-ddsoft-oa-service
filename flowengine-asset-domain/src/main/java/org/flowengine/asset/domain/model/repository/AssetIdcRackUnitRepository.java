package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcRackUnit;
import org.flowengine.domain.model.common.PageResult;


import java.util.List;
import java.util.Optional;

public interface AssetIdcRackUnitRepository {

    AssetIdcRackUnit save(AssetIdcRackUnit entity);

    Optional<AssetIdcRackUnit> findById(String tenantId, Long id);

    java.util.List<AssetIdcRackUnit> findByRackId(String tenantId, Long rackId);
}
