package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimEnergyMetric;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimEnergyMetricRepository {
    DcimEnergyMetric save(DcimEnergyMetric entity);

    java.util.Optional<DcimEnergyMetric> findById(String tenantId, Long id);

    java.util.List<DcimEnergyMetric> findAll(String tenantId);

    PageResult<DcimEnergyMetric> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
