package org.flowengine.workai.infrastructure.ai;

import java.util.ArrayList;
import java.util.List;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.WaChatProvider;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRateLimiter;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRetryExecutor;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayTimeoutPolicy;
import org.flowengine.workai.infrastructure.ai.gateway.LlmProtocolRegistry;
import org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol;
import org.flowengine.workai.infrastructure.ai.gateway.ProtocolRequest;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * OpenAI Chat Completions 兼容适配器（旧 /workai 链路），现委托给共享的弹性模型客户端，
 * 与 AI 平台网关获得同样的重试退避、限流与超时分级；消息仍按原样透传完整数组。
 *
 * <p>保留无参构造：既有 live 测试直接 {@code new WaOpenAiCompatibleChatProvider()} 使用
 * 默认弹性配置（不依赖 Spring 上下文）；生产由 Spring 注入共享的限流器/协议注册表。
 */
@Component
public class WaOpenAiCompatibleChatProvider implements WaChatProvider {

    private final ResilientModelClient client;
    private final WorkAiGatewayProperties gatewayProperties;

    /** 无 Spring 上下文时使用安全默认配置（供既有测试/脚本直接实例化） */
    public WaOpenAiCompatibleChatProvider() {
        WorkAiGatewayProperties defaults = new WorkAiGatewayProperties();
        OpenAiCompatibleProtocol protocol = new OpenAiCompatibleProtocol(defaults);
        this.client = new ResilientModelClient(
                new LlmProtocolRegistry(List.of(protocol)),
                new GatewayRateLimiter(defaults),
                GatewayRetryExecutor.from(defaults));
        this.gatewayProperties = defaults;
    }

    @Autowired
    public WaOpenAiCompatibleChatProvider(ResilientModelClient client, WorkAiGatewayProperties gatewayProperties) {
        this.client = client;
        this.gatewayProperties = gatewayProperties;
    }

    @Override
    public void stream(WaProviderConfig config, List<WaChatMessage> messages, int maxOutputTokens,
                       WaStreamListener listener) {
        if (config == null) {
            throw WaChatException.providerUnconfigured();
        }
        String baseUrl = WaHttpSupport.normalizeBaseUrl(config.baseUrl());
        if (!WaHttpSupport.isValidHttpUrl(baseUrl)) {
            throw new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED,
                    "模型地址不是合法的 http(s) 地址，请检查 base-url 配置");
        }
        GatewayTimeoutPolicy.Timeouts timeouts = GatewayTimeoutPolicy.resolve(
                gatewayProperties, config.timeoutSeconds(), config.modelKey());
        ProtocolRequest request = new ProtocolRequest(config.type(), baseUrl, config.apiKey(),
                config.modelKey(), timeouts.readTimeoutMs());
        List<ChatMessage> wire = new ArrayList<>();
        if (messages != null) {
            for (WaChatMessage message : messages) {
                wire.add(new ChatMessage(message.role().wireName(), message.content(), null, null, null, null));
            }
        }
        // 旧链路不传 temperature（保持上游默认），由协议层在 null 时省略该字段
        client.stream(request, wire, List.of(), maxOutputTokens, null, listener);
    }
}
