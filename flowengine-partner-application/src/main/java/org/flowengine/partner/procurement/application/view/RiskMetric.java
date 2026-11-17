package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱风险指标（契约 06 卷 §6.7，附录 A RiskMetric）。
 * 20261117-chenweihua：conflictRate 回避命中 ÷ 参与抽取专家数；quoteDispersion 只统计 ≥2 家投标标段；
 * blockedActions 审计 result=blocked 计数；比率 4 位。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class RiskMetric {

    private Integer conflictHits = 0;
    private Integer expertTotal = 0;
    private BigDecimal conflictRate = BigDecimal.ZERO;
    private Integer deviationCount = 0;
    private Integer warnCount = 0;
    private BigDecimal quoteDispersion = BigDecimal.ZERO;
    private Integer blockedActions = 0;
    private Integer objectionCount = 0;
}