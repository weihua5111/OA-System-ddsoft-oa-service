package org.flowengine.audit.domain.rule;

import java.math.BigDecimal;

/**
 * 三维定级计算结果（R-DEF-001）：金额档 + 性质 + 可能性组合证据 + 定级分 + 等级。
 * 字段保留组合证据，便于前端与对账接口回显「可由规则重算」。
 */
public record DeficiencyGradeResult(
        BigDecimal impactAmount,
        int amountBand,
        int amountScore,
        int nature,
        int likelihood,
        int totalScore,
        String levelCode,
        String levelLabel,
        String ruleCode) {

    public static DeficiencyGradeResult of(BigDecimal impactAmount, int amountBand, int amountScore,
                                            int nature, int likelihood, int totalScore,
                                            String levelCode, String levelLabel) {
        return new DeficiencyGradeResult(impactAmount, amountBand, amountScore, nature, likelihood,
                totalScore, levelCode, levelLabel, "R-DEF-001");
    }
}
