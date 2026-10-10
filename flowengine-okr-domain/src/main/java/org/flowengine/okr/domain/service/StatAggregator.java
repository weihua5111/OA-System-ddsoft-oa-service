package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.ScoreLevelEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261010-chenweihua
 * 统计聚合器（纯静态，不依赖 Spring / 数据库）。方案 §4 M8。
 *
 * <p><b>依赖</b>：ScoreLevelEnum、ConfidenceEnum、ScoringEngine
 * <b>被依赖</b>：StatApplicationService（统计看板）
 *
 * <p><b>存在的理由</b>：S4 的验收标准是「雷达图数值与库中数据逐项一致」。
 * 聚合逻辑一旦写进 Controller 或 Service 的私有方法里，这条验收就只能靠人肉比对。
 * 抽成纯静态类之后，「一致」可以被穷举单测钉住。
 *
 * <p><b>本类最重要的一条口径：无数据返回 {@code null}，绝不返回 0。</b>
 * 雷达图上某维度画在 0 点，读者看到的是「这个维度做得极差」；
 * 而真实含义往往是「这个维度还没有数据」。两者在视觉上完全一样、语义却相反，
 * 是统计看板里最容易造成误判的一类偏差。null 让前端可以画成虚线或缺角，
 * 把「不知道」如实呈现出来。
 *
 * <p>本类<b>不读任务/项目进度</b>：方案 §2 核心红线，任务完成 ≠ KR 达成。
 */
public final class StatAggregator {

    /** 统计结果统一保留 4 位，与 ScoringEngine 的 SCORE_SCALE 对齐，避免两处精度不同导致对不上 */
    private static final int SCALE = 4;

    /** 未评分样本的桶名。非 ScoreLevelEnum 成员，因为它不是「一个档位」而是「没有档位」 */
    public static final String BUCKET_UNSCORED = "unscored";

    /** 未填写信心度的桶名 */
    public static final String BUCKET_UNKNOWN = "unknown";

    private StatAggregator() {
    }

    /**
     * 加权平均，用于雷达图单一维度的取值。
     *
     * <p>与 {@link ScoringEngine#weightedTotal} 的区别：那个返回「总分」并会 clamp，
     * 这个返回「平均值」，且<b>权重全为 0 时退化等权</b>（权重未配置是常见中间状态）。
     *
     * @param values  各样本值，允许含 null（未评分的样本被跳过）
     * @param weights 对应权重，允许为 null 或元素为 null（按 0 处理）
     * @return 0-1 的平均值；<b>无任何有效值时返回 null</b>
     */
    public static BigDecimal weightedAverage(List<BigDecimal> values, List<BigDecimal> weights) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        BigDecimal plainSum = BigDecimal.ZERO;
        int validCount = 0;
        for (int i = 0; i < values.size(); i++) {
            BigDecimal value = values.get(i);
            if (value == null) {
                continue;
            }
            plainSum = plainSum.add(value);
            validCount++;
            BigDecimal weight = (weights != null && i < weights.size() && weights.get(i) != null)
                    ? weights.get(i) : BigDecimal.ZERO;
            weightedSum = weightedSum.add(value.multiply(weight));
            weightSum = weightSum.add(weight);
        }
        if (validCount == 0) {
            return null;
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            // 权重全为 0（含全部缺失）：退化为等权平均，而不是除零或返回 0
            return clamp01(plainSum.divide(BigDecimal.valueOf(validCount), SCALE, RoundingMode.HALF_UP));
        }
        return clamp01(weightedSum.divide(weightSum, SCALE, RoundingMode.HALF_UP));
    }

    /**
     * 达成分布：按 {@link ScoreLevelEnum} 三档计数，未评分单列。
     *
     * <p>空集合也返回<b>四个键齐全、值为 0</b> 的 Map —— 前端不必写判空分支，
     * 少一条分支就少一处可能画错的图。
     *
     * @param scores 各 KR 分数，允许含 null
     * @return 四个键（excellent / good / poor / unscored）齐全的计数 Map
     */
    public static Map<String, Integer> distribution(List<BigDecimal> scores) {
        Map<String, Integer> buckets = new LinkedHashMap<>();
        buckets.put(ScoreLevelEnum.EXCELLENT.getCode(), 0);
        buckets.put(ScoreLevelEnum.GOOD.getCode(), 0);
        buckets.put(ScoreLevelEnum.POOR.getCode(), 0);
        buckets.put(BUCKET_UNSCORED, 0);
        if (scores == null) {
            return buckets;
        }
        for (BigDecimal score : scores) {
            if (score == null) {
                buckets.merge(BUCKET_UNSCORED, 1, Integer::sum);
                continue;
            }
            buckets.merge(ScoringEngine.levelOf(score), 1, Integer::sum);
        }
        return buckets;
    }

    /**
     * 信心度分布（质量分析）。
     *
     * <p>非法值归入 unknown 而不抛异常：看板是只读视图，一个脏数据不该让整个页面白屏。
     *
     * @param confidences 各打卡记录的信心度 code，允许含 null
     * @return 四键齐全（on_track / at_risk / off_track / unknown）的计数 Map
     */
    public static Map<String, Integer> confidenceDistribution(List<String> confidences) {
        Map<String, Integer> buckets = new LinkedHashMap<>();
        for (ConfidenceEnum item : ConfidenceEnum.values()) {
            buckets.put(item.getCode(), 0);
        }
        buckets.put(BUCKET_UNKNOWN, 0);
        if (confidences == null) {
            return buckets;
        }
        for (String code : confidences) {
            String key = matchConfidence(code);
            buckets.merge(key, 1, Integer::sum);
        }
        return buckets;
    }

    /** 匹配信心度 code，非法值（含 null）归入 unknown */
    private static String matchConfidence(String code) {
        if (code == null) {
            return BUCKET_UNKNOWN;
        }
        for (ConfidenceEnum item : ConfidenceEnum.values()) {
            if (item.getCode().equals(code)) {
                return code;
            }
        }
        return BUCKET_UNKNOWN;
    }

    /**
     * 占比计算。
     *
     * @param part  分子
     * @param total 分母
     * @return part/total；<b>total &lt;= 0 时返回 null</b>（无数据，而不是 0）
     */
    public static BigDecimal ratio(int part, int total) {
        if (total <= 0) {
            return null;
        }
        return BigDecimal.valueOf(part)
                .divide(BigDecimal.valueOf(total), SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 按 key 累加，供 Service 层拼装分组统计。
     *
     * <p>key 为 null 直接忽略：产生 null 键会让后续 `map.get(null)` 与遍历都变得难以推理，
     * 而「没有归属」这个事实在调用方本来就有专门的分支处理。
     *
     * @param target 累加目标
     * @param key    键，null 时忽略
     * @param delta  增量，null 时忽略
     */
    public static void accumulate(Map<String, BigDecimal> target, String key, BigDecimal delta) {
        if (target == null || key == null || delta == null) {
            return;
        }
        target.merge(key, delta, BigDecimal::add);
    }

    /** 夹到 [0,1]：与 ScoringEngine 同口径，避免同一个数在两处被夹成不同值 */
    private static BigDecimal clamp01(BigDecimal value) {
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        }
        if (value.compareTo(BigDecimal.ONE) > 0) {
            return BigDecimal.ONE.setScale(SCALE, RoundingMode.HALF_UP);
        }
        return value;
    }
}
