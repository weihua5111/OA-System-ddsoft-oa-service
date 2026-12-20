package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInventoryTask;
import org.flowengine.asset.domain.model.query.InventoryTaskQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInventoryTaskRepository {

    AssetInventoryTask save(AssetInventoryTask entity);

    Optional<AssetInventoryTask> findById(String tenantId, Long id);

    Optional<AssetInventoryTask> findByTaskNo(String tenantId, String taskNo);

    List<AssetInventoryTask> findByPlanNo(String tenantId, String planNo);

    PageResult<AssetInventoryTask> selectPage(String tenantId, int pageNum, int pageSize, InventoryTaskQuery query);
}
