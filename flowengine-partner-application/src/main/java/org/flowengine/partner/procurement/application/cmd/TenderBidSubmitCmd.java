package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 递交投标入参（契约 06 卷 §6.5.2 POST /partner/procurement/bid/submit）。
 * 20261117-chenweihua：quoteAmount 报价万元；逾期递交先落 rejected 再报 code500。
 */
@Data
@Accessors(chain = true)
public class TenderBidSubmitCmd {
    private Long bidId;
    private String techFile;
    private String bizFile;
    private BigDecimal quoteAmount;
}