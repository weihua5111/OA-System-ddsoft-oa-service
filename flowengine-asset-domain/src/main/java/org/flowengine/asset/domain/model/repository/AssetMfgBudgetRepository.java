package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetMfgBudget;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.MfgBudgetQuery;

import java.util.List;
import java.util.Optional;

public interface AssetMfgBudgetRepository {

    AssetMfgBudget save(AssetMfgBudget entity);

    Optional<AssetMfgBudget> findById(String tenantId, Long id);

    PageResult<AssetMfgBudget> selectPage(String tenantId, int pageNum, int pageSize, MfgBudgetQuery query);
    java.util.Optional<AssetMfgBudget> findByCode(String tenantId, String budgetCode);
}
