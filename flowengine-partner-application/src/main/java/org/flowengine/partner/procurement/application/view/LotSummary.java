package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 标段摘要视图（契约 06 卷 §6.5.1 GET /partner/procurement/lot/{lotId}/summary）。
 * 20261117-chenweihua：evaluated=评标 reported；awarded=已有定标；savingAmount=限价−中标金额（无定标 0，负取 0）。
 */
@Data
@Accessors(chain = true)
public class LotSummary {
    private Integer registrationCount;
    private Integer bidCount;
    private Boolean evaluated;
    private Boolean awarded;
    private BigDecimal savingAmount;
}