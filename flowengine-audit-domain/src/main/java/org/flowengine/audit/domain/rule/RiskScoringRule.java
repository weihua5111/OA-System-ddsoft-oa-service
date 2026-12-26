package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.RiskLevel;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 风险评估打分规则：5×5 矩阵，固有/剩余风险分值 = 可能性 × 影响，等级按分值区间映射。
 * 唯一口径来源：应用层、前端演示层、SQL 排序/统计都不得再各写一套阈值。
 */
public final class RiskScoringRule {

    public static final int SCALE_MIN = 1;

    public static final int SCALE_MAX = 5;

    public static final int CRITICAL_MIN = 20;

    public static final int HIGH_MIN = 12;

    public static final int MEDIUM_MIN = 6;

    private RiskScoringRule() {
    }

    public static int score(Integer likelihood, Integer impact) {
        checkScale("可能性", likelihood);
        checkScale("影响程度", impact);
        return likelihood * impact;
    }

    public static RiskLevel level(int score) {
        if (score >= CRITICAL_MIN) {
            return RiskLevel.CRITICAL;
        }
        if (score >= HIGH_MIN) {
            return RiskLevel.HIGH;
        }
        if (score >= MEDIUM_MIN) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }

    public static String levelCode(Integer likelihood, Integer impact) {
        return level(score(likelihood, impact)).getCode();
    }

    public static void checkScale(String field, Integer value) {
        if (value == null || value < SCALE_MIN || value > SCALE_MAX) {
            throw new ServiceException("AUD-RISK-400 " + field + "必须为 " + SCALE_MIN + "~" + SCALE_MAX + " 的整数", 400);
        }
    }
}