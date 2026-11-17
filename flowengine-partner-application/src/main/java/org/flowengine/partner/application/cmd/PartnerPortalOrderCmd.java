package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 门户订单创建入参（契约 05 卷 §5.6 POST /partner/portal/order）。
 * 20261116-chenweihua：partnerId 是当前门户伙伴（身份裁剪，准入须 qualified）；
 * sku 须目录内生效中产品，qty 须 > 0；成交单价由后端取门户提货价 portalPriceOf（不收前端价）。
 */
@Data
public class PartnerPortalOrderCmd {

    /** 伙伴主档 id（当前门户伙伴） */
    private Long partnerId;

    /** 目录 SKU */
    private String sku;

    /** 下单数量（须 > 0） */
    private Integer qty;

    /** 订单备注（缺省空） */
    private String note;
}