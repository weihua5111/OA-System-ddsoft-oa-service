package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.model.ai.AiModels;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 复用既有 OpenAI 兼容网关的适配器：把系统端点配置映射为 workai 的
 * {@link AiModels.ModelConnection}，再通过既有 {@link AiLlmGateway} 端口调用。
 *
 * <p>不新建第二套 HTTP 客户端、不复制重试/限流/超时/协议逻辑：
 * 生产环境注入的 Bean 是 workai-infrastructure 的 {@code OpenAiCompatibleLlmGateway}，
 * 其内部经 {@code ResilientModelClient} 统一施加协议选择、限流、重试退避与超时分级。
 * 若当前上下文没有可用的网关实现，明确抛出 {@code MODEL_GATEWAY_UNAVAILABLE}，绝不回显。
 *
 * <p>20261227-chenweihua（STUDIO-AI-07）：透传 system / messages(images) / tools /
 * responseFormat / stream / timeoutMs，返回 toolCalls 与 finishReason；旧单 prompt 调用保持兼容。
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
                        c.modelKey(), c.protocolType(), c.timeoutMs() > 0 ? c.timeoutMs() : 120_000L,
                        c.weight(), c.priority()))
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
        return invoke(request, null);
    }

    @Override
    public InvocationResult invoke(InvocationRequest request, StreamListener listener) {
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

        List<AiLlmGateway.ChatMessage> messages = toGatewayMessages(request);
        List<AiLlmGateway.ToolSpec> tools = toGatewayTools(request);
        AiLlmGateway.StreamOptions options = new AiLlmGateway.StreamOptions(
                request.responseFormat(), request.responseSchema(),
                request.timeoutMs() > 0 ? request.timeoutMs() : null);

        AtomicReference<WaUsage> usageRef = new AtomicReference<>();
        WaStreamListener waListener = null;
        if (listener != null && request.stream()) {
            waListener = new WaStreamListener() {
                @Override
                public void onDelta(String text) {
                    listener.onEvent(StreamEvent.delta(text));
                }

                @Override
                public void onReasoning(String text) {
                    listener.onEvent(StreamEvent.reasoning(text));
                }

                @Override
                public void onUsage(WaUsage usage) {
                    usageRef.set(usage);
                }

                @Override
                public void onDone(String finishReason) {
                    WaUsage u = usageRef.get();
                    listener.onEvent(StreamEvent.done(finishReason,
                            u == null ? 0 : Math.max(0, u.promptTokens()),
                            u == null ? 0 : Math.max(0, u.completionTokens())));
                }

                @Override
                public boolean cancelled() {
                    return listener.cancelled() || Thread.currentThread().isInterrupted();
                }
            };
        }

        AiLlmGateway.StreamResult result = gateway.stream(
                connection,
                messages,
                tools,
                request.maxTokens(),
                request.temperature(),
                options,
                waListener);
        AiLlmGateway.Usage usage = result.usage();
        int promptTokens = usage == null ? 0 : Math.max(0, usage.promptTokens());
        int completionTokens = usage == null ? 0 : Math.max(0, usage.completionTokens());
        List<ToolCall> toolCalls = result.toolCalls() == null ? List.of()
                : result.toolCalls().stream()
                        .map(tc -> new ToolCall(tc.id(), tc.name(), tc.arguments()))
                        .toList();
        return new InvocationResult(
                result.content() == null ? "" : result.content(),
                result.reasoning(),
                promptTokens,
                completionTokens,
                promptTokens > 0 || completionTokens > 0,
                result.finishReason(),
                toolCalls);
    }

    /** 20261227-chenweihua：system + messages（user.images 透传）或旧单 prompt 回落。 */
    private List<AiLlmGateway.ChatMessage> toGatewayMessages(InvocationRequest request) {
        List<AiLlmGateway.ChatMessage> out = new ArrayList<>();
        if (request.system() != null) {
            out.add(AiLlmGateway.ChatMessage.system(request.system()));
        }
        if (request.messages() != null && !request.messages().isEmpty()) {
            for (ChatMessage m : request.messages()) {
                String role = m.role() == null ? "user" : m.role().trim().toLowerCase(Locale.ROOT);
                String content = m.content() == null ? "" : m.content();
                switch (role) {
                    case "system" -> out.add(AiLlmGateway.ChatMessage.system(content));
                    case "assistant" -> out.add(AiLlmGateway.ChatMessage.assistant(
                            m.content(), m.reasoning(), toGatewayToolCalls(m.toolCalls())));
                    case "tool" -> out.add(AiLlmGateway.ChatMessage.tool(m.toolCallId(), content));
                    default -> out.add(AiLlmGateway.ChatMessage.user(content, m.images()));
                }
            }
        } else {
            out.add(AiLlmGateway.ChatMessage.user(request.prompt() == null ? "" : request.prompt()));
        }
        return out;
    }

    private List<AiLlmGateway.ToolCall> toGatewayToolCalls(List<ToolCall> toolCalls) {
        if (toolCalls == null || toolCalls.isEmpty()) {
            return null;
        }
        return toolCalls.stream()
                .map(tc -> new AiLlmGateway.ToolCall(tc.id(), tc.name(), tc.arguments()))
                .toList();
    }

    private List<AiLlmGateway.ToolSpec> toGatewayTools(InvocationRequest request) {
        if (request.tools() == null || request.tools().isEmpty()) {
            return List.of();
        }
        return request.tools().stream()
                .map(t -> new AiLlmGateway.ToolSpec(t.name(), t.description(), t.parametersJson()))
                .toList();
    }
}
