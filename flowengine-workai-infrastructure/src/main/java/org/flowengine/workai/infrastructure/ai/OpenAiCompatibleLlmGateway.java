package org.flowengine.workai.infrastructure.ai;

import java.util.List;
import java.util.Set;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayTimeoutPolicy;
import org.flowengine.workai.infrastructure.ai.gateway.ModelEndpoint;
import org.flowengine.workai.infrastructure.ai.gateway.ProtocolRequest;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.stereotype.Component;

/**
 * 模型网关入口（AI 平台链路）：按 provider.type 选择协议实现，统一施加限流、重试退避与超时分级。
 *
 * <p>协议细节（OpenAI 兼容流式 /chat/completions、/embeddings）已抽到
 * {@link org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol}，
 * 本类只负责配置校验、超时解析与调用编排；不记录请求头与密钥。
 */
@Component
public class OpenAiCompatibleLlmGateway implements AiLlmGateway {

    private final ResilientModelClient client;
    private final WorkAiGatewayProperties gatewayProperties;

    public OpenAiCompatibleLlmGateway(ResilientModelClient client, WorkAiGatewayProperties gatewayProperties) {
        this.client = client;
        this.gatewayProperties = gatewayProperties;
    }

    @Override
    public Set<String> supportedProtocols() {
        return client.supportedProtocols();
    }

    @Override
    public List<String> rankEndpoints(List<EndpointCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        List<ModelEndpoint> endpoints = candidates.stream()
                .map(c -> new ModelEndpoint(c.endpointCode(), c.baseUrl(), c.apiKey(), c.modelKey(),
                        c.protocolType(), c.readTimeoutMs(), c.weight(), c.priority()))
                .toList();
        return client.selector().order(endpoints, client.health()).stream()
                .map(ModelEndpoint::endpointKey).toList();
    }

    @Override
    public void reportEndpointHealth(String endpointCode, boolean success) {
        if (success) {
            client.health().recordSuccess(endpointCode);
        } else {
            client.health().recordFailure(endpointCode);
        }
    }

    @Override
    public StreamResult stream(ModelConnection conn, List<ChatMessage> messages, List<ToolSpec> tools,
                               int maxTokens, double temperature, WaStreamListener listener) {
        return stream(conn, messages, tools, maxTokens, temperature, StreamOptions.DEFAULT, listener);
    }

    /** 20261227-chenweihua：把端口层的结构化输出/单次超时参数透传到协议请求。 */
    @Override
    public StreamResult stream(ModelConnection conn, List<ChatMessage> messages, List<ToolSpec> tools,
                               int maxTokens, double temperature, StreamOptions options, WaStreamListener listener) {
        ensureConfigured(conn);
        String baseUrl = WaHttpSupport.normalizeBaseUrl(conn.provider().provider().baseUrl());
        if (!WaHttpSupport.isValidHttpUrl(baseUrl)) {
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "模型地址不合法，请检查厂商 Base URL");
        }
        int maxOut = maxTokens > 0 ? maxTokens
                : (conn.model().maxOutput() > 0 ? conn.model().maxOutput() : conn.provider().provider().maxOutputTokens());
        ProtocolRequest request = request(conn, baseUrl, options);
        return client.stream(request, messages, tools, maxOut, temperature, listener);
    }

    @Override
    public List<List<Float>> embed(ModelConnection conn, List<String> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }
        try {
            ensureConfigured(conn);
        } catch (WaChatException e) {
            return List.of();
        }
        String baseUrl = WaHttpSupport.normalizeBaseUrl(conn.provider().provider().baseUrl());
        if (!WaHttpSupport.isValidHttpUrl(baseUrl)) {
            return List.of();
        }
        return client.embed(request(conn, baseUrl), inputs);
    }

    @Override
    public String testConnection(ModelConnection conn) {
        ensureConfigured(conn);
        if ("EMBEDDING".equalsIgnoreCase(conn.model().modelType())) {
            List<List<Float>> vectors = embed(conn, List.of("ping"));
            if (vectors.isEmpty() || vectors.get(0).isEmpty()) {
                throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "向量模型未返回有效向量");
            }
            return "向量化正常，维度=" + vectors.get(0).size();
        }
        List<ChatMessage> msgs = List.of(ChatMessage.user("请只回复：ok"));
        // 推理模型会先消耗思考 token，16 的预算可能只产生 reasoning 而无正文
        StreamResult result = stream(conn, msgs, List.of(), 256, 0.0, null);
        String content = result.content() == null ? "" : result.content().trim();
        if (content.isEmpty()) {
            throw new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "模型未返回有效回复，请检查模型名称与输出预算");
        }
        return WaHttpSupport.truncate(content, 100);
    }

    private ProtocolRequest request(ModelConnection conn, String baseUrl) {
        return request(conn, baseUrl, null);
    }

    private ProtocolRequest request(ModelConnection conn, String baseUrl, StreamOptions options) {
        var provider = conn.provider().provider();
        GatewayTimeoutPolicy.Timeouts timeouts = GatewayTimeoutPolicy.resolve(
                gatewayProperties, provider.timeoutSeconds(), conn.model().modelKey());
        long readTimeoutMs = timeouts.readTimeoutMs();
        if (options != null && options.timeoutMs() != null && options.timeoutMs() > 0) {
            readTimeoutMs = options.timeoutMs();
        }
        String responseFormat = options == null ? null : options.responseFormat();
        String responseSchema = options == null ? null : options.responseSchemaJson();
        return new ProtocolRequest(provider.type(), baseUrl, conn.provider().apiKey(),
                conn.model().modelKey(), readTimeoutMs, responseFormat, responseSchema);
    }

    private void ensureConfigured(ModelConnection conn) {
        if (conn == null || conn.provider() == null || conn.model() == null) {
            throw WaChatException.providerUnconfigured();
        }
        var p = conn.provider().provider();
        if (p == null || p.baseUrl() == null || p.baseUrl().isBlank()
                || conn.provider().apiKey() == null || conn.provider().apiKey().isBlank()
                || conn.model().modelKey() == null || conn.model().modelKey().isBlank()) {
            throw new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED,
                    "模型配置不完整：请先配置厂商地址、API Key 与模型标识");
        }
    }
}
