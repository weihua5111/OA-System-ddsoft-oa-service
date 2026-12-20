package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInspectionPlan;
import org.flowengine.asset.domain.model.query.InspectionPlanQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInspectionPlanRepository {

    AssetInspectionPlan save(AssetInspectionPlan entity);

    Optional<AssetInspectionPlan> findById(String tenantId, Long id);

    Optional<AssetInspectionPlan> findByPlanNo(String tenantId, String planNo);

    List<AssetInspectionPlan> findByStatus(String tenantId, String status);

    PageResult<AssetInspectionPlan> selectPage(String tenantId, int pageNum, int pageSize, InspectionPlanQuery query);
}
