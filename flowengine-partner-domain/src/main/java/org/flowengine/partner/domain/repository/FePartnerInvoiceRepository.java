package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvoice;

import java.util.Collection;
import java.util.List;

/**
 * 发票仓储端口（契约 02 §2.4，独立 owner 档）。
 */
public interface FePartnerInvoiceRepository {

    PageResult<FePartnerInvoice> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                      String invoiceNo, Long partnerId, String poNo, String status,
                                      String sort, String orderDirection);

    FePartnerInvoice selectById(Long id);

    /** 发票号计数（重复发票号校验用） */
    int countByInvoiceNo(String invoiceNo);

    /** 范围内全部有效发票（指标口径用，owner/dept 收敛后） */
    List<FePartnerInvoice> selectByScope(Long ownerId, Long deptId);

    Long insert(FePartnerInvoice invoice);

    int update(FePartnerInvoice invoice);

    int deleteByIds(Collection<Long> ids);
}