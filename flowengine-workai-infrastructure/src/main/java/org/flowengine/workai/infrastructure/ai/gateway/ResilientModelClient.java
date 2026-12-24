package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.List;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.flowengine.workai.infrastructure.support.WaHttpSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 弹性模型调用客户端：协议选择 → 限流 → 重试退避 → 单次协议调用。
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

    @Autowired
    public ResilientModelClient(LlmProtocolRegistry protocols, GatewayRateLimiter rateLimiter,
                                WorkAiGatewayProperties props) {
        this(protocols, rateLimiter, GatewayRetryExecutor.from(props));
    }

    public ResilientModelClient(LlmProtocolRegistry protocols, GatewayRateLimiter rateLimiter,
                                GatewayRetryExecutor retryExecutor) {
        this.protocols = protocols;
        this.rateLimiter = rateLimiter;
        this.retryExecutor = retryExecutor;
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
}
