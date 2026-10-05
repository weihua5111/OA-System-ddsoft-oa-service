package org.flowengine.application.cqrs.metrics;

import org.flowengine.application.cqrs.config.CqrsProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CqrsMetrics 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("CqrsMetrics 指标测试")
@Tag("dev")
@Tag("local")
class CqrsMetricsTest {

    private CqrsMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new CqrsMetrics(new CqrsProperties());
    }

    @Test
    @DisplayName("初始状态：所有计数为 0")
    void initialState_allZero() {
        CqrsMetrics.Snapshot snap = metrics.snapshot();

        assertThat(snap.totalCount).isZero();
        assertThat(snap.commandCount).isZero();
        assertThat(snap.queryCount).isZero();
        assertThat(snap.successCount).isZero();
        assertThat(snap.failureCount).isZero();
    }

    @Test
    @DisplayName("recordCommandStart + recordCompletion 累计计数")
    void recordCommand_fullCycle() {
        metrics.recordCommandStart("CreateUserCommand");
        metrics.recordCompletion("CreateUserCommand", true, 100, null);

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.commandCount).isEqualTo(1);
        assertThat(snap.successCount).isEqualTo(1);
        assertThat(snap.failureCount).isZero();
        assertThat(snap.getSuccessRate()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("失败命令记录到 failuresByErrorCode")
    void failureRecordsErrorCode() {
        metrics.recordCommandStart("CreateUserCommand");
        metrics.recordCompletion("CreateUserCommand", false, 50, "USER_001");

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.failureCount).isEqualTo(1);
        assertThat(snap.failuresByErrorCode).containsEntry("USER_001", 1L);
    }

    @Test
    @DisplayName("按类型统计包含最大/最小/平均耗时")
    void typeStats_includesMinMaxAvg() {
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", true, 100, null);
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", true, 200, null);
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", false, 50, "ERR");

        CqrsMetrics.TypeStatsSnapshot stats = metrics.snapshot().statsByType.get("A");

        assertThat(stats.count).isEqualTo(3);
        assertThat(stats.successCount).isEqualTo(2);
        assertThat(stats.minElapsedMs).isEqualTo(50);
        assertThat(stats.maxElapsedMs).isEqualTo(200);
        assertThat(stats.avgElapsedMs).isEqualTo((100.0 + 200.0 + 50.0) / 3.0);
    }

    @Test
    @DisplayName("recordTimeout / recordRateLimited / recordCircuitBroken / recordIdempotentHit 各自计数")
    void specialEvents_independentCounters() {
        metrics.recordTimeout("A");
        metrics.recordTimeout("A");
        metrics.recordRateLimited("A");
        metrics.recordCircuitBroken("A");
        metrics.recordIdempotentHit("A");

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.timeoutCount).isEqualTo(2);
        assertThat(snap.rateLimitedCount).isEqualTo(1);
        assertThat(snap.circuitBrokenCount).isEqualTo(1);
        assertThat(snap.idempotentHitCount).isEqualTo(1);
    }

    @Test
    @DisplayName("reset 清空所有指标")
    void reset_clearsAll() {
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", true, 100, null);
        metrics.recordTimeout("A");

        metrics.reset();

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.totalCount).isZero();
        assertThat(snap.timeoutCount).isZero();
    }

    @Test
    @DisplayName("执行中计数：开始 +1，完成 -1，归零")
    void executingCount_balances() {
        metrics.recordCommandStart("A");
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", true, 10, null);

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.executingByType).containsEntry("A", 1L);

        metrics.recordCompletion("A", true, 10, null);
        snap = metrics.snapshot();
        assertThat(snap.executingByType).containsEntry("A", 0L);
    }

    @Test
    @DisplayName("successRate 和 failureRate 计算正确")
    void rates_calculatedCorrectly() {
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", true, 10, null);
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", true, 10, null);
        metrics.recordCommandStart("A");
        metrics.recordCompletion("A", false, 10, "ERR");

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.getSuccessRate()).isCloseTo(2.0 / 3.0, org.assertj.core.data.Offset.offset(0.001));
        assertThat(snap.getFailureRate()).isCloseTo(1.0 / 3.0, org.assertj.core.data.Offset.offset(0.001));
    }
}
