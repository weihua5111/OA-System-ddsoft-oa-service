package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetMfgOeeRecord;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.MfgOeeQuery;

import java.util.List;
import java.util.Optional;

public interface AssetMfgOeeRecordRepository {

    AssetMfgOeeRecord save(AssetMfgOeeRecord entity);

    Optional<AssetMfgOeeRecord> findById(String tenantId, Long id);

    PageResult<AssetMfgOeeRecord> selectPage(String tenantId, int pageNum, int pageSize, MfgOeeQuery query);
    java.util.Optional<AssetMfgOeeRecord> findByAssetAndDate(String tenantId, Long assetId, java.time.LocalDate statDate);
    java.util.List<AssetMfgOeeRecord> findByAssetBetween(String tenantId, Long assetId, java.time.LocalDate from, java.time.LocalDate to);
}
