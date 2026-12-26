package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.domain.model.ai.AiModels;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 复用既有 OpenAI 兼容网关的适配器：把系统端点配置映射为 workai 的
 * {@link AiModels.ModelConnection}，再通过既有 {@link AiLlmGateway} 端口调用。
 *
 * <p>不新建第二套 HTTP 客户端、不复制重试/限流/超时/协议逻辑：
 * 生产环境注入的 Bean 是 workai-infrastructure 的 {@code OpenAiCompatibleLlmGateway}，
 * 其内部经 {@code ResilientModelClient} 统一施加协议选择、限流、重试退避与超时分级。
 * 若当前上下文没有可用的网关实现，明确抛出 {@code MODEL_GATEWAY_UNAVAILABLE}，绝不回显。
 */
@Component
public class WorkAiModelGatewayAdapter implements ModelGatewayInvocationPort {

    private final AiLlmGateway gateway;

    @Autowired
    public WorkAiModelGatewayAdapter(ObjectProvider<AiLlmGateway> gatewayProvider) {
        this(gatewayProvider == null ? null : gatewayProvider.getIfAvailable());
    }

    public WorkAiModelGatewayAdapter(AiLlmGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public List<String> rankEndpoints(List<InvocationRequest> candidates) {
        if (gateway == null || candidates == null || candidates.isEmpty()) {
            return candidates == null ? List.of()
                    : candidates.stream().map(InvocationRequest::endpointCode).toList();
        }
        List<AiLlmGateway.EndpointCandidate> mapped = candidates.stream()
                .map(c -> new AiLlmGateway.EndpointCandidate(c.endpointCode(), c.baseUrl(), c.apiKey(),
                        c.modelKey(), c.protocolType(), 120_000L, c.weight(), c.priority()))
                .toList();
        return gateway.rankEndpoints(mapped);
    }

    @Override
    public void reportEndpointHealth(String endpointCode, boolean success) {
        if (gateway != null) {
            gateway.reportEndpointHealth(endpointCode, success);
        }
    }

    @Override
    public InvocationResult invoke(InvocationRequest request) {
        if (gateway == null) {
            throw new ServiceException("[MODEL_GATEWAY_UNAVAILABLE] 未找到可用的 OpenAI 兼容模型网关实现，拒绝回显伪成功");
        }
        AiModels.Provider provider = new AiModels.Provider(
                request.endpointId(),
                request.endpointCode(),
                request.endpointProvider(),
                request.protocolType(),
                request.baseUrl(),
                "****",
                0,
                0,
                "ACTIVE",
                request.priority(),
                null);
        AiModels.ProviderWithKey withKey = new AiModels.ProviderWithKey(provider, request.apiKey());
        String modelType = request.capability() == null || request.capability().isBlank()
                ? "chat" : request.capability();
        AiModels.Model model = new AiModels.Model(
                request.endpointId(),
                request.endpointId(),
                request.endpointCode(),
                request.modelKey(),
                request.modelKey(),
                modelType,
                null,
                0,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                "N",
                "ACTIVE",
                0,
                null);
        AiModels.ModelConnection connection = new AiModels.ModelConnection(withKey, model);
        AiLlmGateway.StreamResult result = gateway.stream(
                connection,
                List.of(AiLlmGateway.ChatMessage.user(request.prompt())),
                List.of(),
                request.maxTokens(),
                request.temperature(),
                null);
        AiLlmGateway.Usage usage = result.usage();
        int promptTokens = usage == null ? 0 : Math.max(0, usage.promptTokens());
        int completionTokens = usage == null ? 0 : Math.max(0, usage.completionTokens());
        return new InvocationResult(
                result.content() == null ? "" : result.content(),
                result.reasoning(),
                promptTokens,
                completionTokens,
                promptTokens > 0 || completionTokens > 0,
                result.finishReason());
    }
}
