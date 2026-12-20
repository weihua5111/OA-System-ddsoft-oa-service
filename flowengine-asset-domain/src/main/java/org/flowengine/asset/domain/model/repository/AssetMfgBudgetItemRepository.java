package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetMfgBudgetItem;
import org.flowengine.domain.model.common.PageResult;


import java.util.List;
import java.util.Optional;

public interface AssetMfgBudgetItemRepository {

    AssetMfgBudgetItem save(AssetMfgBudgetItem entity);

    Optional<AssetMfgBudgetItem> findById(String tenantId, Long id);

    java.util.List<AssetMfgBudgetItem> findByBudgetId(String tenantId, Long budgetId);
}
