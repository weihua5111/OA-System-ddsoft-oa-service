package org.flowengine.studio.application.ai.generation;

import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 默认模型端口适配器验收（stub ModelGatewayInvocationPort，禁止真实上游调用）：
 * 端点路由/密钥引用解析/取消传播/截断与超时错误码分类/网关不可用显式失败。
 * 20261227-chenweihua
 */
@Tag("local")
class ModelGatewayStudioGenerationModelAdapterTest {

    private static final String SECRET_PROPERTY = "model.gateway.secret.studioaitest";

    private SysModelEndpointMapper endpointMapper;
    private SysModelEndpoint endpoint;

    @BeforeEach
    void setUp() {
        System.setProperty(SECRET_PROPERTY, "sk-test-000000000000");
        endpointMapper = mock(SysModelEndpointMapper.class);
        endpoint = new SysModelEndpoint();
        endpoint.setEndpointId(1L);
        endpoint.setTenantId("000000");
        endpoint.setCode("ep-a");
        endpoint.setProvider("openai");
        endpoint.setModel("gpt-x");
        endpoint.setCapabilities("[\"chat\"]");
        endpoint.setPriority(10);
        endpoint.setWeight(100);
        endpoint.setStatus("ACTIVE");
        endpoint.setApiKeyRef("secret://studioaitest");
        endpoint.setBaseUrl("https://model.example.com/v1");
    }

    @AfterEach
    void tearDown() {
        System.clearProperty(SECRET_PROPERTY);
    }

    @Test
    void invokesRankedEndpointThroughModelGatewayPortAndReportsUsage() {
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        List<ModelGatewayInvocationPort.InvocationRequest> captured = new ArrayList<>();
        ModelGatewayInvocationPort gateway = new ModelGatewayInvocationPort() {
            @Override
            public InvocationResult invoke(InvocationRequest request) {
                captured.add(request);
                return new InvocationResult("{\"nodes\":[]}", null, 11, 22, true, "stop");
            }
        };
        ModelGatewayStudioGenerationModelAdapter adapter = new ModelGatewayStudioGenerationModelAdapter(gateway, endpointMapper);
        AtomicReference<String> delta = new AtomicReference<>();

        StudioGenerationModelPort.GenerateResult result = adapter.generate(new StudioGenerationModelPort.GenerateRequest(
                "run-1", "000000", "EDIT_PAGE", null, "SYS-PROMPT", "USER-PROMPT", 2048, 0.2d,
                delta::set, new GenerationCancelToken()));

        assertEquals("{\"nodes\":[]}", result.content());
        assertEquals("ep-a:gpt-x", result.modelKey());
        assertEquals(11, result.promptTokens());
        assertEquals(22, result.completionTokens());
        assertEquals("stop", result.finishReason());
        assertEquals(1, captured.size());
        ModelGatewayInvocationPort.InvocationRequest sent = captured.get(0);
        assertEquals("ep-a", sent.endpointCode());
        assertEquals("gpt-x", sent.modelKey());
        assertEquals("chat", sent.capability());
        assertEquals(2048, sent.maxTokens());
        assertTrue(sent.prompt().contains("SYS-PROMPT"));
        assertTrue(sent.prompt().contains("USER-PROMPT"));
        assertTrue(sent.apiKey() != null && !sent.apiKey().isBlank(), "密钥经 secret:// 解析后传入网关，不落日志");
    }

    @Test
    void truncatedOutputAndTimeoutAreClassifiedAsUpstreamErrors() {
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        ModelGatewayStudioGenerationModelAdapter truncated = new ModelGatewayStudioGenerationModelAdapter(
                request -> new ModelGatewayInvocationPort.InvocationResult("{\"nodes\":[]}", null, 1, 1, true, "length"),
                endpointMapper);
        GenerationException.Upstream truncation = assertThrows(GenerationException.Upstream.class,
                () -> truncated.generate(request(new GenerationCancelToken())));
        assertEquals("MODEL_TRUNCATED", truncation.code());

        ModelGatewayStudioGenerationModelAdapter timeout = new ModelGatewayStudioGenerationModelAdapter(
                request -> {
                    throw new IllegalStateException("[AI_TIMEOUT] 上游请求超时");
                }, endpointMapper);
        GenerationException.Upstream timedOut = assertThrows(GenerationException.Upstream.class,
                () -> timeout.generate(request(new GenerationCancelToken())));
        assertEquals("MODEL_TIMEOUT", timedOut.code());
        assertTrue(timedOut.retryable());

        ModelGatewayStudioGenerationModelAdapter busy = new ModelGatewayStudioGenerationModelAdapter(
                request -> {
                    throw new IllegalStateException("[AI_BUSY] 限流");
                }, endpointMapper);
        GenerationException.Upstream rateLimited = assertThrows(GenerationException.Upstream.class,
                () -> busy.generate(request(new GenerationCancelToken())));
        assertEquals("MODEL_RATE_LIMITED", rateLimited.code());
    }

