package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetApiCallLog;
import org.flowengine.asset.domain.model.query.ApiCallLogQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetApiCallLogRepository {

    AssetApiCallLog save(AssetApiCallLog entity);

    Optional<AssetApiCallLog> findById(String tenantId, Long id);

    List<AssetApiCallLog> findByAccessKey(String tenantId, String accessKey);

    PageResult<AssetApiCallLog> selectPage(String tenantId, int pageNum, int pageSize, ApiCallLogQuery query);
}
