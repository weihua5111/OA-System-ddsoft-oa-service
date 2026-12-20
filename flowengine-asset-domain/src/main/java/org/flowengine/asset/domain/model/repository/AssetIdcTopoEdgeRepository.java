package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcTopoEdge;
import org.flowengine.domain.model.common.PageResult;


import java.util.List;
import java.util.Optional;

public interface AssetIdcTopoEdgeRepository {

    AssetIdcTopoEdge save(AssetIdcTopoEdge entity);

    Optional<AssetIdcTopoEdge> findById(String tenantId, Long id);

    java.util.List<AssetIdcTopoEdge> findAll(String tenantId);
}
