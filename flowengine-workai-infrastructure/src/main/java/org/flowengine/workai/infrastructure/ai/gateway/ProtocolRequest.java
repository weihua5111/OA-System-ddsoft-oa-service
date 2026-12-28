package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.Locale;

/**
 * 协议无关的单次请求参数（已解析好超时）。
 * 密钥只用于拼接 Authorization 请求头，toString 永不输出任何密钥字符。
 *
 * <p>20261227-chenweihua：追加结构化输出参数 responseFormat / responseSchema，
 * 保留 5 参构造以兼容既有调用点与测试。
 */
public record ProtocolRequest(String protocolType, String baseUrl, String apiKey, String modelKey,
                              long readTimeoutMs, String responseFormat, String responseSchema) {

    public ProtocolRequest(String protocolType, String baseUrl, String apiKey, String modelKey,
                           long readTimeoutMs) {
        this(protocolType, baseUrl, apiKey, modelKey, readTimeoutMs, null, null);
    }

    public ProtocolRequest {
        protocolType = protocolType == null || protocolType.isBlank()
                ? LlmProtocolRegistry.DEFAULT_PROTOCOL
                : protocolType.trim();
        baseUrl = baseUrl == null ? "" : baseUrl;
        apiKey = apiKey == null ? "" : apiKey;
        modelKey = modelKey == null ? "" : modelKey;
        readTimeoutMs = readTimeoutMs > 0 ? readTimeoutMs : 120_000L;
        responseFormat = responseFormat == null || responseFormat.isBlank()
                ? "text" : responseFormat.trim().toLowerCase(Locale.ROOT);
        responseSchema = responseSchema == null || responseSchema.isBlank() ? null : responseSchema.trim();
    }

    @Override
    public String toString() {
        return "ProtocolRequest[protocolType=" + protocolType
                + ", modelKey=" + modelKey
                + ", baseUrl=" + baseUrl
                + ", apiKey=" + (apiKey.isBlank() ? "<未配置>" : "***")
                + ", readTimeoutMs=" + readTimeoutMs
                + ", responseFormat=" + responseFormat + "]";
    }
}
