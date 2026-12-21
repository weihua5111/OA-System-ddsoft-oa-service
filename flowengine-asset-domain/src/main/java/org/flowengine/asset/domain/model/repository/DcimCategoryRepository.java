package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimCategory;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimCategoryRepository {
    DcimCategory save(DcimCategory entity);

    java.util.Optional<DcimCategory> findById(String tenantId, Long id);

    java.util.List<DcimCategory> findAll(String tenantId);

    PageResult<DcimCategory> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
