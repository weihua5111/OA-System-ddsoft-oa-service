package org.flowengine.studio.application.ai.observability;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 生成链路单步 trace 记录（STUDIO-AI-17）：runId / step / 耗时 / token / 错误码。
 * <p>
 * 只携带结构与计数，不携带 prompt 原文、模型输出原文、异常消息或任何密钥。
 * traceId 优先取链路 MDC（缺失时回退 runId），保证无外部链路上下文时每一步仍可单 run 追溯。
 * 20261228-chenweihua STUDIO-AI-17
 */
public record GenerationTraceStep(
        String traceId,
        String runId,
        int seq,
        String step,
        String status,
        long offsetMs,
        long durationMs,
        int promptTokens,
        int completionTokens,
        String errorCode
) {

    /** 终态步骤名：每个 run 恰好一条，携带最终状态、累计 token、总耗时与错误码。 */
    public static final String TERMINAL_STEP = "terminal";

    public GenerationTraceStep {
        runId = runId == null ? "" : runId;
        traceId = traceId == null || traceId.isBlank() ? runId : traceId.trim();
        seq = Math.max(0, seq);
        step = step == null ? "" : step;
        status = status == null ? "" : status;
        offsetMs = Math.max(0L, offsetMs);
        durationMs = Math.max(0L, durationMs);
        promptTokens = Math.max(0, promptTokens);
        completionTokens = Math.max(0, completionTokens);
        errorCode = errorCode == null || errorCode.isBlank() ? null : errorCode.trim();
    }

    public boolean terminal() {
        return TERMINAL_STEP.equals(step);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("traceId", traceId);
        map.put("runId", runId);
        map.put("seq", seq);
        map.put("step", step);
        map.put("status", status);
        map.put("offsetMs", offsetMs);
        map.put("durationMs", durationMs);
        map.put("promptTokens", promptTokens);
        map.put("completionTokens", completionTokens);
        map.put("errorCode", errorCode);
        return map;
    }
}
