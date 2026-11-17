package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 专家打分偏离（附录 ScoreDeviation，fe_tender_evaluation.deviations JSON 元素）。
 * 20261117-chenweihua：expertId/field(total)/deviation(3 位)/level(notice/warn)。
 * 偏离 = |个人总分 − 场均| ÷ 场均，>0.08 notice、>0.15 warn。
 */
@Data
@Accessors(chain = true)
public class TenderScoreDeviation {
    private String expertId;
    private String field;
    private BigDecimal deviation;
    private String level;
}