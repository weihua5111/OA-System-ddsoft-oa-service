package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInspectionItem;
import org.flowengine.asset.domain.model.query.InspectionItemQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInspectionItemRepository {

    AssetInspectionItem save(AssetInspectionItem entity);

    Optional<AssetInspectionItem> findById(String tenantId, Long id);

    List<AssetInspectionItem> findByPlanId(String tenantId, Long planId);

    PageResult<AssetInspectionItem> selectPage(String tenantId, int pageNum, int pageSize, InspectionItemQuery query);
}
