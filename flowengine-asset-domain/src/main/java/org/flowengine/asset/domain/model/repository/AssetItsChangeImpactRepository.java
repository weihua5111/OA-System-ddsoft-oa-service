package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetItsChangeImpact;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.ItsChangeQuery;

import java.util.List;
import java.util.Optional;

public interface AssetItsChangeImpactRepository {

    AssetItsChangeImpact save(AssetItsChangeImpact entity);

    Optional<AssetItsChangeImpact> findById(String tenantId, Long id);

    PageResult<AssetItsChangeImpact> selectPage(String tenantId, int pageNum, int pageSize, ItsChangeQuery query);
    java.util.List<AssetItsChangeImpact> findByAssetId(String tenantId, Long assetId);
}
