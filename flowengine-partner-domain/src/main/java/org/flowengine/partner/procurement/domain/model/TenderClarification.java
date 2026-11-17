package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 投标澄清往来（契约 06 卷附录 A SupplierBidView.clarifications 元素）。
 * 20261117-chenweihua：round 轮次、question 提问、answer 答复（可空）、at 时间、deadline 答复截止（可空）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class TenderClarification {

    private Integer round;
    private String question;
    private String answer;
    private String at;
    private String deadline;
}