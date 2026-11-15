package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;

import java.util.Collection;
import java.util.List;

/**
 * 付款申请仓储端口（契约 02 §2.4，owner/dept 随发票继承）。
 */
public interface FePartnerPaymentPlanRepository {

    PageResult<FePartnerPaymentPlan> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          Long invoiceId, Long partnerId, String status, String method,
                                          String sort, String orderDirection);

    FePartnerPaymentPlan selectById(Long id);

    /** 某发票的全部有效付款申请（在途校验/付款计划用） */
    List<FePartnerPaymentPlan> selectByInvoiceId(Long invoiceId);

    /** 范围内全部有效付款申请（指标口径用，owner/dept 收敛后） */
    List<FePartnerPaymentPlan> selectByScope(Long ownerId, Long deptId);

    Long insert(FePartnerPaymentPlan payment);

    int update(FePartnerPaymentPlan payment);

    int deleteByIds(Collection<Long> ids);

    /** 逻辑删除某发票的全部付款申请（删除发票时级联） */
    int deleteByInvoiceId(Long invoiceId);
}