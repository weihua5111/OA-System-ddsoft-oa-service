package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 新建记分卡入参（契约 05 卷 §5.3 POST /partner/performance/scorecard）。
 *
 * <p>20261116-chenweihua：守卫序 伙伴必选 → 伙伴存在于主档 → 周期必填；
 * 新建强制 status=scoring、默认权重、五维零分（demo createScorecard 逐字）。</p>
 */
@Data
public class PartnerScorecardCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 评估伙伴主档 id（必填，须存在于主档） */
    private Long partnerId;
    /** 评估周期（必填，如 2026-Q3） */
    private String period;
}
