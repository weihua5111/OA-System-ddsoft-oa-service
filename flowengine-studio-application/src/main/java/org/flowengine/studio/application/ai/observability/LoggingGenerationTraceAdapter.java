package org.flowengine.studio.application.ai.observability;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * 默认生成链路 trace 实现（STUDIO-AI-17）：
 * <ul>
 *   <li>输出单行结构化脱敏日志 {@code [StudioAiGen][trace]}：traceId / runId / seq / step / status /
 *       offsetMs / durationMs / promptTokens / completionTokens / errorCode；不含 prompt、模型输出与密钥；</li>
 *   <li>写入 {@link StudioAiRuntimeMetrics}（有界逐步 trace + run 终态观测）；</li>
 *   <li>终态步骤到达后触发一次告警评估（受 {@code flowengine.studio.ai.alerts.*} 阈值与冷却控制），
 *       评估异常不影响主流程。</li>
 * </ul>
 * 可通过 {@code flowengine.studio.ai.generation.trace-adapter=logging} 配置（默认即 logging）。
 * 20261228-chenweihua STUDIO-AI-17
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "flowengine.studio.ai.generation", name = "trace-adapter",
        havingValue = "logging", matchIfMissing = true)
public class LoggingGenerationTraceAdapter implements GenerationTracePort {

    private final StudioAiRuntimeMetrics metrics;

    @Autowired(required = false)
    private StudioAiAlertEvaluator alertEvaluator;

    @Autowired
    public LoggingGenerationTraceAdapter(StudioAiRuntimeMetrics metrics) {
        this.metrics = metrics;
    }

    /** 仅供同包单测装配告警评估器（生产环境由 Spring 字段注入）。 */
    void bindAlertEvaluator(StudioAiAlertEvaluator alertEvaluator) {
        this.alertEvaluator = alertEvaluator;
    }

    @Override
    public void record(GenerationTraceStep step) {
        if (step == null) {
            return;
        }
        log.info("[StudioAiGen][trace] traceId={} runId={} seq={} step={} status={} offsetMs={} durationMs={} "
                        + "promptTokens={} completionTokens={} errorCode={}",
                step.traceId(), step.runId(), step.seq(), step.step(), step.status(), step.offsetMs(),
                step.durationMs(), step.promptTokens(), step.completionTokens(), step.errorCode());
        if (metrics != null) {
            try {
                metrics.record(step);
            } catch (RuntimeException e) {
                log.warn("[StudioAiGen][trace] 指标记录失败 runId={} error={}", step.runId(),
                        e.getClass().getSimpleName());
            }
        }
        if (step.terminal() && alertEvaluator != null) {
            try {
                alertEvaluator.evaluateAndLog(Instant.now());
            } catch (RuntimeException e) {
                log.warn("[StudioAiGen][trace] 告警评估失败 runId={} error={}", step.runId(),
                        e.getClass().getSimpleName());
            }
        }
    }
}
