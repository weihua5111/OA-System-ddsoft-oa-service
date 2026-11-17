package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.query.FeTenderRegistrationQuery;

import java.util.Collection;
import java.util.List;

/**
 * 报名仓储端口（契约 06 卷 §6.5/§6.6）。20261117-chenweihua：供应商工作台按 supplierId 过滤本人报名。
 */
public interface FeTenderRegistrationRepository {

    FeTenderRegistration selectById(Long id);

    PageResult<FeTenderRegistration> selectPage(int pageNum, int pageSize, FeTenderRegistrationQuery query);

    List<FeTenderRegistration> selectAll();

    List<FeTenderRegistration> selectByIds(Collection<Long> ids);

    List<FeTenderRegistration> selectByLotId(Long lotId);

    List<FeTenderRegistration> selectBySupplierId(Long supplierId);

    List<FeTenderRegistration> selectByLotIdAndSupplierId(Long lotId, Long supplierId);

    int insert(FeTenderRegistration entity);

    int update(FeTenderRegistration entity);

    int deleteByIds(Collection<Long> ids);
}