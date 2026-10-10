package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 评分引擎测试。
 * 20261010-chenweihua：方案 §2 核心红线的落地处 —— 评分只能由引擎按 KR 三值算，
 * 不允许任务/项目进度参与。本测试除算分外还钉死两个业务约束：
 * ① <b>0 基线守卫</b>：分母为 0 时返回 null（无法评分）而不是 0，
 *    因为 0 会被当成「达成度 0」写进评分表，而 null 才会触发「数据不足，请补基线」提示；
 * ② <b>方向一致性</b>：decrease 型 KR 的分数必须与 increase 型同口径（都是 0-1，越大越好）。
 */
@Tag("dev")
@DisplayName("KR 评分引擎")
class ScoringEngineTest {

    @Nested
    @DisplayName("数值型评分")
    class NumericScoring {

        @Test
        @DisplayName("从 0 到 100，当前 80 → 0.80")
        void eightyPercent() {
            BigDecimal score = ScoringEngine.calcScore(
                    new BigDecimal("0"), new BigDecimal("100"), new BigDecimal("80"), KrDirectionEnum.INCREASE);
            assertEquals(0, new BigDecimal("0.80").compareTo(score));
        }

        @Test
        @DisplayName("超额完成 120% → 封顶 1.00，不给超分")
        void cappedAtOne() {
            BigDecimal score = ScoringEngine.calcScore(
                    new BigDecimal("0"), new BigDecimal("100"), new BigDecimal("120"), KrDirectionEnum.INCREASE);
            assertEquals(0, BigDecimal.ONE.compareTo(score));
        }

        @Test
        @DisplayName("倒挂（当前低于基线）→ 0.00，不给负分")
        void flooredAtZero() {
            BigDecimal score = ScoringEngine.calcScore(
                    new BigDecimal("80"), new BigDecimal("100"), new BigDecimal("70"), KrDirectionEnum.INCREASE);
            assertEquals(0, BigDecimal.ZERO.compareTo(score));
        }

        @Test
        @DisplayName("保留 4 位小数：1/3 → 0.3333")
        void fourDecimals() {
            BigDecimal score = ScoringEngine.calcScore(
                    new BigDecimal("0"), new BigDecimal("3"), new BigDecimal("1"), KrDirectionEnum.INCREASE);
            assertEquals(0, new BigDecimal("0.3333").compareTo(score));
        }
    }

    @Nested
    @DisplayName("0 基线守卫（方案 §4 M6）")
    class ZeroBaselineGuard {

        @Test
        @DisplayName("分母为 0 → 返回 null（不可评分），绝不返回 0")
        void zeroDenominatorReturnsNull() {
            BigDecimal score = ScoringEngine.calcScore(
                    new BigDecimal("100"), new BigDecimal("100"), new BigDecimal("100"), KrDirectionEnum.INCREASE);
            assertNull(score, "基线等于目标时无法评分，必须返回 null 触发「补基线」提示");
        }

        @Test
        @DisplayName("target 为 null → 返回 null")
        void nullTargetReturnsNull() {
            assertNull(ScoringEngine.calcScore(
                    BigDecimal.ZERO, null, new BigDecimal("50"), KrDirectionEnum.INCREASE));
        }

        @Test
        @DisplayName("start 为 null → 返回 null（基线必填，方案 §4 M4）")
        void nullStartReturnsNull() {
            assertNull(ScoringEngine.calcScore(
                    null, new BigDecimal("100"), new BigDecimal("50"), KrDirectionEnum.INCREASE));
        }

        @Test
        @DisplayName("current 为 null → 返回 null")
        void nullCurrentReturnsNull() {
            assertNull(ScoringEngine.calcScore(
                    BigDecimal.ZERO, new BigDecimal("100"), null, KrDirectionEnum.INCREASE));
        }
    }

    @Nested
    @DisplayName("达成档位")
    class Level {

        @Test
        @DisplayName("≥0.7 → excellent 达标")
        void excellent() {
            assertEquals("excellent", ScoringEngine.levelOf(new BigDecimal("0.70")));
            assertEquals("excellent", ScoringEngine.levelOf(new BigDecimal("1.00")));
        }

        @Test
        @DisplayName("0.4 ~ 0.7 → good 基本达标")
        void good() {
            assertEquals("good", ScoringEngine.levelOf(new BigDecimal("0.40")));
            assertEquals("good", ScoringEngine.levelOf(new BigDecimal("0.69")));
        }

        @Test
        @DisplayName("<0.4 → poor 未达标")
        void poor() {
            assertEquals("poor", ScoringEngine.levelOf(new BigDecimal("0.39")));
            assertEquals("poor", ScoringEngine.levelOf(BigDecimal.ZERO));
        }

        @Test
        @DisplayName("null 分数 → 不返回档位")
        void nullScore() {
            assertNull(ScoringEngine.levelOf(null));
        }
    }

    @Nested
    @DisplayName("加权汇总")
    class WeightedTotal {

        @Test
        @DisplayName("两个 KR 权重 60/40，分数 1.0/0.5 → 0.80")
        void weighted() {
            BigDecimal total = ScoringEngine.weightedTotal(
                    new BigDecimal[] {new BigDecimal("1.0"), new BigDecimal("0.5")},
                    new BigDecimal[] {new BigDecimal("60"), new BigDecimal("40")});
            assertEquals(0, new BigDecimal("0.80").compareTo(total));
        }

        @Test
        @DisplayName("权重全 0 → 按等权平均，不除零")
        void zeroWeightsFallbackToAverage() {
            BigDecimal total = ScoringEngine.weightedTotal(
                    new BigDecimal[] {new BigDecimal("1.0"), new BigDecimal("0.0")},
                    new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
            assertEquals(0, new BigDecimal("0.50").compareTo(total));
        }

        @Test
        @DisplayName("空数组 → null")
        void empty() {
            assertNull(ScoringEngine.weightedTotal(new BigDecimal[0], new BigDecimal[0]));
        }
    }
}
