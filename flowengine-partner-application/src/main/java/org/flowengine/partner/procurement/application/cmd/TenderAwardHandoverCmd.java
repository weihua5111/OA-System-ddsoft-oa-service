package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 定标移交入参（契约 06 卷 §6.5.2 POST /partner/procurement/award/handover-contract 与 handover-order）。
 * 20261117-chenweihua：lotId 标段；移交只回传草稿 id（HT-/PO-），不写既有合同/订单模块。
 */
@Data
@Accessors(chain = true)
public class TenderAwardHandoverCmd {
    private Long lotId;
}