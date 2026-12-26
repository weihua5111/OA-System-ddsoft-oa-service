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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 多端点故障转移与负载均衡集成测试（全桩、不联网）。 */
@Tag("local")
class ResilientModelClientFailoverTest {

    private static final class StubProtocol implements LlmProtocol {
        private final String type;
        private final AtomicInteger attempts = new AtomicInteger();
        private final List<String> seenKeys = new ArrayList<>();
        private RuntimeException failOnce;

        private StubProtocol(String type) {
            this.type = type;
        }

        @Override
        public String type() {
            return type;
        }

        @Override
        public StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                                   int maxTokens, Double temperature, WaStreamListener listener) {
            attempts.incrementAndGet();
            seenKeys.add(request.baseUrl());
            if (failOnce != null) {
                RuntimeException ex = failOnce;
                failOnce = null;
                throw ex;
            }
            return new StreamResult("ok", "", List.of(), new Usage(1, 1), "stop");
        }

        @Override
        public List<List<Float>> embed(ProtocolRequest request, List<String> inputs) {
            attempts.incrementAndGet();
            seenKeys.add(request.baseUrl());
            if (failOnce != null) {
                RuntimeException ex = failOnce;
                failOnce = null;
                throw ex;
            }
            return List.of(List.of(0.1f, 0.2f));
        }
    }

    private static ResilientModelClient client(StubProtocol protocol, WorkAiGatewayProperties props,
                                               EndpointHealthRegistry health, ModelEndpointSelector selector) {
        GatewayRetryExecutor executor = new GatewayRetryExecutor(0, 10, 100, 0.0, ms -> { }, () -> 0.5);
        return new ResilientModelClient(new LlmProtocolRegistry(List.of(protocol)),
                new GatewayRateLimiter(props, () -> 1000L), executor, selector, health);
    }

    private static ModelEndpoint ep(String key, int priority, int weight) {
        return new ModelEndpoint(key, "http://" + key + ".invalid", "k", "m1", "OPENAI_COMPATIBLE",
                5000, weight, priority);
    }

    @Test
    void 主端点失败后自动故障转移到备用端点并上报健康() {
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE");
        protocol.failOnce = GatewayRetryableException.retryableStatus(503, "模型服务返回 503", 0);
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setEndpointFailureThreshold(1);
        props.setEndpointCooldownMs(5000L);
        EndpointHealthRegistry health = new EndpointHealthRegistry(props, () -> 1000L);
        ResilientModelClient client = client(protocol, props, health, new ModelEndpointSelector());

        StreamResult result = client.stream(List.of(ep("primary", 200, 100), ep("backup", 100, 100)),
                List.of(ChatMessage.user("hi")), List.of(), 32, 0.3, null);

        assertEquals("ok", result.content());
        assertEquals(2, protocol.attempts.get());
        assertEquals("http://primary.invalid", protocol.seenKeys.get(0));
        assertEquals("http://backup.invalid", protocol.seenKeys.get(1));
        assertFalse(health.isAvailable("primary"), "失败端点进入熔断");
        assertTrue(health.isAvailable("backup"), "成功端点保持健康");
    }

    @Test
    void 熔断端点在后续请求中被跳过实现负载均衡() {
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE");
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setEndpointFailureThreshold(1);
        props.setEndpointCooldownMs(60_000L);
        EndpointHealthRegistry health = new EndpointHealthRegistry(props, () -> 1000L);
        health.recordFailure("primary");
        ResilientModelClient client = client(protocol, props, health, new ModelEndpointSelector());

        client.stream(List.of(ep("primary", 200, 100), ep("backup", 100, 100)),
                List.of(ChatMessage.user("hi")), List.of(), 32, 0.3, null);

        assertEquals(1, protocol.attempts.get());
        assertEquals("http://backup.invalid", protocol.seenKeys.get(0));
    }

    @Test
    void 全部端点失败时抛出最后错误且向量化保持降级语义() {
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE");
        protocol.failOnce = GatewayRetryableException.retryableStatus(503, "模型服务返回 503", 0);
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        EndpointHealthRegistry health = new EndpointHealthRegistry(props, () -> 1000L);
        ResilientModelClient client = client(protocol, props, health, new ModelEndpointSelector());

        WaChatException error = assertThrows(WaChatException.class,
                () -> client.stream(List.of(ep("only", 100, 100)),
                        List.of(ChatMessage.user("hi")), List.of(), 32, 0.3, null));
        assertSame(WaErrorCode.AI_UPSTREAM_ERROR, error.code());
        protocol.failOnce = GatewayRetryableException.retryableStatus(503, "模型服务返回 503", 0);
        assertTrue(client.embed(List.of(ep("only", 100, 100)), List.of("ping")).isEmpty());
    }

    @Test
    void 空端点列表明确拒绝且限流异常不被故障转移吞掉() {
        StubProtocol protocol = new StubProtocol("OPENAI_COMPATIBLE");
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setRateLimitMaxConcurrent(1);
        props.setRateLimitPerTenantMaxConcurrent(1);
        EndpointHealthRegistry health = new EndpointHealthRegistry(props, () -> 1000L);
        GatewayRateLimiter limiter = new GatewayRateLimiter(props, () -> 1000L);
        GatewayRetryExecutor executor = new GatewayRetryExecutor(0, 10, 100, 0.0, ms -> { }, () -> 0.5);
        ResilientModelClient client = new ResilientModelClient(new LlmProtocolRegistry(List.of(protocol)),
                limiter, executor, new ModelEndpointSelector(), health);

        assertThrows(WaChatException.class,
                () -> client.stream(List.of(), List.of(ChatMessage.user("hi")), List.of(), 32, 0.3, null));
        try (GatewayRateLimiter.Lease ignored = limiter.acquire("anonymous")) {
            GatewayRateLimitException busy = assertThrows(GatewayRateLimitException.class,
                    () -> client.stream(List.of(ep("a", 100, 100), ep("b", 100, 100)),
                            List.of(ChatMessage.user("hi")), List.of(), 32, 0.3, null));
            assertSame(WaErrorCode.AI_BUSY, busy.code());
        }
        assertEquals(0, protocol.attempts.get());
    }
}
