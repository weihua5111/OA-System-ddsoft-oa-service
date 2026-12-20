package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetMfgWoMetric;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.MfgWoMetricQuery;

import java.util.List;
import java.util.Optional;

public interface AssetMfgWoMetricRepository {

    AssetMfgWoMetric save(AssetMfgWoMetric entity);

    Optional<AssetMfgWoMetric> findById(String tenantId, Long id);

    PageResult<AssetMfgWoMetric> selectPage(String tenantId, int pageNum, int pageSize, MfgWoMetricQuery query);
    java.util.List<AssetMfgWoMetric> findByAssetBetween(String tenantId, Long assetId, java.time.LocalDateTime from, java.time.LocalDateTime to);
}
