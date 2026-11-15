package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;

import java.util.Collection;

/**
 * 结算收货单参考仓储端口（契约 02 §2.4，三单匹配收货基准，独立 owner 档）。
 */
public interface FePartnerSettlementReceiptRepository {

    PageResult<FePartnerSettlementReceipt> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                String receiptNo, String poNo, Long partnerId,
                                                String sort, String orderDirection);

    FePartnerSettlementReceipt selectById(Long id);

    /** 按收货单号取参考收货单（三单匹配/开票校验用） */
    FePartnerSettlementReceipt selectByReceiptNo(String receiptNo);

    int countByReceiptNo(String receiptNo);

    Long insert(FePartnerSettlementReceipt receipt);

    int update(FePartnerSettlementReceipt receipt);

    int deleteByIds(Collection<Long> ids);
}