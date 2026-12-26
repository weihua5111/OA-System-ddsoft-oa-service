package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.DeficiencyLevel;
import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;

/**
 * 缺陷三维定级规则（R-DEF-001）：金额档 ×3 + 性质 + 可能性，按分值映射等级。
 * 唯一口径来源：应用层、前端演示层、SQL 排序/统计都不得再各写一套阈值。
 *
 * 金额档：≤10 万 = 1；≤100 万 = 2；>100 万 = 3。
 * 分值区间：≥14 重大 / 9~13 重要 / <9 一般；性质、可能性取值 1~5。
 */
public final class DeficiencyGradingRule {

    public static final int SCALE_MIN = 1;

    public static final int SCALE_MAX = 5;

    public static final BigDecimal BAND1_MAX = new BigDecimal("100000");

    public static final BigDecimal BAND2_MAX = new BigDecimal("1000000");

    public static final int MAJOR_MIN = 14;

    public static final int IMPORTANT_MIN = 9;

    private DeficiencyGradingRule() {
    }

    public static int amountBand(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        if (value.compareTo(BAND1_MAX) <= 0) {
            return 1;
        }
        if (value.compareTo(BAND2_MAX) <= 0) {
            return 2;
        }
        return 3;
    }

    public static DeficiencyGradeResult grade(BigDecimal impactAmount, Integer nature, Integer likelihood) {
        checkScale("性质", nature);
        checkScale("可能性", likelihood);
        BigDecimal amount = impactAmount == null ? BigDecimal.ZERO : impactAmount;
        int band = amountBand(amount);
        int amountScore = band * 3;
        int totalScore = amountScore + nature + likelihood;
        DeficiencyLevel level = levelOf(totalScore);
        return DeficiencyGradeResult.of(amount, band, amountScore, nature, likelihood, totalScore,
                level.getCode(), level.getLabel());
    }

    public static DeficiencyLevel levelOf(int totalScore) {
        if (totalScore >= MAJOR_MIN) {
            return DeficiencyLevel.MAJOR;
        }
        if (totalScore >= IMPORTANT_MIN) {
            return DeficiencyLevel.IMPORTANT;
        }
        return DeficiencyLevel.GENERAL;
    }

    public static void checkScale(String field, Integer value) {
        if (value == null || value < SCALE_MIN || value > SCALE_MAX) {
            throw new ServiceException("AUD-DEF-400 " + field + "必须为 " + SCALE_MIN + "~" + SCALE_MAX + " 的整数", 400);
        }
    }
}
