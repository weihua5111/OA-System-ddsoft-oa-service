package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;

import java.util.Collection;

/**
 * 结算采购订单参考仓储端口（契约 02 §2.4，三单匹配 PO 基准，独立 owner 档）。
 */
public interface FePartnerSettlementPoRepository {

    PageResult<FePartnerSettlementPo> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                           String poNo, Long partnerId, String sort, String orderDirection);

    FePartnerSettlementPo selectById(Long id);

    /** 按订单号取参考 PO（三单匹配/开票校验用） */
    FePartnerSettlementPo selectByPoNo(String poNo);

    int countByPoNo(String poNo);

    Long insert(FePartnerSettlementPo po);

    int update(FePartnerSettlementPo po);

    int deleteByIds(Collection<Long> ids);
}