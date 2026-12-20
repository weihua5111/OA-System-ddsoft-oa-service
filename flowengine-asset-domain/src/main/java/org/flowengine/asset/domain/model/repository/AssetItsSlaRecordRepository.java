package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetItsSlaRecord;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.ItsSlaRecordQuery;

import java.util.List;
import java.util.Optional;

public interface AssetItsSlaRecordRepository {

    AssetItsSlaRecord save(AssetItsSlaRecord entity);

    Optional<AssetItsSlaRecord> findById(String tenantId, Long id);

    PageResult<AssetItsSlaRecord> selectPage(String tenantId, int pageNum, int pageSize, ItsSlaRecordQuery query);
    java.util.List<AssetItsSlaRecord> findRunning(String tenantId);
}
