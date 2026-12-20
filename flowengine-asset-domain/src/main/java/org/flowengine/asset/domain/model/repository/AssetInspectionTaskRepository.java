package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInspectionTask;
import org.flowengine.asset.domain.model.query.InspectionTaskQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInspectionTaskRepository {

    AssetInspectionTask save(AssetInspectionTask entity);

    Optional<AssetInspectionTask> findById(String tenantId, Long id);

    Optional<AssetInspectionTask> findByTaskNo(String tenantId, String taskNo);

    List<AssetInspectionTask> findByPlanId(String tenantId, Long planId);

    List<AssetInspectionTask> findByAssigneeIdAndStatus(String tenantId, Long assigneeId, String status);

    PageResult<AssetInspectionTask> selectPage(String tenantId, int pageNum, int pageSize, InspectionTaskQuery query);
}
