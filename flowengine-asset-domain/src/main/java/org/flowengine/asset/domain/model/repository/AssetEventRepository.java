package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetEvent;
import org.flowengine.asset.domain.model.query.EventQuery;
import org.flowengine.domain.model.common.PageResult;

/**
 * 事件流水端口。20261219-chenweihua：只暴露 save 与只读查询，Append-only 由接口形状保证。
 */
public interface AssetEventRepository {

    AssetEvent save(AssetEvent event);

    PageResult<AssetEvent> findPage(String tenantId, Long assetId, int pageNum, int pageSize, EventQuery query);
}
