package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 门户询价入参（契约 05 卷 §5.6 POST /partner/portal/inquiry）。
 * 20261116-chenweihua：partnerId 是当前门户伙伴（身份裁剪，准入须 qualified）；
 * sku 须目录内生效中产品，qty/targetPrice 须 > 0（targetPrice 元/件）。
 */
@Data
public class PartnerPortalInquiryCmd {

    /** 伙伴主档 id（当前门户伙伴） */
    private Long partnerId;

    /** 目录 SKU */
    private String sku;

    /** 询价数量（须 > 0） */
    private Integer qty;

    /** 目标价（元/件，须 > 0） */
    private BigDecimal targetPrice;

    /** 询价备注（缺省空） */
    private String note;
}