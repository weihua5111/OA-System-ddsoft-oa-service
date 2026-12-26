package org.flowengine.workai.infrastructure.ai.gateway;

/**
 * 多端点负载均衡中的一个上游候选端点（协议无关）。
 *
 * <p>20261225-chenweihua：与 {@link ProtocolRequest} 分离，是因为负载均衡需要端点级
 * 权重/优先级/稳定键来计算轮询与熔断，而单次协议请求不应携带这些调度字段。
 * 密钥只用于构造请求头，{@link #toString()} 永不输出明文。
 */
public record ModelEndpoint(
        String endpointKey,
        String baseUrl,
        String apiKey,
        String modelKey,
        String protocolType,
        long readTimeoutMs,
        int weight,
        int priority) {

    public ModelEndpoint {
        endpointKey = endpointKey == null || endpointKey.isBlank()
                ? (baseUrl == null ? "unknown" : baseUrl) + ":" + (modelKey == null ? "" : modelKey)
                : endpointKey.trim();
        baseUrl = baseUrl == null ? "" : baseUrl.trim();
        apiKey = apiKey == null ? "" : apiKey.trim();
        modelKey = modelKey == null ? "" : modelKey.trim();
        protocolType = protocolType == null || protocolType.isBlank()
                ? LlmProtocolRegistry.DEFAULT_PROTOCOL : protocolType.trim();
        readTimeoutMs = readTimeoutMs > 0 ? readTimeoutMs : 120_000L;
        // 权重与优先级钳制到安全区间，避免误配导致除零或永久饥饿
        weight = Math.max(1, Math.min(100, weight));
        priority = Math.max(0, Math.min(1000, priority));
    }

    /** 便于从单个 ProtocolRequest 构造单端点（保持旧调用链兼容） */
    public static ModelEndpoint from(String endpointKey, ProtocolRequest request, int weight, int priority) {
        return new ModelEndpoint(endpointKey, request.baseUrl(), request.apiKey(), request.modelKey(),
                request.protocolType(), request.readTimeoutMs(), weight, priority);
    }

    public ProtocolRequest toProtocolRequest() {
        return new ProtocolRequest(protocolType, baseUrl, apiKey, modelKey, readTimeoutMs);
    }

    @Override
    public String toString() {
        return "ModelEndpoint[key=" + endpointKey
                + ", modelKey=" + modelKey
                + ", baseUrl=" + baseUrl
                + ", protocolType=" + protocolType
                + ", weight=" + weight
                + ", priority=" + priority
                + ", apiKey=" + (apiKey.isEmpty() ? "<未配置>" : "***") + "]";
    }
}
