package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetStockIn;
import org.flowengine.asset.domain.model.entity.AssetStockInItem;
import org.flowengine.asset.domain.model.query.StockInQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetStockInRepository {

    AssetStockIn save(AssetStockIn stockIn);

    Optional<AssetStockIn> findById(String tenantId, Long id);

    Optional<AssetStockIn> findByStockInNo(String tenantId, String stockInNo);

    PageResult<AssetStockIn> selectPage(String tenantId, int pageNum, int pageSize, StockInQuery query);

    List<AssetStockInItem> findItems(String tenantId, Long stockInId);

    AssetStockInItem saveItem(AssetStockInItem item);
}
