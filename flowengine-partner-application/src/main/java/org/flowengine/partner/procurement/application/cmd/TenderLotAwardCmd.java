package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 定标入参（契约 06 卷 §6.5.2 POST /partner/procurement/lot/award）。
 * 20261117-chenweihua：winnerId 中标供应商、amount 中标金额万元；须已有评标报告。
 */
@Data
@Accessors(chain = true)
public class TenderLotAwardCmd {
    private Long lotId;
    private Long winnerId;
    private BigDecimal amount;
}