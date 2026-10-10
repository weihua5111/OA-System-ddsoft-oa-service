package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.HealthCheckEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第 6 周健康检查测试（方案 §4 M5 第 2 项）。
 * 20261010-chenweihua：本测试要钉死的核心业务约束只有一条——
 * <b>健康度是「进度 vs 时间」的偏差，不是「进度绝对值」</b>。
 *
 * <p>为什么这条必须钉住：第 6 周（周期约一半）时一个进度 45% 的 KR 看起来「不高」，
 * 但它其实<b>超前</b>于时间进度；反过来第 13 周时进度 60% 看着过半，
 * 却已经落后。若按绝对值判健康，前者会被误报风险、后者会被漏报，
 * 风险看板就会同时产生噪音与盲区 —— 两种错误会互相强化，最终让整个面板失去信任。
 */
@Tag("dev")
@DisplayName("第 6 周健康检查")
class HealthCheckerTest {

    /** 一个标准的 13 周季度 */
    private static final int TOTAL_WEEKS = 13;

    @Nested
    @DisplayName("健康度分级")
    class Grading {

        @Test
        @DisplayName("进度与时间进度持平 → 健康")
        void onParIsHealthy() {
            // 第 6/13 周，时间进度约 46%，进度 50% 略超前
            assertEquals(HealthCheckEnum.HEALTHY,
                    HealthChecker.check(50, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度轻微落后（落后 < 15 个百分点）→ 关注，不是危险")
        void slightlyBehindIsAttention() {
            // 时间进度 46%，进度 35% → 落后 11 个点
            assertEquals(HealthCheckEnum.ATTENTION,
                    HealthChecker.check(35, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度明显落后（落后 ≥ 15 个百分点）→ 危险")
        void farBehindIsCritical() {
            // 时间进度 46%，进度 20% → 落后 26 个点
            assertEquals(HealthCheckEnum.CRITICAL,
                    HealthChecker.check(20, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度达标但信心度 off_track → 至少关注（数值会骗人）")
        void goodProgressButLowConfidenceIsAtLeastAttention() {
            // 进度 50% 与时间进度持平，但负责人已判定偏航
            HealthCheckEnum level = HealthChecker.check(50, ConfidenceEnum.OFF_TRACK, 6, TOTAL_WEEKS);
            assertEquals(HealthCheckEnum.ATTENTION, level);
        }

        @Test
        @DisplayName("进度明显落后 且 off_track → 危险（双低叠加不降级）")
        void bothBadIsCritical() {
            assertEquals(HealthCheckEnum.CRITICAL,
                    HealthChecker.check(15, ConfidenceEnum.OFF_TRACK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度超前 且 at_risk → 关注，不因进度好而掩盖信心风险")
        void aheadButAtRiskIsAttention() {
            assertEquals(HealthCheckEnum.ATTENTION,
                    HealthChecker.check(80, ConfidenceEnum.AT_RISK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度超前 且 on_track → 健康")
        void aheadAndOnTrackIsHealthy() {
            assertEquals(HealthCheckEnum.HEALTHY,
                    HealthChecker.check(80, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }
    }

    @Nested
    @DisplayName("边界与数据不足")
    class Edges {

        @Test
        @DisplayName("第 1 周进度 0 → 不算落后（时间进度才 7.7%）")
        void firstWeekZeroProgressIsNotBehind() {
            assertEquals(HealthCheckEnum.HEALTHY,
                    HealthChecker.check(0, ConfidenceEnum.ON_TRACK, 1, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("第 2 周（期望约 15%）进度 10% → 容差内，仍健康")
        void smallGapWithinToleranceIsHealthy() {
            // 落后 5 个点，属正常波动
            assertEquals(HealthCheckEnum.HEALTHY,
                    HealthChecker.check(10, ConfidenceEnum.ON_TRACK, 2, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("落后刚好超出容差（11 个点）→ 关注")
        void gapJustOverToleranceIsAttention() {
            // 第 6/13 周期望 46%，进度 35% → 落后 11 个点
            assertEquals(HealthCheckEnum.ATTENTION,
                    HealthChecker.check(35, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度为 null → 数据不足，不给结论")
        void nullProgressGivesNoConclusion() {
            assertNull(HealthChecker.check(null, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("周期总周数为 0 或负 → 数据不足，不给结论（防除零）")
        void zeroTotalWeeksGivesNoConclusion() {
            assertNull(HealthChecker.check(50, ConfidenceEnum.ON_TRACK, 6, 0));
        }

        @Test
        @DisplayName("周次超出周期总周数 → 按周期末（100%）判，不产生负的时间余量")
        void weekBeyondCycleClampsToEnd() {
            // 第 20 周（周期只有 13 周）时进度 100%，应按时间进度 100% 判 → 健康
            assertEquals(HealthCheckEnum.HEALTHY,
                    HealthChecker.check(100, ConfidenceEnum.ON_TRACK, 20, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("信心度为 null → 按 on_track 处理，不让脏数据刷红看板")
        void nullConfidenceTreatedAsOnTrack() {
            assertEquals(HealthCheckEnum.HEALTHY,
                    HealthChecker.check(50, null, 6, TOTAL_WEEKS));
        }

        @Test
        @DisplayName("进度负值 → 夹到 0 处理")
        void negativeProgressClamped() {
            assertEquals(HealthCheckEnum.CRITICAL,
                    HealthChecker.check(-10, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS));
        }
    }

    @Nested
    @DisplayName("风险原因说明")
    class Reasons {

        @Test
        @DisplayName("危险的 KR 必须给出可读原因，而不是只回一个枚举")
        void criticalHasReadableReason() {
            List<String> reasons = HealthChecker.reasons(20, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS);
            assertFalse(reasons.isEmpty(), "危险级 KR 必须说明原因");
            assertTrue(reasons.stream().anyMatch(r -> r.contains("落后")),
                    "原因里应点明进度落后，实际：" + reasons);
        }

        @Test
        @DisplayName("进度正常但信心度 off_track，原因必须指向信心度而非进度")
        void confidenceReasonWhenProgressOk() {
            List<String> reasons = HealthChecker.reasons(50, ConfidenceEnum.OFF_TRACK, 6, TOTAL_WEEKS);
            assertTrue(reasons.stream().anyMatch(r -> r.contains("信心")),
                    "原因里应点明信心度，实际：" + reasons);
        }

        @Test
        @DisplayName("健康的 KR 无风险原因")
        void healthyHasNoReason() {
            assertTrue(HealthChecker.reasons(80, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS).isEmpty());
        }

        @Test
        @DisplayName("数据不足时无原因可给")
        void noConclusionHasNoReason() {
            assertTrue(HealthChecker.reasons(null, ConfidenceEnum.ON_TRACK, 6, TOTAL_WEEKS).isEmpty());
        }
    }
}
