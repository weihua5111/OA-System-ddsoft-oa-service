package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimAlertEvent;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimAlertEventRepository {
    DcimAlertEvent save(DcimAlertEvent entity);

    java.util.Optional<DcimAlertEvent> findById(String tenantId, Long id);

    java.util.List<DcimAlertEvent> findAll(String tenantId);

    PageResult<DcimAlertEvent> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
