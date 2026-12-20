package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetDepreciationPeriod;
import org.flowengine.asset.domain.model.query.DepreciationPeriodQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetDepreciationPeriodRepository {

    AssetDepreciationPeriod save(AssetDepreciationPeriod entity);

    Optional<AssetDepreciationPeriod> findById(String tenantId, Long id);

    Optional<AssetDepreciationPeriod> findByPeriod(String tenantId, String period);

    PageResult<AssetDepreciationPeriod> selectPage(String tenantId, int pageNum, int pageSize, DepreciationPeriodQuery query);
}
