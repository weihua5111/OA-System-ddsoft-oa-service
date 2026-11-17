package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 公示归档入参（契约 06 卷 §6.5.2 POST /partner/procurement/award/archive）。
 * 20261117-chenweihua：awardId 定标主键；存在未处理异议不能归档。
 */
@Data
@Accessors(chain = true)
public class TenderAwardArchiveCmd {
    private Long awardId;
}