package org.flowengine.studio.application.ai.generation;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 默认审计端口实现：仅输出脱敏结构化日志（action / traceId / runId / 租户 / 用户 / 意图 / 状态 /
 * draftId / 修复轮次 / 错误码 / token / 耗时），不记录 prompt 原文、模型输出原文与任何密钥。
 * traceId 取自链路 MDC（TraceContext 写入）；无链路上下文时回退 runId，保证每条审计可单条追溯。
 * 20261227-chenweihua STUDIO-AI-08 WP1；20261228-chenweihua STUDIO-AI-15 补 traceId 与脱敏回归测试。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "flowengine.studio.ai.generation", name = "audit-adapter",
        havingValue = "logging", matchIfMissing = true)
public class LoggingGenerationAuditAdapter implements GenerationAuditPort {

    @Override
    public void record(AuditRecord record) {
        if (record == null) {
            return;
        }
        log.info("[StudioAiGen][audit] action={} traceId={} runId={} tenantId={} userId={} intent={} status={} draftId={} "
                        + "repairCount={} errorCode={} promptTokens={} completionTokens={} latencyMs={}",
                record.action(), resolveTraceId(record), record.runId(), record.tenantId(), record.userId(),
                record.intent(), record.status(), record.draftId(), record.repairCount(), record.errorCode(),
                record.promptTokens(), record.completionTokens(), record.latencyMs());
    }

    /** 优先取 MDC 中的链路 traceId；缺失时回退 runId，避免审计行失去关联键。 */
    static String resolveTraceId(AuditRecord record) {
        try {
            String traceId = MDC.get("traceId");
            if (traceId != null && !traceId.isBlank()) {
                return traceId.trim();
            }
        } catch (RuntimeException ignored) {
            // MDC 不可用时回退 runId
        }
        return record.runId();
    }
}