    @Test
    void streamsDeltasThroughModelGatewayListenerAndKeepsNonStreamingCallersCompatible() {
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        AtomicReference<ModelGatewayInvocationPort.InvocationRequest> sent = new AtomicReference<>();
        AtomicReference<Boolean> listenerCancelled = new AtomicReference<>();
        GenerationCancelToken token = new GenerationCancelToken();
        ModelGatewayInvocationPort gateway = new ModelGatewayInvocationPort() {
            @Override
            public InvocationResult invoke(InvocationRequest request) {
                throw new AssertionError("流式调用必须走 invoke(request, listener) 重载");
            }

            @Override
            public InvocationResult invoke(InvocationRequest request, StreamListener listener) {
                sent.set(request);
                listener.onEvent(ModelGatewayInvocationPort.StreamEvent.delta("{\"nodes\":"));
                listener.onEvent(ModelGatewayInvocationPort.StreamEvent.reasoning("ignored-reasoning"));
                listener.onEvent(ModelGatewayInvocationPort.StreamEvent.delta("[{\"type\":\"text\"}]}"));
                listener.onEvent(ModelGatewayInvocationPort.StreamEvent.done("stop", 12, 34));
                listenerCancelled.set(listener.cancelled());
                return new InvocationResult("{\"nodes\":[{\"type\":\"text\"}]}", null, 12, 34, true, "stop");
            }
        };
        ModelGatewayStudioGenerationModelAdapter adapter = new ModelGatewayStudioGenerationModelAdapter(gateway, endpointMapper);
        List<String> deltas = new ArrayList<>();

        StudioGenerationModelPort.GenerateResult result = adapter.generate(new StudioGenerationModelPort.GenerateRequest(
                "run-stream", "000000", "EDIT_PAGE", null, "SYS", "USER", 1024, 0.2d, deltas::add, token));

        assertTrue(sent.get().stream(), "调用网关时 stream=true 才会启用底层 SSE 增量回调");
        assertEquals("text", sent.get().responseFormat());
        assertEquals(List.of("{\"nodes\":", "[{\"type\":\"text\"}]}"), deltas, "delta 事件按顺序转发，reasoning 不透传");
        assertEquals("{\"nodes\":[{\"type\":\"text\"}]}", result.content());
        assertEquals(12, result.promptTokens());
        assertEquals(34, result.completionTokens());
        assertEquals("stop", result.finishReason());
        assertEquals(false, listenerCancelled.get());
    }

