package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetMfgPmPlan;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.MfgPmQuery;

import java.util.List;
import java.util.Optional;

public interface AssetMfgPmPlanRepository {

    AssetMfgPmPlan save(AssetMfgPmPlan entity);

    Optional<AssetMfgPmPlan> findById(String tenantId, Long id);

    PageResult<AssetMfgPmPlan> selectPage(String tenantId, int pageNum, int pageSize, MfgPmQuery query);
    java.util.Optional<AssetMfgPmPlan> findByPlanNo(String tenantId, String planNo);
}
