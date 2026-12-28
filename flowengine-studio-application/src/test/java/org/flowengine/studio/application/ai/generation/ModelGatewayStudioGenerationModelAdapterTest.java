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
