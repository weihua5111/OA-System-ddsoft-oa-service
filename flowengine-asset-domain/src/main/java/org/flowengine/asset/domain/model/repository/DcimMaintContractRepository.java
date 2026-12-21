package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimMaintContract;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimMaintContractRepository {
    DcimMaintContract save(DcimMaintContract entity);

    java.util.Optional<DcimMaintContract> findById(String tenantId, Long id);

    java.util.List<DcimMaintContract> findAll(String tenantId);

    PageResult<DcimMaintContract> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
