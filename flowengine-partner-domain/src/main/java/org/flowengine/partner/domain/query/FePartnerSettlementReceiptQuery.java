package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 结算收货单参考列表查询条件（契约 02 卷 §2.4，独立 owner 档）。
 */
@Data
@Accessors(chain = true)
public class FePartnerSettlementReceiptQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 收货单号模糊 */
    private String receiptNo;
    /** 所属采购订单号精确 */
    private String poNo;
    /** 供应商伙伴精确 */
    private Long partnerId;

    /** 排序字段（白名单：receiptNo/receiptDate/qty） */
    private String sort;
    private String orderDirection;
}