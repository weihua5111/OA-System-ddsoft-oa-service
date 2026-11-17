package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 撤回投标入参（契约 06 卷 §6.5.2 POST /partner/procurement/bid/withdraw）。
 * 20261117-chenweihua：bidId 投标主键；截止后不可撤回。
 */
@Data
@Accessors(chain = true)
public class TenderBidWithdrawCmd {
    private Long bidId;
}