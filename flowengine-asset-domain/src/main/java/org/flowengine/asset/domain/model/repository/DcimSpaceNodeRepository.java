package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimSpaceNode;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimSpaceNodeRepository {
    DcimSpaceNode save(DcimSpaceNode entity);

    java.util.Optional<DcimSpaceNode> findById(String tenantId, Long id);

    java.util.List<DcimSpaceNode> findAll(String tenantId);

    PageResult<DcimSpaceNode> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
