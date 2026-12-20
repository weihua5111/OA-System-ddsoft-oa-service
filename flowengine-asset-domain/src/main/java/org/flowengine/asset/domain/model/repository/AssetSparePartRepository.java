package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetSparePart;
import org.flowengine.asset.domain.model.query.SparePartQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.Optional;

public interface AssetSparePartRepository {

    AssetSparePart save(AssetSparePart part);

    Optional<AssetSparePart> findById(String tenantId, Long id);

    Optional<AssetSparePart> findByPartCode(String tenantId, String partCode);

    PageResult<AssetSparePart> selectPage(String tenantId, int pageNum, int pageSize, SparePartQuery query);
}
