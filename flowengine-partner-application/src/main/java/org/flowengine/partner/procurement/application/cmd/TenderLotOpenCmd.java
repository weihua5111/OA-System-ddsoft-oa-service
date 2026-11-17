package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 开标入参（契约 06 卷 §6.5.2 POST /partner/procurement/lot/open）。
 * 20261117-chenweihua：lotId 标段；开标后预建空评标记录。
 */
@Data
@Accessors(chain = true)
public class TenderLotOpenCmd {
    private Long lotId;
}