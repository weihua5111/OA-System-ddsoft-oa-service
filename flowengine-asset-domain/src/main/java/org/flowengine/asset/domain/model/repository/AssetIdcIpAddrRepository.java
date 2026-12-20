package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcIpAddr;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.IdcIpAddrQuery;

import java.util.List;
import java.util.Optional;

public interface AssetIdcIpAddrRepository {

    AssetIdcIpAddr save(AssetIdcIpAddr entity);

    Optional<AssetIdcIpAddr> findById(String tenantId, Long id);

    PageResult<AssetIdcIpAddr> selectPage(String tenantId, int pageNum, int pageSize, IdcIpAddrQuery query);
    java.util.Optional<AssetIdcIpAddr> findByIp(String tenantId, Long subnetId, String ip);
    java.util.List<AssetIdcIpAddr> findBySubnetId(String tenantId, Long subnetId);
}
