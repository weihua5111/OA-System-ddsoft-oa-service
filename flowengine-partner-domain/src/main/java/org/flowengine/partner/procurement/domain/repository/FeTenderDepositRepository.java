package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.query.FeTenderDepositQuery;

import java.util.Collection;
import java.util.List;

/**
 * 保证金仓储端口（契约 06 卷 §6.5/§6.6）。20261117-chenweihua：经报名关联供应商；selectAll 供逾期未退指标。
 */
public interface FeTenderDepositRepository {

    FeTenderDeposit selectById(Long id);

    PageResult<FeTenderDeposit> selectPage(int pageNum, int pageSize, FeTenderDepositQuery query);

    List<FeTenderDeposit> selectAll();

    List<FeTenderDeposit> selectByIds(Collection<Long> ids);

    List<FeTenderDeposit> selectByRegistrationId(Long registrationId);

    List<FeTenderDeposit> selectByRegistrationIds(Collection<Long> registrationIds);

    int insert(FeTenderDeposit entity);

    int update(FeTenderDeposit entity);

    int deleteByIds(Collection<Long> ids);
}