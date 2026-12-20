package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetSpareTxn;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;

public interface AssetSpareTxnRepository {

    /** 只提供追加，刻意不暴露 update/delete，保证流水 Append-only。 */
    AssetSpareTxn save(AssetSpareTxn txn);

    PageResult<AssetSpareTxn> findPage(String tenantId, String partCode, int pageNum, int pageSize);

    List<AssetSpareTxn> findRecent(String tenantId, String partCode, int limit);
}
