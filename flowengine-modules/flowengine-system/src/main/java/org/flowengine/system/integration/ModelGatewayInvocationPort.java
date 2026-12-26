package org.flowengine.system.integration;

import java.util.List;

/**
 * Model Gateway 真实模型调用端口。
 *
 * <p>system 模块只依赖 workai-domain 的端口契约，不复制 HTTP 客户端；
 * 生产实现由 {@link WorkAiModelGatewayAdapter} 委托给既有
 * {@code OpenAiCompatibleLlmGateway}（实现 {@code AiLlmGateway}）。
 */
public interface ModelGatewayInvocationPort {

    record InvocationRequest(
            Long endpointId,
            String endpointCode,
            String endpointProvider,
            int priority,
            int weight,
            String baseUrl,
            String protocolType,
            String apiKey,
            String modelKey,
            String capability,
            String prompt,
            int maxTokens,
            double temperature) {
    }

    record InvocationResult(
            String content,
            String reasoning,
            int promptTokens,
            int completionTokens,
            boolean usageMeasured,
            String finishReason) {
    }

    /**
     * 调用上游模型。限流/超时/协议不支持/上游失败由既有网关以
     * {@code org.flowengine.workai.domain.error.WaChatException} 抛出。
     */
    InvocationResult invoke(InvocationRequest request);

    /** 多端点排序（优先级 + 权重轮询 + 熔断后置）；默认按原顺序返回以兼容桩实现 */
    default List<String> rankEndpoints(List<InvocationRequest> candidates) {
        return candidates == null ? List.of()
                : candidates.stream().map(InvocationRequest::endpointCode).toList();
    }

    /** 端点调用成功/失败健康上报；默认 no-op */
    default void reportEndpointHealth(String endpointCode, boolean success) {
    }
}
