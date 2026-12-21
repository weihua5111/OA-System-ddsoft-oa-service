package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimDualControl;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimDualControlRepository {
    DcimDualControl save(DcimDualControl entity);

    java.util.Optional<DcimDualControl> findById(String tenantId, Long id);

    java.util.List<DcimDualControl> findAll(String tenantId);

    PageResult<DcimDualControl> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
