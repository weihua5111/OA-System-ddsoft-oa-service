package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcPort;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.IdcPortQuery;

import java.util.List;
import java.util.Optional;

public interface AssetIdcPortRepository {

    AssetIdcPort save(AssetIdcPort entity);

    Optional<AssetIdcPort> findById(String tenantId, Long id);

    PageResult<AssetIdcPort> selectPage(String tenantId, int pageNum, int pageSize, IdcPortQuery query);
    java.util.List<AssetIdcPort> findByAssetId(String tenantId, Long assetId);
}
