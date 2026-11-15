package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * ASN 收货入参（契约 02 卷 §2.3 POST /partner/fulfillment/asn/receive）。
 */
@Data
public class PartnerAsnReceiveCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long asnId;
    /** 收货数量（必须 > 0 且不超过发运数量） */
    private BigDecimal receivedQty;
}
