package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetApiKey;
import org.flowengine.asset.domain.model.query.ApiKeyQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetApiKeyRepository {

    AssetApiKey save(AssetApiKey entity);

    Optional<AssetApiKey> findById(String tenantId, Long id);

    Optional<AssetApiKey> findByAccessKey(String tenantId, String accessKey);

    PageResult<AssetApiKey> selectPage(String tenantId, int pageNum, int pageSize, ApiKeyQuery query);
}
