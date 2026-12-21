package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimChangeOrder;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimChangeOrderRepository {
    DcimChangeOrder save(DcimChangeOrder entity);

    java.util.Optional<DcimChangeOrder> findById(String tenantId, Long id);

    java.util.List<DcimChangeOrder> findAll(String tenantId);

    PageResult<DcimChangeOrder> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
