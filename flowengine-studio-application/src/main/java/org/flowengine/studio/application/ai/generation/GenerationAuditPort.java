package org.flowengine.studio.application.ai.generation;

/**
 * 生成链路审计窄端口：记录 run 开始/结束的脱敏摘要（不含 prompt 原文与密钥）。
 * <p>
 * 生成不是写页面 Action（只落 run 记录与草稿，草稿应用/回退仍走既有 Action Mesh）；
 * 默认实现输出结构化脱敏审计日志；如需写入既有事件骨干 Outbox，由集成者在
 * 登记事件契约后替换本端口实现，不在生成线程内直写 SQL 绕过门禁。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public interface GenerationAuditPort {

    record AuditRecord(
            String action,
            String runId,
            String tenantId,
            String userId,
            String intent,
            String status,
            Long draftId,
            int repairCount,
            String errorCode,
            int promptTokens,
            int completionTokens,
            long latencyMs
    ) {
    }

    void record(AuditRecord record);
}
