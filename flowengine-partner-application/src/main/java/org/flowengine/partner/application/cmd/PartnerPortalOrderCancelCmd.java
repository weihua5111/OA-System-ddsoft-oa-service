package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 门户订单取消入参（契约 05 卷 §5.6 POST /partner/portal/order/{id}/cancel）。
 * 20261116-chenweihua：取消原因必填（撤单要可追溯，demo cancelOrder reason.trim() 守卫）。
 */
@Data
public class PartnerPortalOrderCancelCmd {

    /** 取消原因（必填） */
    private String reason;
}