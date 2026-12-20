package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInspectCert;
import org.flowengine.asset.domain.model.query.InspectCertQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInspectCertRepository {

    AssetInspectCert save(AssetInspectCert entity);

    Optional<AssetInspectCert> findById(String tenantId, Long id);

    List<AssetInspectCert> findByDeviceId(String tenantId, Long deviceId);

    PageResult<AssetInspectCert> selectPage(String tenantId, int pageNum, int pageSize, InspectCertQuery query);
}
