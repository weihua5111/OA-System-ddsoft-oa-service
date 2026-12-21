package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimMonitorPoint;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimMonitorPointRepository {
    DcimMonitorPoint save(DcimMonitorPoint entity);

    java.util.Optional<DcimMonitorPoint> findById(String tenantId, Long id);

    java.util.List<DcimMonitorPoint> findAll(String tenantId);

    PageResult<DcimMonitorPoint> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
