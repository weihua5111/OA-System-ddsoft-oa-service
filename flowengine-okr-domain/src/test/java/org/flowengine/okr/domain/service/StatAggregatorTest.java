package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.ScoreLevelEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统计聚合器测试（方案 §4 M8「雷达图、达成分布、质量分析」）。
 *
 * <p>20261010-chenweihua：S4 的验收标准是「雷达图数值与库中数据<b>逐项一致</b>」——
 * 这句话只有把聚合逻辑放在纯静态、可穷举校验的地方才可能做到。
 * 若把聚合写在 Controller 里，验收就得靠人肉比对，那这条标准形同虚设。
 *
 * <p>三条容易出错的口径：
 * <ol>
 *   <li><b>无数据的维度返回 null 而不是 0</b>。雷达图上一个维度画在 0 点
 *       传达的是「这个维度做得极差」，而真实含义是「这个维度没数据」——
 *       两者在图上看起来一样，语义却相反；</li>
 *   <li><b>达成分布按 KR 数计数，不按目标数</b>。目标只有一个 KR 时两者相同，
 *       一个目标挂 5 个 KR 时分布形状完全不同；</li>
 *   <li><b>未评分不计入任何档位</b>，单列 unscored，不能塞进 poor。</li>
 * </ol>
 */
@Tag("dev")
@DisplayName("统计聚合器")
class StatAggregatorTest {

    @Nested
    @Tag("dev")
    @DisplayName("加权平均（雷达维度取值）")
    class WeightedAverage {

        @Test
        @Tag("dev")
        @DisplayName("按权重加权：(0.8×3 + 0.2×1) / 4 = 0.65")
        void shouldWeightedAverage() {
            BigDecimal avg = StatAggregator.weightedAverage(
                    List.of(new BigDecimal("0.8"), new BigDecimal("0.2")),
                    List.of(new BigDecimal("3"), new BigDecimal("1")));
            assertEquals(0, new BigDecimal("0.65").compareTo(avg), "实际：" + avg);
        }

        @Test
        @Tag("dev")
        @DisplayName("权重全 0 → 退化为等权平均，不除零崩溃")
        void shouldFallbackWhenAllWeightZero() {
            BigDecimal avg = StatAggregator.weightedAverage(
                    List.of(new BigDecimal("0.8"), new BigDecimal("0.2")),
                    List.of(BigDecimal.ZERO, BigDecimal.ZERO));
            assertEquals(0, new BigDecimal("0.5").compareTo(avg), "实际：" + avg);
        }

        @Test
        @Tag("dev")
        @DisplayName("权重缺失（null）→ 该条按 0 权重，不参与拉偏")
        void shouldTreatNullWeightAsZero() {
            BigDecimal avg = StatAggregator.weightedAverage(
                    List.of(new BigDecimal("0.9"), new BigDecimal("0.1")),
                    java.util.Arrays.asList(new BigDecimal("10"), null));
            // 0.9×10 / 10 = 0.9，null 权重那条不参与
            assertEquals(0, new BigDecimal("0.9").compareTo(avg), "实际：" + avg);
        }

        @Test
        @Tag("dev")
        @DisplayName("全部值缺失 → 返回 null（表示「无数据」，不是 0）")
        void shouldReturnNullWhenNoValue() {
            assertNull(StatAggregator.weightedAverage(List.of(), List.of()));
            assertNull(StatAggregator.weightedAverage(
                    java.util.Arrays.asList(null, null),
                    List.of(BigDecimal.ONE, BigDecimal.ONE)));
        }

        @Test
        @Tag("dev")
        @DisplayName("null 值被跳过，不当作 0 拉低平均")
        void shouldSkipNullValues() {
            BigDecimal avg = StatAggregator.weightedAverage(
                    java.util.Arrays.asList(new BigDecimal("0.8"), null),
                    List.of(BigDecimal.ONE, BigDecimal.ONE));
            assertEquals(0, new BigDecimal("0.8").compareTo(avg),
                    "null 应跳过，平均仍是 0.8，实际：" + avg);
        }

