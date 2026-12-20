package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcTopoNode;
import org.flowengine.domain.model.common.PageResult;


import java.util.List;
import java.util.Optional;

public interface AssetIdcTopoNodeRepository {

    AssetIdcTopoNode save(AssetIdcTopoNode entity);

    Optional<AssetIdcTopoNode> findById(String tenantId, Long id);

    java.util.List<AssetIdcTopoNode> findAll(String tenantId);
}
