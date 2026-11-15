package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 采购订单确认入参（契约 02 卷 §2.3 POST /partner/fulfillment/order/confirm）。
 * poId / orderId 二者皆可（契约 orderId / demo poId）。
 */
@Data
public class PartnerOrderConfirmCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long poId;
    private Long orderId;
}
