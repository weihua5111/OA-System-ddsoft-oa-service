package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimDiscoveryDiff;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimDiscoveryDiffRepository {
    DcimDiscoveryDiff save(DcimDiscoveryDiff entity);

    java.util.Optional<DcimDiscoveryDiff> findById(String tenantId, Long id);

    java.util.List<DcimDiscoveryDiff> findAll(String tenantId);

    PageResult<DcimDiscoveryDiff> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
