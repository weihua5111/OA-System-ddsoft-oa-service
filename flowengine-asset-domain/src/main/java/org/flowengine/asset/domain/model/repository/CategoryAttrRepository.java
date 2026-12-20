package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.CategoryAttr;

import java.util.List;
import java.util.Optional;

public interface CategoryAttrRepository {

    CategoryAttr save(CategoryAttr attr);

    Optional<CategoryAttr> findById(Long id);

    List<CategoryAttr> findByCategoryId(String tenantId, Long categoryId);

    List<CategoryAttr> findByIds(String tenantId, List<Long> ids);

    void logicalDeleteById(Long id);
}
