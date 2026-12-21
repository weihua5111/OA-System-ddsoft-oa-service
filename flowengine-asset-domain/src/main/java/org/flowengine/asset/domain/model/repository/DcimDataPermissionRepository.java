package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimDataPermission;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimDataPermissionRepository {
    DcimDataPermission save(DcimDataPermission entity);

    java.util.Optional<DcimDataPermission> findById(String tenantId, Long id);

    java.util.List<DcimDataPermission> findAll(String tenantId);

    PageResult<DcimDataPermission> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
