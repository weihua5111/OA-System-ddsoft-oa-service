package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimVisitorBooking;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.domain.model.common.PageResult;

public interface DcimVisitorBookingRepository {
    DcimVisitorBooking save(DcimVisitorBooking entity);

    java.util.Optional<DcimVisitorBooking> findById(String tenantId, Long id);

    java.util.List<DcimVisitorBooking> findAll(String tenantId);

    PageResult<DcimVisitorBooking> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query);
}
