package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetBillItem;

import java.util.List;

public interface AssetBillItemRepository {

    AssetBillItem save(AssetBillItem item);

    List<AssetBillItem> findByBillId(String tenantId, Long billId);

    List<AssetBillItem> findByAssetId(String tenantId, Long assetId);
}
