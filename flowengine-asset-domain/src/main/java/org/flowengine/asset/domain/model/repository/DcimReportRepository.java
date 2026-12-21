package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimReport;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimReportRepository {
    DcimReport save(DcimReport entity);

    java.util.Optional<DcimReport> findById(String tenantId, Long id);

    java.util.List<DcimReport> findAll(String tenantId);

    PageResult<DcimReport> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
