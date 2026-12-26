package org.flowengine.system.integration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.domain.SysModelUsage;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.system.service.impl.ModelGatewayActionService;
import org.flowengine.workai.infrastructure.ai.OpenAiCompatibleLlmGateway;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRateLimiter;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRetryExecutor;
import org.flowengine.workai.infrastructure.ai.gateway.LlmProtocolRegistry;
import org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Model Gateway 真实链路本地验证：真实执行 workai-infrastructure 的
 * OpenAiCompatibleLlmGateway / ResilientModelClient / OpenAiCompatibleProtocol，
 * 上游由本机 HttpServer 模拟（不访问外部模型，不需要模型凭据）。
 */
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ModelGatewayLocalStubIntegrationTest {

    private static final String SECRET_REF = "secret://model-gateway-local-test";
    private static final String SECRET_VALUE = "sk-local-stub-key";

    @Mock
    SysModelEndpointMapper endpointMapper;
    @Mock
    SysModelUsageMapper usageMapper;

    private HttpServer server;
    private ExecutorService serverExecutor;
    private MockedStatic<LoginHelper> loginStatic;
    private MockedStatic<TenantHelper> tenantStatic;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serverExecutor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "model-gateway-stub-server");
            t.setDaemon(true);
            return t;
        });
        server.setExecutor(serverExecutor);
        loginStatic = mockStatic(LoginHelper.class);
        tenantStatic = mockStatic(TenantHelper.class);
        LoginUser user = new LoginUser();
        user.setUserId(1L);
        user.setTenantId("000000");
        user.setMenuPermission(Set.of("system:config:edit", "system:config:list"));
        loginStatic.when(LoginHelper::getLoginUser).thenReturn(user);
        loginStatic.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(true);
        loginStatic.when(LoginHelper::getUserId).thenReturn(1L);
        tenantStatic.when(TenantHelper::getTenantId).thenReturn("000000");
        System.setProperty(ModelGatewaySecretResolver.SECRET_PROPERTY_PREFIX + "model-gateway-local-test", SECRET_VALUE);
    }

    @AfterEach
    void tearDown() {
        System.clearProperty(ModelGatewaySecretResolver.SECRET_PROPERTY_PREFIX + "model-gateway-local-test");
        if (loginStatic != null) loginStatic.close();
        if (tenantStatic != null) tenantStatic.close();
        if (server != null) server.stop(0);
        if (serverExecutor != null) serverExecutor.shutdownNow();
    }

    @Test
    void normalResponseDelegatesToRealGatewayAndRecordsMeasuredUsage() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respondSse(exchange, sse("pong-from-stub", 11, 7));
        });
        server.start();

        SysModelEndpoint endpoint = endpoint(1L, "cn-1", "CN", 100, 100000, SECRET_REF);
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        when(usageMapper.selectList(any())).thenReturn(List.of());

        ModelGatewayActionService service = service(defaultProps());
        Map<String, Object> out = service.invoke(Map.of(
                "capability", "chat", "prompt", "hello", "agentCode", "a1", "baseUrl", baseUrl()));

        assertEquals("cn-1", out.get("endpoint"));
        assertEquals(Boolean.FALSE, out.get("degraded"));
        assertEquals(Boolean.FALSE, out.get("stub"));
        assertEquals("live", out.get("mode"));
        assertEquals(Boolean.TRUE, out.get("measured"));
        assertEquals("pong-from-stub", out.get("output"));
        assertEquals(11, out.get("promptTokens"));
        assertEquals(7, out.get("completionTokens"));
        BigDecimal expectedCost = new BigDecimal("18").multiply(new BigDecimal("0.01"))
                .divide(new BigDecimal("1000"), 6, RoundingMode.HALF_UP);
        assertEquals(expectedCost, out.get("cost"));
        assertEquals("OPENAI_COMPATIBLE", out.get("protocol"));
        assertNotNull(out.get("latencyMs"));
        assertTrue(((Long) out.get("latencyMs")) >= 0L);
        assertEquals(List.of("cn-1:OK"), out.get("attempts"));
        assertEquals(1, hits.get());
        assertEquals("Bearer " + SECRET_VALUE, authorization.get());
        assertTrue(requestBody.get().contains("\"model\":\"stub-chat\""));
        assertTrue(requestBody.get().contains("\"stream\":true"));

        ArgumentCaptor<SysModelUsage> captor = ArgumentCaptor.forClass(SysModelUsage.class);
        verify(usageMapper).insert(captor.capture());
        SysModelUsage recorded = captor.getValue();
        assertEquals("cn-1", recorded.getEndpointCode());
        assertEquals("OK", recorded.getStatus());
        assertEquals(11, recorded.getPromptTokens());
        assertEquals(7, recorded.getCompletionTokens());
        assertEquals(expectedCost, recorded.getCost());
        assertEquals(out.get("latencyMs"), recorded.getLatencyMs());
    }

    @Test
    void retryExecutorRetriesRetryableStatusThenSucceeds() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            exchange.getRequestBody().readAllBytes();
            int n = hits.incrementAndGet();
            if (n <= 2) {
                respond(exchange, 500, "upstream-down");
            } else {
                respondSse(exchange, sse("recovered-after-retry", 3, 4));
            }
        });
        server.start();

        SysModelEndpoint endpoint = endpoint(1L, "cn-1", "CN", 100, 100000, SECRET_REF);
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        when(usageMapper.selectList(any())).thenReturn(List.of());

        WorkAiGatewayProperties props = defaultProps();
        props.setRetryMaxRetries(2);
        props.setRetryInitialBackoffMs(1);
        props.setRetryMaxBackoffMs(5);
        props.setRetryJitterRatio(0d);

        Map<String, Object> out = service(props).invoke(Map.of(
                "capability", "chat", "prompt", "hello", "baseUrl", baseUrl()));

        assertEquals(Boolean.FALSE, out.get("degraded"));
        assertEquals("cn-1", out.get("endpoint"));
        assertEquals("recovered-after-retry", out.get("output"));
        assertEquals(Boolean.TRUE, out.get("measured"));
        assertEquals(3, hits.get());
        assertEquals(List.of("cn-1:OK"), out.get("attempts"));
    }

    @Test
    void timeoutPolicyIsEnforcedAndDegradesWithoutRetry() throws Exception {
        AtomicInteger hits = new AtomicInteger();
        CountDownLatch requestArrived = new CountDownLatch(1);
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            requestArrived.countDown();
            try {
                exchange.getRequestBody().readAllBytes();
                Thread.sleep(1500);
                respondSse(exchange, sse("too-late", 1, 1));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException ignored) {
                // 客户端超时后断开连接，写响应失败属于预期
            }
        });
        server.start();

        SysModelEndpoint endpoint = endpoint(1L, "cn-1", "CN", 100, 100000, SECRET_REF);
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        when(usageMapper.selectList(any())).thenReturn(List.of());

        WorkAiGatewayProperties props = defaultProps();
        props.setReadTimeoutMs(150);
        props.setSlowReadTimeoutMs(150);

        long started = System.nanoTime();
        Map<String, Object> out = service(props).invoke(Map.of(
                "capability", "chat", "prompt", "hello", "baseUrl", baseUrl()));
        long elapsed = (System.nanoTime() - started) / 1_000_000L;

        assertEquals(Boolean.TRUE, out.get("degraded"));
        assertEquals("local-fallback", out.get("endpoint"));
        assertEquals("local-rules", out.get("fallback"));
        assertEquals("", out.get("output"));
        assertEquals(Boolean.FALSE, out.get("stub"));
        assertEquals(Boolean.FALSE, out.get("measured"));
        assertEquals("degraded_local_fallback", out.get("measurementReason"));
        assertEquals("AI_TIMEOUT", out.get("errorCode"));
        assertEquals(List.of("cn-1:TIMEOUT", "local-fallback:DEGRADED"), out.get("attempts"));
        // 客户端在 150ms 读超时先返回，服务端受理线程可能稍后才被调度；
        // 先确认这一条请求确实到达上游，再断言没有因超时发生重试，避免高负载下误读 hits=0。
        assertTrue(requestArrived.await(5, TimeUnit.SECONDS), "上游请求应在超时后仍被服务端受理");
        assertEquals(1, hits.get(), "超时不得触发重试");
        assertTrue(elapsed < 1000, "读超时应在 ~150ms 生效而不是等上游 1500ms，实际=" + elapsed);

        ArgumentCaptor<SysModelUsage> captor = ArgumentCaptor.forClass(SysModelUsage.class);
        verify(usageMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertEquals("FAILED", captor.getAllValues().get(0).getStatus());
        assertEquals("DEGRADED", captor.getAllValues().get(1).getStatus());
    }

    @Test
    void rateLimiterBlocksSecondCallAndDegradesBeforeHttp() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            respondSse(exchange, sse("ok-from-upstream", 5, 5));
        });
        server.start();

        SysModelEndpoint endpoint = endpoint(1L, "cn-1", "CN", 100, 100000, SECRET_REF);
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        when(usageMapper.selectList(any())).thenReturn(List.of());

        WorkAiGatewayProperties props = defaultProps();
        props.setRateLimitMaxRequestsPerMinute(1);

        ModelGatewayActionService service = service(props);
        Map<String, Object> first = service.invoke(Map.of(
                "capability", "chat", "prompt", "first", "baseUrl", baseUrl()));
        assertEquals("cn-1", first.get("endpoint"));
        assertEquals("ok-from-upstream", first.get("output"));
        assertEquals(1, hits.get());

        Map<String, Object> second = service.invoke(Map.of(
                "capability", "chat", "prompt", "second", "baseUrl", baseUrl()));

        assertEquals(Boolean.TRUE, second.get("degraded"));
        assertEquals("local-fallback", second.get("endpoint"));
        assertEquals("AI_BUSY", second.get("errorCode"));
        assertEquals(List.of("cn-1:RATE_LIMITED", "local-fallback:DEGRADED"), second.get("attempts"));
        assertEquals(1, hits.get(), "限流应在 HTTP 发出前拒绝");
    }

    @Test
    void unsupportedProtocolIsRejectedByRegistryBeforeHttp() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            respondSse(exchange, sse("should-not-arrive", 1, 1));
        });
        server.start();

        SysModelEndpoint endpoint = endpoint(1L, "cn-1", "CN", 100, 100000, SECRET_REF);
        when(endpointMapper.selectList(any())).thenReturn(List.of(endpoint));
        when(usageMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> out = service(defaultProps()).invoke(Map.of(
                "capability", "chat", "prompt", "hello", "baseUrl", baseUrl(), "protocol", "CUSTOM_PROTOCOL_X"));

        assertEquals(Boolean.TRUE, out.get("degraded"));
        assertEquals("AI_PROVIDER_UNCONFIGURED", out.get("errorCode"));
        assertEquals(List.of("cn-1:PROTOCOL_UNSUPPORTED", "local-fallback:DEGRADED"), out.get("attempts"));
        assertEquals(0, hits.get());
    }

    @Test
    void quotaExceededSkipsToNextEndpointWithRealCall() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            respondSse(exchange, sse("from-second-endpoint", 9, 6));
        });
        server.start();

        SysModelEndpoint exhausted = endpoint(1L, "cn-1", "CN", 200, 100, SECRET_REF);
        SysModelEndpoint available = endpoint(2L, "cn-2", "CN", 100, 100000, SECRET_REF);
        SysModelUsage used = usage("cn-1", 60, 40);
        when(endpointMapper.selectList(any())).thenReturn(List.of(exhausted, available));
        when(usageMapper.selectList(any())).thenReturn(List.of(used));

        Map<String, Object> out = service(defaultProps()).invoke(Map.of(
                "capability", "chat", "prompt", "hello", "baseUrl", baseUrl()));

        assertEquals("cn-2", out.get("endpoint"));
        assertEquals(Boolean.FALSE, out.get("degraded"));
        assertEquals("from-second-endpoint", out.get("output"));
        assertEquals(Boolean.TRUE, out.get("measured"));
        assertEquals(List.of("cn-1:QUOTA_EXCEEDED", "cn-2:OK"), out.get("attempts"));
        assertEquals(1, hits.get());
    }

    @Test
    void allQuotaExceededDegradesWithoutHttpCall() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            respondSse(exchange, sse("never", 1, 1));
        });
        server.start();

        SysModelEndpoint first = endpoint(1L, "cn-1", "CN", 200, 100, SECRET_REF);
        SysModelEndpoint second = endpoint(2L, "cn-2", "CN", 100, 100, SECRET_REF);
        when(endpointMapper.selectList(any())).thenReturn(List.of(first, second));
        when(usageMapper.selectList(any())).thenReturn(List.of(usage("cn-1", 100, 0), usage("cn-2", 0, 100)));

        Map<String, Object> out = service(defaultProps()).invoke(Map.of(
                "capability", "chat", "prompt", "hello", "baseUrl", baseUrl()));

        assertEquals(Boolean.TRUE, out.get("degraded"));
        assertEquals("local-fallback", out.get("endpoint"));
        assertEquals("local-rules", out.get("fallback"));
        assertEquals(List.of("cn-1:QUOTA_EXCEEDED", "cn-2:QUOTA_EXCEEDED", "local-fallback:DEGRADED"), out.get("attempts"));
        assertEquals(0, hits.get());
    }

    @Test
    void keyResolutionFailureNeverSendsRequestAndReportsReadableCode() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            hits.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            respondSse(exchange, sse("never", 1, 1));
        });
        server.start();

        SysModelEndpoint envMissing = endpoint(1L, "cn-1", "CN", 200, 100000, "env://MODEL_GATEWAY_TEST_MISSING_KEY_ENV");
        SysModelEndpoint secretMissing = endpoint(2L, "cn-2", "CN", 100, 100000, "secret://model-gateway-missing-secret");
        when(endpointMapper.selectList(any())).thenReturn(List.of(envMissing, secretMissing));
        when(usageMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> out = service(defaultProps()).invoke(Map.of(
                "capability", "chat", "prompt", "hello", "baseUrl", baseUrl()));

        assertEquals(Boolean.TRUE, out.get("degraded"));
        assertEquals("local-fallback", out.get("endpoint"));
        assertEquals("MODEL_SECRET_RESOLVE_FAILED", out.get("errorCode"));
        assertTrue(String.valueOf(out.get("errorMessage")).contains("MODEL_SECRET_RESOLVE_FAILED"));
        assertEquals(List.of("cn-1:KEY_RESOLVE_FAILED", "cn-2:KEY_RESOLVE_FAILED", "local-fallback:DEGRADED"),
                out.get("attempts"));
        assertEquals(2, ((List<?>) out.get("errors")).size());
        assertEquals(0, hits.get(), "密钥解析失败时不得发出任何上游请求");
        assertFalse(String.valueOf(out.get("errorMessage")).contains(SECRET_VALUE));
    }

    private ModelGatewayActionService service(WorkAiGatewayProperties props) {
        OpenAiCompatibleProtocol protocol = new OpenAiCompatibleProtocol(props);
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(protocol));
        GatewayRateLimiter rateLimiter = new GatewayRateLimiter(props);
        GatewayRetryExecutor retryExecutor = new GatewayRetryExecutor(
                props.getRetryMaxRetries(),
                Math.max(1L, props.getRetryInitialBackoffMs()),
                Math.max(1L, props.getRetryMaxBackoffMs()),
                props.getRetryJitterRatio(),
                millis -> { },
                () -> 0.0d);
        ResilientModelClient client = new ResilientModelClient(registry, rateLimiter, retryExecutor);
        OpenAiCompatibleLlmGateway gateway = new OpenAiCompatibleLlmGateway(client, props);
        WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter(gateway);
        return new ModelGatewayActionService(endpointMapper, usageMapper, adapter);
    }

    private static WorkAiGatewayProperties defaultProps() {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setRetryMaxRetries(2);
        props.setRetryInitialBackoffMs(1);
        props.setRetryMaxBackoffMs(5);
        props.setRetryJitterRatio(0d);
        props.setRateLimitMaxConcurrent(16);
        props.setRateLimitPerTenantMaxConcurrent(4);
        props.setRateLimitMaxRequestsPerMinute(120);
        props.setReadTimeoutMs(2000);
        props.setSlowReadTimeoutMs(2000);
        return props;
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    private static SysModelEndpoint endpoint(Long id, String code, String region, int priority, int quota, String apiKeyRef) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id); e.setTenantId("000000"); e.setCode(code); e.setProvider("openai"); e.setModel("stub-chat");
        e.setCapabilities("[\"chat\"]"); e.setStatus("ACTIVE"); e.setDataRegion(region); e.setPriority(priority);
        e.setApiKeyRef(apiKeyRef); e.setQuotaTokens(quota); e.setCostPer1k(new BigDecimal("0.01"));
        return e;
    }

    private static SysModelUsage usage(String endpointCode, int promptTokens, int completionTokens) {
        SysModelUsage u = new SysModelUsage();
        u.setTenantId("000000"); u.setEndpointCode(endpointCode); u.setStatus("OK");
        u.setPromptTokens(promptTokens); u.setCompletionTokens(completionTokens);
        return u;
    }

    private static String sse(String content, int promptTokens, int completionTokens) {
        return "data: {\"choices\":[{\"delta\":{\"content\":\"" + content + "\"},\"finish_reason\":null}]}\n\n"
                + "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":"
                + promptTokens + ",\"completion_tokens\":" + completionTokens + "}}\n\n"
                + "data: [DONE]\n\n";
    }

    private static void respondSse(HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
