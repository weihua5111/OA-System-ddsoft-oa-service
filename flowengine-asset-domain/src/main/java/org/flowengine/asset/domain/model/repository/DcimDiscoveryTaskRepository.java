package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimDiscoveryTask;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimDiscoveryTaskRepository {
    DcimDiscoveryTask save(DcimDiscoveryTask entity);

    java.util.Optional<DcimDiscoveryTask> findById(String tenantId, Long id);

    java.util.List<DcimDiscoveryTask> findAll(String tenantId);

    PageResult<DcimDiscoveryTask> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
