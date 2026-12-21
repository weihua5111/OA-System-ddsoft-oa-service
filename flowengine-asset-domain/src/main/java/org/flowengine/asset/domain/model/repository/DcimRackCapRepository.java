package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimRackCap;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimRackCapRepository {
    DcimRackCap save(DcimRackCap entity);

    java.util.Optional<DcimRackCap> findById(String tenantId, Long id);

    java.util.List<DcimRackCap> findAll(String tenantId);

    PageResult<DcimRackCap> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
