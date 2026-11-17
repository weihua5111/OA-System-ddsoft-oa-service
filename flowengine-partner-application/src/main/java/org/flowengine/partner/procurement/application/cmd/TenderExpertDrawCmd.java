package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 抽取专家入参（契约 06 卷 §6.5.2 POST /partner/procurement/expert/draw）。
 * 20261117-chenweihua：count 委员会人数（单数≥5）；seed 随机种子（缺省 20261115，可复现）。
 */
@Data
@Accessors(chain = true)
public class TenderExpertDrawCmd {
    private Long lotId;
    private Integer count;
    private Integer seed;
}