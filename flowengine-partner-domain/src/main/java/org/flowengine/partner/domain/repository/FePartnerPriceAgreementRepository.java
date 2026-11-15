package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;

import java.util.Collection;

/**
 * 价格协议仓储端口（契约 02 §2.1 通用资源 priceAgreement，独立 owner 档）。
 */
public interface FePartnerPriceAgreementRepository {

    PageResult<FePartnerPriceAgreement> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                             String material, String supplier, String sort, String orderDirection);

    FePartnerPriceAgreement selectById(Long id);

    Long insert(FePartnerPriceAgreement entity);

    int update(FePartnerPriceAgreement entity);

    int deleteByIds(Collection<Long> ids);
}