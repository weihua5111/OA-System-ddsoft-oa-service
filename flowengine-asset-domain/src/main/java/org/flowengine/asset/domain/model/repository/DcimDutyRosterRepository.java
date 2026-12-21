package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimDutyRoster;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimDutyRosterRepository {
    DcimDutyRoster save(DcimDutyRoster entity);

    java.util.Optional<DcimDutyRoster> findById(String tenantId, Long id);

    java.util.List<DcimDutyRoster> findAll(String tenantId);

    PageResult<DcimDutyRoster> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
