package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIntegrationConfig;
import org.flowengine.asset.domain.model.query.IntegrationConfigQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetIntegrationConfigRepository {

    AssetIntegrationConfig save(AssetIntegrationConfig entity);

    Optional<AssetIntegrationConfig> findById(String tenantId, Long id);

    Optional<AssetIntegrationConfig> findByConfigCode(String tenantId, String configCode);

    PageResult<AssetIntegrationConfig> selectPage(String tenantId, int pageNum, int pageSize, IntegrationConfigQuery query);
}
