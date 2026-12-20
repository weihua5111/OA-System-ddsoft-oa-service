package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.AssetInspectionRecord;
import org.flowengine.asset.domain.model.query.InspectionRecordQuery;
import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Optional;

public interface AssetInspectionRecordRepository {

    AssetInspectionRecord save(AssetInspectionRecord entity);

    Optional<AssetInspectionRecord> findById(String tenantId, Long id);

    List<AssetInspectionRecord> findByTaskId(String tenantId, Long taskId);

    List<AssetInspectionRecord> findByWorkOrderNo(String tenantId, String workOrderNo);

    PageResult<AssetInspectionRecord> selectPage(String tenantId, int pageNum, int pageSize, InspectionRecordQuery query);
}
