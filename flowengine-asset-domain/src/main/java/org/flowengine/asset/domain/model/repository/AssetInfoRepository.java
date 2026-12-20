package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.query.AssetInfoQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInfoRepository {

    AssetInfo save(AssetInfo info);

    Optional<AssetInfo> findById(Long id);

    PageResult<AssetInfo> selectPage(String tenantId, int pageNum, int pageSize, AssetInfoQuery query);

    List<AssetInfo> findByIds(String tenantId, List<Long> ids);

    long countByLocationIds(String tenantId, List<Long> locationIds);

    List<AssetInfo> findForExport(String tenantId, AssetInfoQuery query, int limit);
}
