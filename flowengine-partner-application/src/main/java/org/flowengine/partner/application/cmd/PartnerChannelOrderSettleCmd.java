package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 渠道订单结清入参（契约 03 卷 §3.2 POST /partner/authorization/order/settle）。
 * 20261116-chenweihua：结清即释放对应授权额度占用。
 */
@Data
public class PartnerChannelOrderSettleCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 渠道订单 id（必带） */
    private Long id;
}
