package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 评审打分入参（契约 06 卷 §6.5.2 POST /partner/procurement/evaluation/score）。
 * 20261117-chenweihua：expertId/bidId 评委与投标；四项分数按权重算总分；按 expertId+bidId 覆盖 upsert。
 */
@Data
@Accessors(chain = true)
public class TenderEvaluationScoreCmd {
    private Long evaluationId;
    private Long expertId;
    private Long bidId;
    private BigDecimal price;
    private BigDecimal tech;
    private BigDecimal commercial;
    private BigDecimal delivery;
}