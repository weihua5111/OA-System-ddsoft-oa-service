package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 门户售后申请入参（POST /partner/portal/afterSales）。
 * partnerId 是当前门户伙伴（身份裁剪，准入须 qualified）；
 * orderId 须是本伙伴已发货 / 已收货且无未完结售后单的门户订单；
 * type 取 return / exchange / claim；reason 必填。
 * 退货 / 换货收 qty（须 > 0 且不超过订单数量），金额由后端按订单单价折算；
 * 索赔收 claimAmount（元，须 > 0），数量固定取订单数量。
 */
@Data
public class PartnerPortalAfterSalesCmd {

    /** 伙伴主档 id（当前门户伙伴） */
    private Long partnerId;

    /** 门户订单 id */
    private Long orderId;

    /** 售后类型：return 退货 / exchange 换货 / claim 索赔 */
    private String type;

    /** 退货 / 换货数量（须 > 0 且不超过订单数量；索赔忽略此字段） */
    private Integer qty;

    /** 索赔申报金额（元，须 > 0；仅索赔使用） */
    private BigDecimal claimAmount;

    /** 售后原因（必填，可追溯） */
    private String reason;
}
