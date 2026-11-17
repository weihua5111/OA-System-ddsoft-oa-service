package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;

/**
 * 记分卡提交评分入参（契约 05 卷 §5.3 POST /partner/performance/scorecard/{id}/scoring）。
 *
 * <p>20261116-chenweihua：守卫序 状态允许评分 → 权重合计=100% → 每维得分 0-100；
 * 通过后置 reviewing，评分人取登录昵称（demo submitScoring 逐字）。</p>
 */
@Data
public class PartnerScorecardScoringCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 记分卡 id（路径传入，控制器回填） */
    private Long id;
    /** 本期五维得分（quality/delivery/cost/service/compliance → 0-100） */
    private Map<String, BigDecimal> scores;
    /** 五维权重（合计必须为 1） */
    private Map<String, BigDecimal> weights;
    /** 评分意见（可空） */
    private String opinion;
}
