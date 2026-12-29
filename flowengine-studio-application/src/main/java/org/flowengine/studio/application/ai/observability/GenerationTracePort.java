package org.flowengine.studio.application.ai.observability;

import org.slf4j.MDC;

/**
 * 生成链路 trace 窄端口（STUDIO-AI-17）：编排层每完成一个步骤/终态收敛上报一条 {@link GenerationTraceStep}。
 * <p>
 * 默认实现 {@link LoggingGenerationTraceAdapter} 输出结构化脱敏日志并写入进程内指标；
 * 如需接入外部链路系统（OpenTelemetry/Zipkin 等），替换本端口实现即可，不改生成编排。
 * 20261228-chenweihua STUDIO-AI-17
 */
public interface GenerationTracePort {

    void record(GenerationTraceStep step);

    /**
     * 解析链路 traceId：优先 MDC 中的 traceId（TraceContext / 请求拦截器写入），
     * 缺失或 MDC 不可用时回退 runId，保证每条 trace 可单 run 追溯。
     */
    static String resolveTraceId(String fallbackRunId) {
        try {
            String traceId = MDC.get("traceId");
            if (traceId != null && !traceId.isBlank()) {
                return traceId.trim();
            }
        } catch (RuntimeException ignored) {
            // MDC 不可用时回退 runId
        }
        return fallbackRunId;
    }
}
