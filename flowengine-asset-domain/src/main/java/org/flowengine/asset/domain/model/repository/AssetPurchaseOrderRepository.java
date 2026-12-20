package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetPurchaseOrder;
import org.flowengine.asset.domain.model.query.PurchaseOrderQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetPurchaseOrderRepository {

    AssetPurchaseOrder save(AssetPurchaseOrder entity);

    Optional<AssetPurchaseOrder> findById(String tenantId, Long id);

    Optional<AssetPurchaseOrder> findByOrderNo(String tenantId, String orderNo);

    PageResult<AssetPurchaseOrder> selectPage(String tenantId, int pageNum, int pageSize, PurchaseOrderQuery query);
}
