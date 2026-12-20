package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetPurchaseOrderItem;
import org.flowengine.asset.domain.model.query.PurchaseOrderItemQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetPurchaseOrderItemRepository {

    AssetPurchaseOrderItem save(AssetPurchaseOrderItem entity);

    Optional<AssetPurchaseOrderItem> findById(String tenantId, Long id);

    List<AssetPurchaseOrderItem> findByOrderId(String tenantId, Long orderId);

    PageResult<AssetPurchaseOrderItem> selectPage(String tenantId, int pageNum, int pageSize, PurchaseOrderItemQuery query);
}
