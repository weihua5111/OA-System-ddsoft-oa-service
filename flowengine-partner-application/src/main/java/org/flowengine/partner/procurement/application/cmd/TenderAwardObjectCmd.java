package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 异议受理入参（契约 06 卷 §6.5.2 POST /partner/procurement/award/object）。
 * 20261117-chenweihua：awardId 定标主键；异议必须写明 reason。
 */
@Data
@Accessors(chain = true)
public class TenderAwardObjectCmd {
    private Long awardId;
    private String reason;
}