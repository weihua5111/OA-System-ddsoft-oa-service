package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 采购订单通用桥接投影（契约附录 A.21，/partner/purchaseOrder 简化形）。
 *
 * <p>20261115-chenweihua：与专项完整形（FePartnerPurchaseOrder）共用 fe_partner_purchase_order 表。
 * supplier=供应商名，amount=订单总额（万元），status 映射到桥接枚举
 * （pending/confirmed/partial/completed/closed），deliveryDate=承诺交期，items=订单行数。
 */
@Data
@Accessors(chain = true)
public class PartnerPurchaseOrderBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String poNo;
    private String supplier;
    private BigDecimal amount;
    /** pending/confirmed/partial/completed/closed */
    private String status;
    private String orderDate;
    private String deliveryDate;
    /** 订单行数 */
    private Integer items;
}
