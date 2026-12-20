package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetGroup;
import org.flowengine.asset.domain.model.query.GroupQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.Optional;

public interface AssetGroupRepository {

    AssetGroup save(AssetGroup group);

    Optional<AssetGroup> findById(Long id);

    Optional<AssetGroup> findByGroupNo(String tenantId, String groupNo);

    PageResult<AssetGroup> selectPage(String tenantId, int pageNum, int pageSize, GroupQuery query);

    void logicalDeleteById(Long id);
}
