package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimLifecycleEvent;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimLifecycleEventRepository {
    DcimLifecycleEvent save(DcimLifecycleEvent entity);

    java.util.Optional<DcimLifecycleEvent> findById(String tenantId, Long id);

    PageResult<DcimLifecycleEvent> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
