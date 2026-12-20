package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetBomItem;

import java.util.List;

public interface AssetBomItemRepository {

    AssetBomItem save(AssetBomItem item);

    List<AssetBomItem> findByBomId(String tenantId, Long bomId);

    void logicalDeleteByBomId(String tenantId, Long bomId);
}
