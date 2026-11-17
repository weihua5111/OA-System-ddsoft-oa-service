package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 保证金退还入参（契约 06 卷 §6.5.2 POST /partner/procurement/deposit/refund）。
 * 20261117-chenweihua：depositId 保证金主键；仅已核验可退。
 */
@Data
@Accessors(chain = true)
public class TenderDepositRefundCmd {
    private Long depositId;
}