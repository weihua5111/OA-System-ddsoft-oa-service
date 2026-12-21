package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetDepreciation;
import org.flowengine.asset.domain.model.query.DepreciationQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetDepreciationRepository {

    AssetDepreciation save(AssetDepreciation entity);

    Optional<AssetDepreciation> findById(String tenantId, Long id);

    List<AssetDepreciation> findByPeriod(String tenantId, String period);

    List<AssetDepreciation> findByAssetId(String tenantId, Long assetId);

    Optional<AssetDepreciation> findByPeriodAndAssetId(String tenantId, String period, Long assetId);

    PageResult<AssetDepreciation> selectPage(String tenantId, int pageNum, int pageSize, DepreciationQuery query);
}
