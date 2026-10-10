package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.ScoreLevelEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 20261010-chenweihua
 * 评分引擎（纯静态，不依赖 Spring / 数据库）。
 *
 * <p><b>依赖</b>：KrDirectionEnum、ScoreLevelEnum
 * <b>被依赖</b>：ScoreApplicationService（周期末结算）、统计看板的达成分布
 * <b>约束</b>：
 * <ol>
 *   <li><b>0 基线守卫是本类的存在理由</b>。方案 §4 M6 要求：基线未填或分母为 0 时
 *       返回 {@code null}（= 不可评分），而不是 0。返回 0 会被当成「达成度 0 分」
 *       落进评分表，从此再也分不清「他真的没做到」和「他根本没填基线」。</li>
 *   <li><b>分数区间恒为 [0,1]</b>。超额完成不给超分 —— 一旦允许 1.2，
 *       加权汇总会掩盖其他 KR 的严重欠账（一个 120% 能拉平两个 60%）。</li>
 *   <li>本引擎<b>不读任何任务/项目进度</b>。方案 §2 核心红线：
 *       任务完成 ≠ KR 达成，评分只认 KR 自己的三值。</li>
 * </ol>
 */
public final class ScoringEngine {

    /** 达标线：≥0.7 计入 excellent（方案 §4 M6 三档定稿） */
    private static final BigDecimal LEVEL_EXCELLENT = new BigDecimal("0.7");
    /** 基本达标线：≥0.4 计入 good，低于此值为 poor */
    private static final BigDecimal LEVEL_GOOD = new BigDecimal("0.4");
    /** 分数保留位数：4 位足够区分千分位达成度，再多只是噪声 */
    private static final int SCORE_SCALE = 4;

    private ScoringEngine() {
    }

    /**
     * 计算 KR 建议分。
     *
     * <p>公式与进度同源，但<b>不封顶到整数百分比</b>——评分需要精度。
     *
     * @param start     基线值
     * @param target    目标值
     * @param current   当前值
     * @param direction 方向
     * @return 0-1 的建议分；三值缺失或分母为 0 时返回 null（不可评分）
     */
    public static BigDecimal calcScore(BigDecimal start, BigDecimal target, BigDecimal current,
                                       KrDirectionEnum direction) {
        if (start == null || target == null || current == null) {
            return null;
        }
        BigDecimal numerator = current.subtract(start);
        BigDecimal denominator = target.subtract(start);
        if (direction == KrDirectionEnum.DECREASE) {
            numerator = numerator.negate();
            denominator = denominator.negate();
        }
        // 0 基线守卫：分母为 0 时不可评分。返回 null 而非 0，
        // 让上游能区分「没做到」与「没填基线」两种完全不同的处境
        if (denominator.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        BigDecimal score = numerator.divide(denominator, SCORE_SCALE + 2, RoundingMode.HALF_UP)
                .setScale(SCORE_SCALE, RoundingMode.HALF_UP);
        return clamp01(score);
    }

    /**
     * 分数 → 档位。
     *
     * @param score 0-1 分数，可为 null
     * @return excellent / good / poor；分数为 null 时返回 null（不臆造档位）
     */
    public static String levelOf(BigDecimal score) {
        if (score == null) {
            return null;
        }
        if (score.compareTo(LEVEL_EXCELLENT) >= 0) {
            return ScoreLevelEnum.EXCELLENT.getCode();
        }
        if (score.compareTo(LEVEL_GOOD) >= 0) {
            return ScoreLevelEnum.GOOD.getCode();
        }
        return ScoreLevelEnum.POOR.getCode();
    }

    /**
     * 按权重汇总多条 KR 分数（目标级得分）。
     *
     * <p>权重全为 0 时退化为等权平均而非直接除零：权重未配置是很常见的中间状态
     * （先建 KR 后调权重），此时给一个合理的平均分远好于让整个评分表算不出来。
     *
     * @param scores  各 KR 分数，允许含 null（未评分项被跳过）
     * @param weights 对应权重
     * @return 0-1 汇总分；无有效分数时返回 null
     */
    public static BigDecimal weightedTotal(BigDecimal[] scores, BigDecimal[] weights) {
        if (scores == null || scores.length == 0) {
            return null;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        int validCount = 0;
        for (int i = 0; i < scores.length; i++) {
            BigDecimal score = scores[i];
            if (score == null) {
                continue;
            }
            BigDecimal weight = (weights != null && i < weights.length && weights[i] != null)
                    ? weights[i] : BigDecimal.ZERO;
            weightedSum = weightedSum.add(score.multiply(weight));
            weightSum = weightSum.add(weight);
            validCount++;
        }
        if (validCount == 0) {
            return null;
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            // 权重全 0：退化为等权平均
            BigDecimal plainSum = BigDecimal.ZERO;
            for (BigDecimal score : scores) {
                if (score != null) {
                    plainSum = plainSum.add(score);
                }
            }
            return clamp01(plainSum.divide(BigDecimal.valueOf(validCount), SCORE_SCALE, RoundingMode.HALF_UP));
        }
        return clamp01(weightedSum.divide(weightSum, SCORE_SCALE, RoundingMode.HALF_UP));
    }

    /** 夹到 [0,1]：超额不给超分，倒挂不给负分 */
    private static BigDecimal clamp01(BigDecimal value) {
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(SCORE_SCALE, RoundingMode.HALF_UP);
        }
        if (value.compareTo(BigDecimal.ONE) > 0) {
            return BigDecimal.ONE.setScale(SCORE_SCALE, RoundingMode.HALF_UP);
        }
        return value;
    }
}
