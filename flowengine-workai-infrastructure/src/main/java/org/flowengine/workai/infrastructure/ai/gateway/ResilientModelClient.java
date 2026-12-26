package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.List;
import java.util.Set;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 弹性模型调用客户端：协议选择 → 限流 → 重试退避 → 单次协议调用；
 * 多端点模式下额外叠加平滑加权负载均衡、健康度熔断与故障转移。
 *
 * <p>新增协议只需注册 {@link LlmProtocol}，自动获得限流/重试/超时能力。
 * 限流超限抛 {@link GatewayRateLimitException}（AI_BUSY）；不可重试错误原样抛
 * {@link WaChatException}；向量化保留既有「失败降级为空列表」语义（限流仍明确抛出）。
 */
@Slf4j
@Component
public class ResilientModelClient {

    private final LlmProtocolRegistry protocols;
    private final GatewayRateLimiter rateLimiter;
    private final GatewayRetryExecutor retryExecutor;
    private final ModelEndpointSelector selector;
    private final EndpointHealthRegistry health;

    @Autowired
    public ResilientModelClient(LlmProtocolRegistry protocols, GatewayRateLimiter rateLimiter,
                                WorkAiGatewayProperties props, ModelEndpointSelector selector,
                                EndpointHealthRegistry health) {
        this(protocols, rateLimiter, GatewayRetryExecutor.from(props), selector, health);
    }

    public ResilientModelClient(LlmProtocolRegistry protocols, GatewayRateLimiter rateLimiter,
                                GatewayRetryExecutor retryExecutor) {
        this(protocols, rateLimiter, retryExecutor, new ModelEndpointSelector(),
                new EndpointHealthRegistry(new WorkAiGatewayProperties()));
    }

    public ResilientModelClient(LlmProtocolRegistry protocols, GatewayRateLimiter rateLimiter,
                                GatewayRetryExecutor retryExecutor, ModelEndpointSelector selector,
                                EndpointHealthRegistry health) {
        this.protocols = protocols;
        this.rateLimiter = rateLimiter;
        this.retryExecutor = retryExecutor;
        this.selector = selector;
        this.health = health;
    }

    /** 已注册协议类型集合，供模型服务页校验厂商协议与接口层展示可选项 */
    public Set<String> supportedProtocols() {
        return protocols.supportedTypes();
    }

    /** 端点健康快照（供运维监控，不含密钥） */
    public EndpointHealthRegistry health() {
        return health;
    }

    public ModelEndpointSelector selector() {
        return selector;
    }

    public StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                               int maxTokens, Double temperature, WaStreamListener listener) {
        LlmProtocol protocol = protocols.resolve(request.protocolType());
        try (GatewayRateLimiter.Lease ignored = rateLimiter.acquireCurrentTenant()) {
            return retryExecutor.execute(
                    () -> protocol.stream(request, messages, tools, maxTokens, temperature, listener),
                    () -> listener != null && listener.cancelled());
        }
    }

    /**
     * 多端点流式调用：按优先级与权重轮询排序，单端点重试耗尽后自动故障转移到下一个健康端点。
     * 限流与取消立即冒泡，不做无意义的转移。
     */
    public StreamResult stream(List<ModelEndpoint> endpoints, List<ChatMessage> messages, List<ToolSpec> tools,
                               int maxTokens, Double temperature, WaStreamListener listener) {
        if (endpoints == null || endpoints.isEmpty()) {
            throw new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED, "未配置可用的模型端点");
        }
        List<ModelEndpoint> ordered = selector.order(endpoints, health);
        try (GatewayRateLimiter.Lease ignored = rateLimiter.acquireCurrentTenant()) {
            WaChatException last = null;
            for (ModelEndpoint endpoint : ordered) {
                LlmProtocol protocol;
                try {
                    protocol = protocols.resolve(endpoint.protocolType());
                } catch (WaChatException e) {
                    health.recordFailure(endpoint.endpointKey());
                    last = e;
                    continue;
                }
                try {
                    StreamResult result = retryExecutor.execute(
                            () -> protocol.stream(endpoint.toProtocolRequest(), messages, tools, maxTokens,
                                    temperature, listener),
                            () -> listener != null && listener.cancelled());
                    health.recordSuccess(endpoint.endpointKey());
                    return result;
                } catch (GatewayRateLimitException e) {
                    throw e;
                } catch (WaChatException e) {
                    if (e.code() == WaErrorCode.AI_ABORTED) {
                        throw e;
                    }
                    health.recordFailure(endpoint.endpointKey());
                    last = e;
                    log.warn("[WorkAi] 端点 {} 调用失败，尝试故障转移：{}", endpoint.endpointKey(),
                            WaHttpSupport.truncate(WaHttpSupport.sanitizeMessage(e.getMessage()), 200));
                }
            }
            throw last != null ? last
                    : new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "所有模型端点均不可用");
        }
    }

    public List<List<Float>> embed(ProtocolRequest request, List<String> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }
        LlmProtocol protocol = protocols.resolve(request.protocolType());
        try (GatewayRateLimiter.Lease ignored = rateLimiter.acquireCurrentTenant()) {
            try {
                return retryExecutor.execute(() -> protocol.embed(request, inputs), () -> false);
            } catch (GatewayRateLimitException e) {
                throw e;
            } catch (RuntimeException e) {
                // 既有契约：向量化失败不阻断主流程（调用方按空向量降级），限流除外
                String safeMessage = e instanceof WaChatException
                        ? WaHttpSupport.sanitizeMessage(e.getMessage())
                        : e.getClass().getSimpleName();
                log.warn("[WorkAi] 向量化失败，降级为空结果：{}", WaHttpSupport.truncate(safeMessage, 200));
                return List.of();
            }
        }
    }

    /** 多端点向量化：逐个端点故障转移，全部失败时按既有契约降级为空列表 */
    public List<List<Float>> embed(List<ModelEndpoint> endpoints, List<String> inputs) {
        if (inputs == null || inputs.isEmpty() || endpoints == null || endpoints.isEmpty()) {
            return List.of();
        }
        List<ModelEndpoint> ordered = selector.order(endpoints, health);
        try (GatewayRateLimiter.Lease ignored = rateLimiter.acquireCurrentTenant()) {
            for (ModelEndpoint endpoint : ordered) {
                LlmProtocol protocol;
                try {
                    protocol = protocols.resolve(endpoint.protocolType());
                } catch (WaChatException e) {
                    health.recordFailure(endpoint.endpointKey());
                    continue;
                }
                try {
                    List<List<Float>> result = retryExecutor.execute(
                            () -> protocol.embed(endpoint.toProtocolRequest(), inputs), () -> false);
                    if (result != null && !result.isEmpty()) {
                        health.recordSuccess(endpoint.endpointKey());
                        return result;
                    }
                    health.recordFailure(endpoint.endpointKey());
                } catch (GatewayRateLimitException e) {
                    throw e;
                } catch (RuntimeException e) {
                    health.recordFailure(endpoint.endpointKey());
                    String safeMessage = e instanceof WaChatException
                            ? WaHttpSupport.sanitizeMessage(e.getMessage())
                            : e.getClass().getSimpleName();
                    log.warn("[WorkAi] 端点 {} 向量化失败，尝试故障转移：{}", endpoint.endpointKey(),
                            WaHttpSupport.truncate(safeMessage, 200));
                }
            }
            return List.of();
        }
    }
}
