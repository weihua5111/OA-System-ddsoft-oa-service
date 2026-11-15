package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 发票列表查询条件（契约 02 卷 §2.4，独立 owner 档）。
 */
@Data
@Accessors(chain = true)
public class FePartnerInvoiceQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 发票号模糊 */
    private String invoiceNo;
    /** 供应商伙伴精确 */
    private Long partnerId;
    /** 关联采购订单号精确 */
    private String poNo;
    /** 状态精确 */
    private String status;

    /** 排序字段（白名单：invoiceNo/invoiceDate/qty/status） */
    private String sort;
    private String orderDirection;
}