package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 付款申请列表查询条件（契约 02 卷 §2.4，owner/dept 随发票继承）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPaymentPlanQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 所属发票精确 */
    private Long invoiceId;
    /** 供应商伙伴精确 */
    private Long partnerId;
    /** 状态精确 */
    private String status;
    /** 付款方式精确 */
    private String method;

    /** 排序字段（白名单：appliedAt/amount/status） */
    private String sort;
    private String orderDirection;
}