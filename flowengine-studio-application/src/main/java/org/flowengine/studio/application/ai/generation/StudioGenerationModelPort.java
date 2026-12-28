package org.flowengine.studio.application.ai.generation;

import java.util.function.Consumer;

/**
 * 生成链路模型窄端口：编排器只依赖本接口，不直连任何 HTTP 客户端。
 * <p>
 * 默认实现 {@link ModelGatewayStudioGenerationModelAdapter} 适配既有模型网关；
 * STUDIO-AI-07 完成流式/多模态网关扩展后，以新 Bean（{@code @Primary} 或关闭
 * {@code flowengine.studio.ai.generation.model-adapter} 开关）直接替换本端口实现。
 * <p>
 * 约束：实现必须检查 {@code cancelToken} 并在取消时抛 {@link GenerationException.Cancelled}；
 * 上游失败统一抛 {@link GenerationException.Upstream}（含稳定错误码与脱敏消息）；
 * 严禁在日志/返回值中携带密钥。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public interface StudioGenerationModelPort {

    record GenerateRequest(
            String runId,
            String tenantId,
            String intent,
            String modelKey,
            String systemPrompt,
            String userPrompt,
            int maxOutputTokens,
            double temperature,
            Consumer<String> onDelta,
            GenerationCancelToken cancelToken
    ) {
    }

    record GenerateResult(
            String content,
            String modelKey,
            int promptTokens,
            int completionTokens,
            long latencyMs,
            String finishReason,
            String upstreamRunId
    ) {
    }

    GenerateResult generate(GenerateRequest request);
}
