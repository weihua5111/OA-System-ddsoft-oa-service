package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.query.CategoryQuery;
import java.util.List;
import java.util.Optional;

public interface AssetCategoryRepository {

    AssetCategory save(AssetCategory category);

    Optional<AssetCategory> findById(Long id);

    List<AssetCategory> findAll(String tenantId, CategoryQuery query);

    List<AssetCategory> findByIds(String tenantId, List<Long> ids);

    int countChildren(String tenantId, Long parentId);

    long countAssets(String tenantId, List<Long> categoryIds);

    void logicalDeleteById(Long id);
}
