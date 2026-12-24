package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.AiLlmGateway.Usage;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 弹性客户端集成测试（全桩、不联网）：协议选择、重试退避、4xx 不重试、限流异常透传。
 */
@Tag("local")
class ResilientModelClientTest {

    private static final ProtocolRequest REQUEST = new ProtocolRequest(
            "OPENAI_COMPATIBLE", "http://stub.invalid/v1", "sk-stub-not-real", "stub-model", 5000);

    private static final class StubProtocol implements LlmProtocol {
        private final String type;
        private final List<RuntimeException> failures = new ArrayList<>();
        private final AtomicInteger attempts = new AtomicInteger();

        private StubProtocol(String type, RuntimeException... failures) {
            this.type = type;
            this.failures.addAll(List.of(failures));
        }

        @Override
        public String type() {
            return type;
        }

        @Override
        public StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                                   int maxTokens, Double temperature, WaStreamListener listener) {
            int attempt = attempts.getAndIncrement();
            if (attempt < failures.size()) {
                throw failures.get(attempt);
            }
            return new StreamResult("ok", "", List.of(), new Usage(1, 2), "stop");
        }

        @Override
        public List<List<Float>> embed(ProtocolRequest request, List<String> inputs) {
            int attempt = attempts.getAndIncrement();
            if (attempt < failures.size()) {
                throw failures.get(attempt);
            }
            return List.of(List.of(0.1f, 0.2f));
        }
    }

    private static ResilientModelClient client(LlmProtocol protocol, WorkAiGatewayProperties props,
                                               List<Long> sleeps, int maxRetries) {
        GatewayRetryExecutor executor = new GatewayRetryExecutor(maxRetries, 10, 100, 0.0, sleeps::add, () -> 0.5);
        return new ResilientModelClient(new LlmProtocolRegistry(List.of(protocol)),
                new GatewayRateLimiter(props, () -> 1000L), executor);
    }

    @Test
    void 可重试错误经重试退避后成功返回() {
        List<Long> sleeps = new ArrayList<>();
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE",
                GatewayRetryableException.retryableStatus(429, "模型服务返回 429", 0),
                GatewayRetryableException.retryableStatus(502, "模型服务返回 502", 0));
        ResilientModelClient client = client(protocol, new WorkAiGatewayProperties(), sleeps, 2);

        StreamResult result = client.stream(REQUEST, List.of(ChatMessage.user("hi")), List.of(), 16,
                0.7, null);

        assertEquals("ok", result.content());
        assertEquals(3, protocol.attempts.get());
        assertEquals(List.of(10L, 20L), sleeps);
    }

    @Test
    void 不可重试错误不重试且限流超限抛可识别异常() {
        List<Long> sleeps = new ArrayList<>();
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE",
                new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, "模型服务返回 400：bad request"));
        ResilientModelClient client = client(protocol, new WorkAiGatewayProperties(), sleeps, 2);

        WaChatException error = assertThrows(WaChatException.class,
                () -> client.stream(REQUEST, List.of(ChatMessage.user("hi")), List.of(), 16, 0.7, null));
        assertSame(WaErrorCode.AI_UPSTREAM_ERROR, error.code());
        assertEquals(1, protocol.attempts.get());
        assertTrue(sleeps.isEmpty());

        WorkAiGatewayProperties limited = new WorkAiGatewayProperties();
        limited.setRateLimitMaxConcurrent(1);
        limited.setRateLimitPerTenantMaxConcurrent(1);
        GatewayRateLimiter limiter = new GatewayRateLimiter(limited, () -> 1000L);
        ResilientModelClient limitedClient = new ResilientModelClient(
                new LlmProtocolRegistry(List.of(new StubProtocol("OPENAI_COMPATIBLE"))),
                limiter,
                new GatewayRetryExecutor(0, 10, 100, 0.0, sleeps::add, () -> 0.5));
        GatewayRateLimiter.Lease hold = limiter.acquire("anonymous");
        GatewayRateLimitException busy = assertThrows(GatewayRateLimitException.class,
                () -> limitedClient.stream(REQUEST, List.of(ChatMessage.user("hi")), List.of(), 16, 0.7, null));
        assertSame(WaErrorCode.AI_BUSY, busy.code());
        hold.close();
        assertEquals("ok", limitedClient.stream(REQUEST, List.of(ChatMessage.user("hi")), List.of(), 16, 0.7, null).content());
    }

    @Test
    void 未注册的协议类型明确拒绝而不是静默回落() {
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE");
        ResilientModelClient client = client(protocol, new WorkAiGatewayProperties(), new ArrayList<>(), 2);
        ProtocolRequest unknown = new ProtocolRequest("ANTHROPIC", "https://stub.invalid", "k", "m", 5000);

        WaChatException error = assertThrows(WaChatException.class,
                () -> client.stream(unknown, List.of(ChatMessage.user("hi")), List.of(), 16, 0.7, null));

        assertSame(WaErrorCode.AI_PROVIDER_UNCONFIGURED, error.code());
        assertTrue(error.getMessage().contains("暂不支持的模型协议"));
        assertEquals(0, protocol.attempts.get());
    }

    @Test
    void 向量化可重试失败耗尽后降级为空列表() {
        List<Long> sleeps = new ArrayList<>();
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE",
                GatewayRetryableException.retryableStatus(503, "模型服务返回 503", 0),
                GatewayRetryableException.retryableStatus(503, "模型服务返回 503", 0));
        ResilientModelClient client = client(protocol, new WorkAiGatewayProperties(), sleeps, 1);

        assertTrue(client.embed(REQUEST, List.of("ping")).isEmpty());
        assertEquals(2, protocol.attempts.get());
    }
}
