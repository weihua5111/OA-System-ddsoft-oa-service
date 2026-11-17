package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.PartnerScorecardTrend;
import org.flowengine.partner.domain.enums.PartnerScorecardDimensionEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 记分卡派生口径（契约 05 卷 §5.3：等级阈值由后端算，前端不自行判定）。
 * 20261116-chenweihua：阈值与 demo/performance.ts 完全同套——
 * 默认权重 质量.25/交付.25/成本.2/服务.15/合规.15；等级 A≥90 B≥80 C≥70 D≥60 E≥0；
 * 加权总分保留 1 位小数；环比 |delta|≤1 视为持平（TREND_FLAT_DELTA）。
 *
 * <p>权重合计校验文案从契约（「权重合计必须等于 100%」），demo 带当前百分比的文案仅演示态。
 * 纯函数无状态，单测直接覆盖边界分值。
 */
public final class ScorecardCalc {

    /** 环比持平阈值：分差绝对值不超过 1 分视为持平 */
    public static final BigDecimal TREND_FLAT_DELTA = BigDecimal.ONE;

    /** 等级阈值表（声明序即判定序，与 demo GRADE_THRESHOLDS 一致） */
    private static final String[][] GRADE_THRESHOLDS = {
            {"A", "90", "A 优秀"},
            {"B", "80", "B 良好"},
            {"C", "70", "C 合格"},
            {"D", "60", "D 待改进"},
            {"E", "0", "E 不合格"}
    };

    private ScorecardCalc() {
    }

    /** 默认五维权重（合计 1；返回可变副本） */
    public static Map<String, BigDecimal> defaultWeights() {
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        weights.put("quality", new BigDecimal("0.25"));
        weights.put("delivery", new BigDecimal("0.25"));
        weights.put("cost", new BigDecimal("0.2"));
        weights.put("service", new BigDecimal("0.15"));
        weights.put("compliance", new BigDecimal("0.15"));
        return weights;
    }

    /** 五维零分（新建未评分；返回可变副本） */
    public static Map<String, BigDecimal> zeroScores() {
        Map<String, BigDecimal> scores = new LinkedHashMap<>();
        for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
            scores.put(dim.getCode(), BigDecimal.ZERO);
        }
        return scores;
    }

    /** 权重合计（缺失维度按 0，保留 4 位小数） */
    public static BigDecimal weightSum(Map<String, BigDecimal> weights) {
        BigDecimal sum = BigDecimal.ZERO;
        for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
            sum = sum.add(valueOf(weights, dim.getCode()));
        }
        return sum.setScale(4, RoundingMode.HALF_UP);
    }

    /** 权重校验：合计必须为 100%（契约文案）；合法返回 null */
    public static String validateWeights(Map<String, BigDecimal> weights) {
        if (weightSum(weights).compareTo(BigDecimal.ONE) != 0) {
            return "权重合计必须等于 100%";
        }
        return null;
    }

    /** 加权总分 = Σ(维度分 × 权重)，保留 1 位小数 */
    public static BigDecimal weightedTotal(Map<String, BigDecimal> scores, Map<String, BigDecimal> weights) {
        BigDecimal sum = BigDecimal.ZERO;
        for (PartnerScorecardDimensionEnum dim : PartnerScorecardDimensionEnum.values()) {
            sum = sum.add(valueOf(scores, dim.getCode()).multiply(valueOf(weights, dim.getCode())));
        }
        return sum.setScale(1, RoundingMode.HALF_UP);
    }

    /** 加权总分 → 绩效等级（阈值表唯一来源）；null 按 0 分判 E */
    public static String gradeOf(BigDecimal total) {
        BigDecimal value = total == null ? BigDecimal.ZERO : total;
        for (String[] row : GRADE_THRESHOLDS) {
            if (value.compareTo(new BigDecimal(row[1])) >= 0) {
                return row[0];
            }
        }
        return "E";
    }

    /** 等级中文文案（发布成功 toast 用）；未知等级原样返回 */
    public static String gradeLabel(String grade) {
        for (String[] row : GRADE_THRESHOLDS) {
            if (row[0].equals(grade)) {
                return row[2];
            }
        }
        return grade;
    }

    /** 环比方向：分差绝对值不超过 TREND_FLAT_DELTA 视为持平 */
    public static PartnerScorecardTrend trendOf(BigDecimal current, BigDecimal previous) {
        BigDecimal cur = current == null ? BigDecimal.ZERO : current;
        BigDecimal prev = previous == null ? BigDecimal.ZERO : previous;
        BigDecimal delta = cur.subtract(prev).setScale(1, RoundingMode.HALF_UP);
        String direction;
        if (delta.compareTo(TREND_FLAT_DELTA) > 0) {
            direction = "up";
        } else if (delta.compareTo(TREND_FLAT_DELTA.negate()) < 0) {
            direction = "down";
        } else {
            direction = "flat";
        }
        return new PartnerScorecardTrend().setDelta(delta).setDirection(direction);
    }

    private static BigDecimal valueOf(Map<String, BigDecimal> map, String key) {
        if (map == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal value = map.get(key);
        return value == null ? BigDecimal.ZERO : value;
    }
}
