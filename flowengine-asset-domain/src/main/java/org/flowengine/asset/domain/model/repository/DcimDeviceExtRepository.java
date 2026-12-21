package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimDeviceExt;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimDeviceExtRepository {
    DcimDeviceExt save(DcimDeviceExt entity);

    java.util.Optional<DcimDeviceExt> findById(String tenantId, Long id);

    java.util.List<DcimDeviceExt> findAll(String tenantId);

    PageResult<DcimDeviceExt> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
