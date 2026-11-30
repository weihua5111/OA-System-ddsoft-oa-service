package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱效率与竞争（契约 06 卷 §6.7，附录 A EfficiencyMetrics）。
 * 节约率用限价 lot.cap（非预算）；savingAmount 负取 0；比率 0–1 保留 4 位、金额 2 位。
 *
 */
@Data
@Accessors(chain = true)
public class EfficiencyMetrics {

    private BigDecimal tenderCoverage = BigDecimal.ZERO;
    private BigDecimal savingRate = BigDecimal.ZERO;
    private BigDecimal savingAmount = BigDecimal.ZERO;
    private BigDecimal totalBudget = BigDecimal.ZERO;
    private BigDecimal awardAmount = BigDecimal.ZERO;
    private BigDecimal singleSourceRate = BigDecimal.ZERO;
}