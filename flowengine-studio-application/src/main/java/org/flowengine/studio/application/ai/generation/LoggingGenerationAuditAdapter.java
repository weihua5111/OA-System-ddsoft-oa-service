package org.flowengine.studio.application.ai.generation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 默认审计端口实现：仅输出脱敏结构化日志（runId / 意图 / 状态 / token / 耗时 / 错误码），
 * 不记录 prompt 原文、模型输出原文与任何密钥。
 * 20261227-chenweihua STUDIO-AI-08 WP1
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
        log.info("[StudioAiGen][audit] action={} runId={} tenantId={} userId={} intent={} status={} draftId={} "
                        + "repairCount={} errorCode={} promptTokens={} completionTokens={} latencyMs={}",
                record.action(), record.runId(), record.tenantId(), record.userId(), record.intent(),
                record.status(), record.draftId(), record.repairCount(), record.errorCode(),
                record.promptTokens(), record.completionTokens(), record.latencyMs());
    }
}
