package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 进度推算器测试。
 * ProgressCalculator 是 KR 进度条与打卡日历的唯一口径来源。
 * 三个必须钉死的边界——
 * ① <b>0 基线不除零</b>：start=0 且 target=0 时任何算法都会抛 ArithmeticException，
 *    而「从 0 到 0」在业务上恰恰是最常见的无效配置（新建 KR 未填数），必须返回 0 而不是崩；
 * ② <b>方向反了要判对</b>：decrease 型 KR（如成本、缺陷数）分子分母同时取反，
 *    不改符号会算出负数进度，进度条直接溢出容器；
 * ③ <b>超额达成封顶 100</b>：做到 150% 时进度条不能画到 150 宽。
 */
@Tag("dev")
@DisplayName("KR 进度推算")
class ProgressCalculatorTest {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Nested
    @DisplayName("increase 型（越大越好）")
    class IncreaseDirection {

        @Test
        @DisplayName("从 0 到 100，当前 50 → 50%")
        void halfWay() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("0"), new BigDecimal("100"), new BigDecimal("50"), KrDirectionEnum.INCREASE);
            assertEquals(50, p);
        }

        @Test
        @DisplayName("当前超过目标 → 封顶 100，不溢出")
        void overAchieveCapped() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("0"), new BigDecimal("100"), new BigDecimal("150"), KrDirectionEnum.INCREASE);
            assertEquals(100, p);
        }

        @Test
        @DisplayName("当前低于基线 → 0，不出现负进度")
        void belowBaselineClamped() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("50"), new BigDecimal("100"), new BigDecimal("10"), KrDirectionEnum.INCREASE);
            assertEquals(0, p);
        }

        @Test
        @DisplayName("四舍五入到整数：33.33% → 33")
        void rounding() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("0"), new BigDecimal("300"), new BigDecimal("100"), KrDirectionEnum.INCREASE);
            assertEquals(33, p);
        }
    }

    @Nested
    @DisplayName("decrease 型（越小越好）")
    class DecreaseDirection {

        @Test
        @DisplayName("从 100 降到 0，当前 50 → 50%")
        void halfWay() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("100"), new BigDecimal("0"), new BigDecimal("50"), KrDirectionEnum.DECREASE);
            assertEquals(50, p);
        }

        @Test
        @DisplayName("当前值低于目标（超额达成）→ 封顶 100")
        void overAchieve() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("100"), new BigDecimal("20"), new BigDecimal("10"), KrDirectionEnum.DECREASE);
            assertEquals(100, p);
        }

        @Test
        @DisplayName("当前值高于基线（倒退）→ 0")
        void regressionClamped() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("100"), new BigDecimal("20"), new BigDecimal("120"), KrDirectionEnum.DECREASE);
            assertEquals(0, p);
        }
    }

    @Nested
    @DisplayName("边界与非法输入")
    class Boundaries {

        @Test
        @DisplayName("start == target（基线等于目标）→ 不算达成，返回 0 而非除零")
        void zeroDenominator() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("100"), new BigDecimal("100"), new BigDecimal("100"), KrDirectionEnum.INCREASE);
            assertEquals(0, p);
        }

        @Test
        @DisplayName("start=0 target=0 → 返回 0，绝不抛 ArithmeticException")
        void allZero() {
            int p = ProgressCalculator.calcPercent(ZERO, ZERO, ZERO, KrDirectionEnum.INCREASE);
            assertEquals(0, p);
        }

        @Test
        @DisplayName("current 为 null → 视为未打卡，返回 0")
        void nullCurrent() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("0"), new BigDecimal("100"), null, KrDirectionEnum.INCREASE);
            assertEquals(0, p);
        }

        @Test
        @DisplayName("target 为 null → 配置不完整，返回 0")
        void nullTarget() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("0"), null, new BigDecimal("50"), KrDirectionEnum.INCREASE);
            assertEquals(0, p);
        }
    }

    @Nested
    @DisplayName("进度描述（列表页展示）")
    class Describe {

        @Test
        @DisplayName("数值型输出「当前/目标+单位」")
        void numeric() {
            String text = ProgressCalculator.describe(
                    new BigDecimal("60"), new BigDecimal("100"), "个", KrMetricTypeEnum.NUMERIC);
            assertEquals("60/100 个", text);
        }

        @Test
        @DisplayName("百分比型在数值后补 %")
        void percent() {
            String text = ProgressCalculator.describe(
                    new BigDecimal("60"), new BigDecimal("100"), null, KrMetricTypeEnum.PERCENT);
            assertEquals("60/100 %", text);
        }

        @Test
        @DisplayName("里程碑型不带数值，只报状态")
        void milestone() {
            String text = ProgressCalculator.describe(
                    null, null, null, KrMetricTypeEnum.MILESTONE);
            assertEquals("里程碑", text);
        }

        @Test
        @DisplayName("数值尾零被去掉：60.0000 → 60")
        void trailingZerosTrimmed() {
            String text = ProgressCalculator.describe(
                    new BigDecimal("60.0000"), new BigDecimal("100.00"), "个", KrMetricTypeEnum.NUMERIC);
            assertEquals("60/100 个", text);
        }
    }

    @Nested
    @DisplayName("纯逻辑纯净度（可离线单测的前提）")
    class Purity {

        @Test
        @DisplayName("工具类为 final 且构造器私有（不可被实例化/继承）")
        void notInstantiable() {
            assertTrue(java.lang.reflect.Modifier.isFinal(ProgressCalculator.class.getModifiers()),
                    "工具类应为 final");
            var ctors = ProgressCalculator.class.getDeclaredConstructors();
            assertEquals(1, ctors.length);
            assertTrue(java.lang.reflect.Modifier.isPrivate(ctors[0].getModifiers()),
                    "构造器必须私有");
        }

        @Test
        @DisplayName("progress 恒在 0-100 闭区间")
        void alwaysInRange() {
            int p = ProgressCalculator.calcPercent(
                    new BigDecimal("-500"), new BigDecimal("999999"), new BigDecimal("0"), KrDirectionEnum.INCREASE);
            assertTrue(p >= 0 && p <= 100, "进度必须落在 0-100，实际 " + p);
        }
    }

    @Nested
    @DisplayName("目标级加权进度（从 ObjectiveApplicationService 搬入，口径不变）")
    class WeightedPercent {

        private org.flowengine.okr.domain.entity.FeOkrKeyResult kr(String current, String weight) {
            return new org.flowengine.okr.domain.entity.FeOkrKeyResult()
                    .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                    .setCurrentValue(current == null ? null : new BigDecimal(current))
                    .setDirection(KrDirectionEnum.INCREASE.getCode())
                    .setWeight(weight == null ? null : new BigDecimal(weight));
        }

        @Test
        @DisplayName("空列表返回 0")
        void emptyList() {
            assertEquals(0, ProgressCalculator.weightedPercent(java.util.List.of()));
        }

        @Test
        @DisplayName("按权重加权：50%×权重3 + 100%×权重1 → 63（HALF_UP）")
        void weightedAverage() {
            assertEquals(63, ProgressCalculator.weightedPercent(
                    java.util.List.of(kr("50", "3"), kr("100", "1"))));
        }

        @Test
        @DisplayName("权重全 0 退化为等权平均而不是除零")
        void allZeroWeights() {
            assertEquals(75, ProgressCalculator.weightedPercent(
                    java.util.List.of(kr("50", "0"), kr("100", "0"))));
        }

        @Test
        @DisplayName("权重缺失按 0 计入")
        void nullWeightCountsAsZero() {
            assertEquals(100, ProgressCalculator.weightedPercent(
                    java.util.List.of(kr("50", null), kr("100", "2"))));
        }

        @Test
        @DisplayName("缺三值的 KR 折算 0 参与加权，不抛异常")
        void missingValuesFoldToZero() {
            assertEquals(50, ProgressCalculator.weightedPercent(
                    java.util.List.of(kr(null, "1"), kr("100", "1"))));
        }
    }
}
