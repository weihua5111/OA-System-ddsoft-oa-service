package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetBom;
import org.flowengine.asset.domain.model.entity.AssetBomItem;

import java.util.List;
import java.util.Optional;

public interface AssetBomRepository {

    AssetBom save(AssetBom bom);

    Optional<AssetBom> findById(String tenantId, Long id);

    List<AssetBom> findByAssetId(String tenantId, Long assetId);

    Optional<AssetBom> findLatest(String tenantId, Long assetId);

    List<AssetBomItem> findItems(String tenantId, Long bomId);

    AssetBomItem saveItem(AssetBomItem item);

    void logicalDeleteItems(String tenantId, Long bomId);

    void logicalDeleteById(String tenantId, Long bomId);
}