        @Test
        @Tag("dev")
        @DisplayName("结果恒在 [0,1]，异常输入不越界")
        void shouldClampToUnit() {
            assertEquals(0, BigDecimal.ONE.compareTo(StatAggregator.weightedAverage(
                    List.of(new BigDecimal("3.0")), List.of(BigDecimal.ONE))));
            assertEquals(0, BigDecimal.ZERO.compareTo(StatAggregator.weightedAverage(
                    List.of(new BigDecimal("-1.0")), List.of(BigDecimal.ONE))));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("达成分布")
    class Distribution {

        @Test
        @Tag("dev")
        @DisplayName("按档位计数，未评分单列")
        void shouldBucketByLevel() {
            // 用 Arrays.asList 而非 List.of：本用例要测 null 元素，而 List.of 不允许 null
            Map<String, Integer> dist = StatAggregator.distribution(java.util.Arrays.asList(
                    new BigDecimal("0.9"),   // excellent
                    new BigDecimal("0.75"),  // excellent
                    new BigDecimal("0.5"),   // good
                    new BigDecimal("0.2"),   // poor
                    null));                  // unscored

            assertEquals(2, dist.get(ScoreLevelEnum.EXCELLENT.getCode()));
            assertEquals(1, dist.get(ScoreLevelEnum.GOOD.getCode()));
            assertEquals(1, dist.get(ScoreLevelEnum.POOR.getCode()));
            assertEquals(1, dist.get("unscored"), "未评分必须单列，不能塞进 poor");
        }

        @Test
        @Tag("dev")
        @DisplayName("空集合 → 各档位均为 0，键存在（前端不需判空）")
        void shouldReturnZeroBucketsWhenEmpty() {
            Map<String, Integer> dist = StatAggregator.distribution(List.of());

            assertTrue(dist.containsKey(ScoreLevelEnum.EXCELLENT.getCode()));
            assertTrue(dist.containsKey(ScoreLevelEnum.GOOD.getCode()));
            assertTrue(dist.containsKey(ScoreLevelEnum.POOR.getCode()));
            assertTrue(dist.containsKey("unscored"));
            assertEquals(0, dist.values().stream().mapToInt(Integer::intValue).sum());
        }

        @Test
        @Tag("dev")
        @DisplayName("三档之和 + unscored = 总数（不丢样本）")
        void shouldNotLoseSamples() {
            List<BigDecimal> scores = java.util.Arrays.asList(
                    new BigDecimal("0.9"), null, new BigDecimal("0.4"), null, new BigDecimal("0.39"));
            Map<String, Integer> dist = StatAggregator.distribution(scores);

            int sum = dist.values().stream().mapToInt(Integer::intValue).sum();
            assertEquals(scores.size(), sum, "分桶总数必须等于样本数");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("信心度分布（质量分析）")
    class Confidence {

        @Test
        @Tag("dev")
        @DisplayName("按三档计数，未填写单列")
        void shouldCountByConfidence() {
            Map<String, Integer> dist = StatAggregator.confidenceDistribution(
                    java.util.Arrays.asList("on_track", "on_track", "at_risk", "off_track", null));

            assertEquals(2, dist.get("on_track"));
            assertEquals(1, dist.get("at_risk"));
            assertEquals(1, dist.get("off_track"));
            assertEquals(1, dist.get("unknown"), "未填写信心度应单列 unknown");
        }

        @Test
        @Tag("dev")
        @DisplayName("非法信心度值归入 unknown，不抛异常")
        void shouldTreatInvalidAsUnknown() {
            Map<String, Integer> dist = StatAggregator.confidenceDistribution(
                    List.of("garbage", "on_track"));
            assertEquals(1, dist.get("unknown"));
            assertEquals(1, dist.get("on_track"));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("健康度占比")
    class HealthRatio {

        @Test
        @Tag("dev")
        @DisplayName("健康率 = healthy / 总数，保留 4 位")
        void shouldComputeHealthyRatio() {
            BigDecimal ratio = StatAggregator.ratio(3, 4);
            assertEquals(0, new BigDecimal("0.75").compareTo(ratio), "实际：" + ratio);
        }

        @Test
        @Tag("dev")
        @DisplayName("总数为 0 → 返回 null（无数据），不是 0")
        void shouldReturnNullWhenTotalZero() {
            assertNull(StatAggregator.ratio(0, 0),
                    "0/0 表示「没有数据」，返回 0 会被读成「健康率极差」");
        }

        @Test
        @Tag("dev")
        @DisplayName("分母为负等异常输入 → null，不抛异常")
        void shouldReturnNullOnInvalidInput() {
            assertNull(StatAggregator.ratio(1, -1));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("Map 汇总工具")
    class MapSum {

        @Test
        @Tag("dev")
        @DisplayName("按 key 累加，null 值跳过")
        void shouldSumByKey() {
            Map<String, BigDecimal> acc = new LinkedHashMap<>();
            StatAggregator.accumulate(acc, "a", new BigDecimal("1"));
            StatAggregator.accumulate(acc, "a", new BigDecimal("2"));
            StatAggregator.accumulate(acc, "b", null);
            StatAggregator.accumulate(acc, "b", new BigDecimal("5"));

            assertEquals(0, new BigDecimal("3").compareTo(acc.get("a")));
            assertEquals(0, new BigDecimal("5").compareTo(acc.get("b")));
        }

        @Test
        @Tag("dev")
        @DisplayName("key 为 null 时直接忽略，不产生 null 键")
        void shouldIgnoreNullKey() {
            Map<String, BigDecimal> acc = new LinkedHashMap<>();
            StatAggregator.accumulate(acc, null, new BigDecimal("1"));
            assertTrue(acc.isEmpty());
        }
    }
}
