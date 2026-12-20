package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcCable;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.IdcCableQuery;

import java.util.List;
import java.util.Optional;

public interface AssetIdcCableRepository {

    AssetIdcCable save(AssetIdcCable entity);

    Optional<AssetIdcCable> findById(String tenantId, Long id);

    PageResult<AssetIdcCable> selectPage(String tenantId, int pageNum, int pageSize, IdcCableQuery query);
    java.util.List<AssetIdcCable> findByPort(String tenantId, Long portId);
}
