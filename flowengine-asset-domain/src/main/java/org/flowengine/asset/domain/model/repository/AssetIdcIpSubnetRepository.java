package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetIdcIpSubnet;
import org.flowengine.domain.model.common.PageResult;

import org.flowengine.asset.domain.model.query.IdcIpSubnetQuery;

import java.util.List;
import java.util.Optional;

public interface AssetIdcIpSubnetRepository {

    AssetIdcIpSubnet save(AssetIdcIpSubnet entity);

    Optional<AssetIdcIpSubnet> findById(String tenantId, Long id);

    PageResult<AssetIdcIpSubnet> selectPage(String tenantId, int pageNum, int pageSize, IdcIpSubnetQuery query);
    java.util.Optional<AssetIdcIpSubnet> findByCidr(String tenantId, String cidr);
}
