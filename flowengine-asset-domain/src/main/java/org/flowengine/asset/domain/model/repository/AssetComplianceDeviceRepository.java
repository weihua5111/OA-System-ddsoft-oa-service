package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetComplianceDevice;
import org.flowengine.asset.domain.model.query.ComplianceDeviceQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetComplianceDeviceRepository {

    AssetComplianceDevice save(AssetComplianceDevice entity);

    Optional<AssetComplianceDevice> findById(String tenantId, Long id);

    Optional<AssetComplianceDevice> findByDeviceNo(String tenantId, String deviceNo);

    List<AssetComplianceDevice> findDueBefore(String tenantId, java.time.LocalDate from, java.time.LocalDate to);

    PageResult<AssetComplianceDevice> selectPage(String tenantId, int pageNum, int pageSize, ComplianceDeviceQuery query);
}
