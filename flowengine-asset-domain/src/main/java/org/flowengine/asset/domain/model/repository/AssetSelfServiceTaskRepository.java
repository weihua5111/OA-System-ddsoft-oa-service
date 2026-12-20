package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetSelfServiceTask;
import org.flowengine.asset.domain.model.query.SelfServiceTaskQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetSelfServiceTaskRepository {

    AssetSelfServiceTask save(AssetSelfServiceTask entity);

    Optional<AssetSelfServiceTask> findById(String tenantId, Long id);

    Optional<AssetSelfServiceTask> findByTaskNo(String tenantId, String taskNo);

    List<AssetSelfServiceTask> findByAssigneeIdAndStatus(String tenantId, Long assigneeId, String status);

    PageResult<AssetSelfServiceTask> selectPage(String tenantId, int pageNum, int pageSize, SelfServiceTaskQuery query);
}
