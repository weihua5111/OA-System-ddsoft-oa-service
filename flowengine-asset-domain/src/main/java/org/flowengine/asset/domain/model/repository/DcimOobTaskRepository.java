package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimOobTask;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimOobTaskRepository {
    DcimOobTask save(DcimOobTask entity);

    java.util.Optional<DcimOobTask> findById(String tenantId, Long id);

    java.util.List<DcimOobTask> findAll(String tenantId);

    PageResult<DcimOobTask> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
