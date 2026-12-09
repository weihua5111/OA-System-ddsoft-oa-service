package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 门户订单平台发货入参（POST /partner/portal/order/{id}/ship）。
 * trackingNo 必填 —— 门户侧确认收货前要能查到物流单号，缺单号等于发货不可追溯。
 */
@Data
public class PartnerPortalOrderShipCmd {

    /** 物流单号（必填） */
    private String trackingNo;
}
