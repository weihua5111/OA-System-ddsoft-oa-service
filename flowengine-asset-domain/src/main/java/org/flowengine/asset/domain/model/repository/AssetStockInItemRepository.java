package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetStockInItem;

import java.util.List;

public interface AssetStockInItemRepository {

    AssetStockInItem save(AssetStockInItem item);

    List<AssetStockInItem> findByStockInId(String tenantId, Long stockInId);
}
