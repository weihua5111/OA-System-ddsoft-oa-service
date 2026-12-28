package org.flowengine.studio.application.ai.validation;

import java.util.Map;

/**
 * STUDIO-AI-11：轻量指标埋点接口（counter/hook；默认实现 {link InMemoryStudioAiValidationMetrics}，
 * 内存计数 + 日志，不引入任何监控依赖、不改 pom）。20261227-chenweihua
 */
public interface StudioAiValidationMetrics {

    void recordValidation(StudioAiValidationResult result);

    void recordRepairRound(int round, boolean succeeded, FailureCategory category);

    void recordRepairOutcome(RepairOutcome outcome);

    void recordDegradation(boolean partial, boolean retryable);

    long counter(String key);

    Map<String, Long> snapshot();

    /** 默认实现：内存计数 + slf4j 日志。 */
    static StudioAiValidationMetrics defaults() {
        return new InMemoryStudioAiValidationMetrics();
    }

    /** 无操作实现（测试或明确关闭埋点时使用）。 */
    static StudioAiValidationMetrics noop() {
        return NOOP;
    }

    StudioAiValidationMetrics NOOP = new StudioAiValidationMetrics() {
        @Override
        public void recordValidation(StudioAiValidationResult result) {
        }

        @Override
        public void recordRepairRound(int round, boolean succeeded, FailureCategory category) {
        }

        @Override
        public void recordRepairOutcome(RepairOutcome outcome) {
        }

        @Override
        public void recordDegradation(boolean partial, boolean retryable) {
        }

        @Override
        public long counter(String key) {
            return 0L;
        }

        @Override
        public Map<String, Long> snapshot() {
            return Map.of();
        }
    };
}