    @Test
    void doesNotFailoverOrReplayAfterDeltasWereEmitted() {
        SysModelEndpoint backup = new SysModelEndpoint();
        backup.setEndpointId(2L);
        backup.setTenantId("000000");
        backup.setCode("ep-b");
        backup.setProvider("openai");
        backup.setModel("gpt-y");
        backup.setCapabilities("[\"chat\"]");
        backup.setPriority(1);
        backup.setWeight(100);
        backup.setStatus("ACTIVE");
        backup.setApiKeyRef("secret://studioaitest");
        backup.setBaseUrl("https://model.example.com/v1");
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint, backup));
        List<String> calledCodes = new ArrayList<>();
        List<String> deltas = new ArrayList<>();
        ModelGatewayInvocationPort gateway = new ModelGatewayInvocationPort() {
            @Override
            public InvocationResult invoke(InvocationRequest request) {
                return invoke(request, null);
            }

            @Override
            public InvocationResult invoke(InvocationRequest request, StreamListener listener) {
                calledCodes.add(request.endpointCode());
                listener.onEvent(ModelGatewayInvocationPort.StreamEvent.delta("partial-json"));
                throw new IllegalStateException("upstream reset");
            }
        };
        ModelGatewayStudioGenerationModelAdapter adapter = new ModelGatewayStudioGenerationModelAdapter(gateway, endpointMapper);

        GenerationException.Upstream upstream = assertThrows(GenerationException.Upstream.class,
                () -> adapter.generate(new StudioGenerationModelPort.GenerateRequest(
                        "run-failover", "000000", "EDIT_PAGE", null, "SYS", "USER", 1024, 0.2d,
                        deltas::add, new GenerationCancelToken())));

        assertEquals(List.of("ep-a"), calledCodes, "已下发增量后不得切到下一端点重放");
        assertEquals(List.of("partial-json"), deltas);
        assertEquals("MODEL_UPSTREAM_ERROR", upstream.code());
        assertEquals(false, upstream.retryable(), "已下发部分内容后不允许自动重试");
    }

    @Test
    void streamListenerReflectsCancelToken() {
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        GenerationCancelToken token = new GenerationCancelToken();
        AtomicReference<ModelGatewayInvocationPort.StreamListener> captured = new AtomicReference<>();
        ModelGatewayInvocationPort gateway = new ModelGatewayInvocationPort() {
            @Override
            public InvocationResult invoke(InvocationRequest request) {
                return invoke(request, null);
            }

            @Override
            public InvocationResult invoke(InvocationRequest request, StreamListener listener) {
                captured.set(listener);
                token.cancel();
                // 取消后 listener.cancelled() 立即为 true，底层 SSE 读取据此提前停止
                if (!listener.cancelled()) {
                    throw new AssertionError("cancel token 未反映到 StreamListener.cancelled()");
                }
                throw new GenerationException.Cancelled("生成已取消");
            }
        };
        ModelGatewayStudioGenerationModelAdapter adapter = new ModelGatewayStudioGenerationModelAdapter(gateway, endpointMapper);

        assertThrows(GenerationException.Cancelled.class, () -> adapter.generate(new StudioGenerationModelPort.GenerateRequest(
                "run-cancel", "000000", "EDIT_PAGE", null, "SYS", "USER", 1024, 0.2d, null, token)));
        assertTrue(captured.get() != null);
    }

    @Test
    void mapsCancelledStreamAbortToCancelledNotUpstreamError() {
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        GenerationCancelToken token = new GenerationCancelToken();
        List<String> deltas = new ArrayList<>();
        ModelGatewayInvocationPort gateway = new ModelGatewayInvocationPort() {
            @Override
            public InvocationResult invoke(InvocationRequest request) {
                return invoke(request, null);
            }

            @Override
            public InvocationResult invoke(InvocationRequest request, StreamListener listener) {
                listener.onEvent(ModelGatewayInvocationPort.StreamEvent.delta("partial"));
                token.cancel();
                // 模拟真实网关 consumeSse：读取下一行前发现 listener.cancelled() → WaChatException.aborted()
                if (!listener.cancelled()) {
                    throw new AssertionError("cancel token 未反映到 StreamListener.cancelled()");
                }
                throw new IllegalStateException("[AI_ABORTED] 调用已取消");
            }
        };
        ModelGatewayStudioGenerationModelAdapter adapter =
                new ModelGatewayStudioGenerationModelAdapter(gateway, endpointMapper);

        assertThrows(GenerationException.Cancelled.class, () -> adapter.generate(
                new StudioGenerationModelPort.GenerateRequest("run-cancel-mid-stream", "000000", "EDIT_PAGE",
                        null, "SYS", "USER", 1024, 0.2d, deltas::add, token)));
        assertEquals(List.of("partial"), deltas, "取消前已下发的增量保留；取消后不得再归类为上游错误或重放");
    }

    @Test
    void cancelledTokenNeverInvokesGateway() {
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        ModelGatewayInvocationPort gateway = mock(ModelGatewayInvocationPort.class);
        ModelGatewayStudioGenerationModelAdapter adapter = new ModelGatewayStudioGenerationModelAdapter(gateway, endpointMapper);
        GenerationCancelToken token = new GenerationCancelToken();
        token.cancel();

        assertThrows(GenerationException.Cancelled.class, () -> adapter.generate(request(token)));
        verify(gateway, never()).invoke(any());
    }

    @Test
    void missingEndpointsOrGatewayFailsExplicitlyWithModelGatewayUnavailable() {
        when(endpointMapper.selectList(any())).thenReturn(List.of());
        ModelGatewayStudioGenerationModelAdapter noEndpoint = new ModelGatewayStudioGenerationModelAdapter(
                request -> new ModelGatewayInvocationPort.InvocationResult("x", null, 1, 1, true, "stop"),
                endpointMapper);
        GenerationException.Upstream unavailable = assertThrows(GenerationException.Upstream.class,
                () -> noEndpoint.generate(request(new GenerationCancelToken())));
        assertEquals("MODEL_GATEWAY_UNAVAILABLE", unavailable.code());

        ModelGatewayStudioGenerationModelAdapter noGateway =
                new ModelGatewayStudioGenerationModelAdapter((ModelGatewayInvocationPort) null, endpointMapper);
        GenerationException.Upstream missing = assertThrows(GenerationException.Upstream.class,
                () -> noGateway.generate(request(new GenerationCancelToken())));
        assertEquals("MODEL_GATEWAY_UNAVAILABLE", missing.code());
    }

    private static StudioGenerationModelPort.GenerateRequest request(GenerationCancelToken token) {
        return new StudioGenerationModelPort.GenerateRequest(
                "run-1", "000000", "EDIT_PAGE", null, "SYS", "USER", 1024, 0.2d, null, token);
    }
}
