package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 评标打分（附录 EvalScore，fe_tender_evaluation.scores JSON 元素）。
 * 20261117-chenweihua：expertId/bidId(字符串雪花)/price/tech/commercial/delivery/total。
 * total = 加权和（保留 2 位）；按 expertId+bidId upsert。
 */
@Data
@Accessors(chain = true)
public class TenderEvalScore {
    private String expertId;
    private String bidId;
    private BigDecimal price;
    private BigDecimal tech;
    private BigDecimal commercial;
    private BigDecimal delivery;
    private BigDecimal total;
}