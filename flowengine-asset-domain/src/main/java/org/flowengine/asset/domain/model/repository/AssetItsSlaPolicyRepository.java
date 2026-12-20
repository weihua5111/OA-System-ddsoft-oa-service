package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetItsSlaPolicy;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.ItsSlaPolicyQuery;

import java.util.List;
import java.util.Optional;

public interface AssetItsSlaPolicyRepository {

    AssetItsSlaPolicy save(AssetItsSlaPolicy entity);

    Optional<AssetItsSlaPolicy> findById(String tenantId, Long id);

    PageResult<AssetItsSlaPolicy> selectPage(String tenantId, int pageNum, int pageSize, ItsSlaPolicyQuery query);
    java.util.Optional<AssetItsSlaPolicy> findByName(String tenantId, String policyName);
}
