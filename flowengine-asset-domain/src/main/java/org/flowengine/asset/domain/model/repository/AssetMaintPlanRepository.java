package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetMaintPlan;
import org.flowengine.asset.domain.model.query.MaintPlanQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.Optional;

public interface AssetMaintPlanRepository {

    AssetMaintPlan save(AssetMaintPlan plan);

    Optional<AssetMaintPlan> findById(String tenantId, Long id);

    Optional<AssetMaintPlan> findByPlanNo(String tenantId, String planNo);

    PageResult<AssetMaintPlan> selectPage(String tenantId, int pageNum, int pageSize, MaintPlanQuery query);
}
