package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱流程指标（契约 06 卷 §6.7，附录 A ProcessMetrics）。
 * 20261117-chenweihua：avgEvalDays 用真实报告出具时间（evaluation.updateTime）− 投标截止（非演示近似）；
 * avgPublicityDays 无数据回退法定下限 3；比率 4 位。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class ProcessMetrics {

    private Integer registrationCount = 0;
    private Integer bidCount = 0;
    private BigDecimal bidParticipation = BigDecimal.ZERO;
    private Integer openedCount = 0;
    private Integer disqualifiedCount = 0;
    private BigDecimal discardRate = BigDecimal.ZERO;
    private Integer failedCount = 0;
    private BigDecimal failedRate = BigDecimal.ZERO;
    private Integer avgEvalDays = 0;
    private Integer avgPublicityDays = 0;
}