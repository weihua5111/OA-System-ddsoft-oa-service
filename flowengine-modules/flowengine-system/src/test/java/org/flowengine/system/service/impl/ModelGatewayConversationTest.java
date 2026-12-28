package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.domain.SysModelUsage;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationRequest;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationResult;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamEvent;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamListener;
import org.flowengine.system.integration.ModelGatewayInvocationPort.ToolCall;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua（STUDIO-AI-07）：ModelGateway 对话式/多模态/结构化输出/VISION 路由与主备故障转移单测。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ModelGatewayConversationTest {

    @Mock
    SysModelEndpointMapper endpointMapper;
    @Mock
    SysModelUsageMapper usageMapper;

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private SysModelEndpoint endpoint(Long id, String code, String model, String capabilities, int priority) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id);
        e.setTenantId("000000");
        e.setCode(code);
        e.setProvider("aliyun-dashscope");
        e.setModel(model);
        e.setCapabilities(capabilities);
        e.setStatus("ACTIVE");
        e.setDataRegion("CN");
        e.setPriority(priority);
        e.setWeight(100);
        e.setApiKeyRef("secret://vision-test-key");
        e.setBaseUrl("http://127.0.0.1:1/v1");
        e.setQuotaTokens(1000000);
        e.setCostPer1k(new BigDecimal("0.01"));
        return e;
    }

    @Test
    void visionFailsOverToBackupOnTimeoutRateLimitAndUpstreamErrorAndRecordsActualModel() {
        System.setProperty("model.gateway.secret.vision-test-key", "sk-vision-test");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            SysModelEndpoint chat = endpoint(20L, "chat-1", "deepseek-v4.1-flash-1214", "[\"chat\"]", 300);
            SysModelEndpoint primary = endpoint(10L, "vision-primary", "deepseek-v4.1-flash-1214", "[\"vision\"]", 200);
            SysModelEndpoint backup = endpoint(11L, "vision-backup", "qwen3.8-flash", "[\"vision\"]", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(chat, primary, backup));
            when(usageMapper.selectList(any())).thenReturn(List.of());

            Map<WaErrorCode, String> failures = new LinkedHashMap<>();
            failures.put(WaErrorCode.AI_TIMEOUT, "TIMEOUT");
            failures.put(WaErrorCode.AI_BUSY, "RATE_LIMITED");
            failures.put(WaErrorCode.AI_UPSTREAM_ERROR, "FAILED");
            for (Map.Entry<WaErrorCode, String> failure : failures.entrySet()) {
                AtomicReference<InvocationRequest> seen = new AtomicReference<>();
                ModelGatewayInvocationPort port = new ModelGatewayInvocationPort() {
                    @Override
                    public InvocationResult invoke(InvocationRequest req) {
                        seen.set(req);
                        if ("vision-primary".equals(req.endpointCode())) {
                            throw new WaChatException(failure.getKey(), "上游失败-" + failure.getKey());
                        }
                        return new InvocationResult("vision-ok", null, 10, 5, true, "stop");
                    }
                };
                ModelGatewayActionService service = new ModelGatewayActionService(endpointMapper, usageMapper, port);
                Map<String, Object> out = service.invoke(Map.of("capability", "vision", "prompt", "描述图片"));

                assertEquals("vision", seen.get().capability());
                assertEquals("vision-backup", out.get("endpoint"));
                assertEquals(Boolean.FALSE, out.get("degraded"));
                assertEquals("qwen3.8-flash", out.get("model"));
                assertEquals("qwen3.8-flash", out.get("actualModel"));
                assertEquals("vision-ok", out.get("output"));
                assertEquals("vision-ok", out.get("content"));
                assertEquals(List.of("vision-primary:" + failure.getValue(), "vision-backup:OK"), out.get("attempts"));
                assertFalse(((List<?>) out.get("attempts")).stream().anyMatch(a -> String.valueOf(a).startsWith("chat-1")));
            }
        } finally {
            System.clearProperty("model.gateway.secret.vision-test-key");
        }
    }

    @Test
    void visionWithoutActiveEndpointThrowsExplicitCapabilityUnavailableInsteadOfTextFallback() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint chat = endpoint(1L, "chat-1", "deepseek-v4.1-flash-1214", "[\"chat\"]", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(chat));
            ModelGatewayInvocationPort port = req -> {
                throw new AssertionError("无 vision 端点时不得调用任何模型");
            };
            ModelGatewayActionService service = new ModelGatewayActionService(endpointMapper, usageMapper, port);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.invoke(Map.of("capability", "VISION", "prompt", "描述图片")));
            assertTrue(ex.getMessage().contains("MODEL_CAPABILITY_UNAVAILABLE"));
        }
    }

    @Test
    void conversationRequestPassesMessagesSystemImagesToolsResponseFormatTimeoutAndForwardsStreamEvents() {
        System.setProperty("model.gateway.secret.vision-test-key", "sk-conv-test");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint chat = endpoint(1L, "chat-1", "deepseek-v4.1-flash-1214", "[\"chat\"]", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(chat));
            when(usageMapper.selectList(any())).thenReturn(List.of());

            AtomicReference<InvocationRequest> captured = new AtomicReference<>();
            List<StreamEvent> events = new ArrayList<>();
            ModelGatewayInvocationPort port = new ModelGatewayInvocationPort() {
                @Override
                public InvocationResult invoke(InvocationRequest req) {
                    throw new AssertionError("流式调用应走带 listener 的重载");
                }

                @Override
                public InvocationResult invoke(InvocationRequest req, StreamListener listener) {
                    captured.set(req);
                    listener.onEvent(StreamEvent.delta("hi"));
                    listener.onEvent(StreamEvent.done("stop", 1, 2));
                    return new InvocationResult("hi", "rk", 1, 2, true, "stop",
                            List.of(new ToolCall("t1", "lookup", "{}")));
                }
            };
            ModelGatewayActionService service = new ModelGatewayActionService(endpointMapper, usageMapper, port);
            Map<String, Object> messagesItem = new LinkedHashMap<>();
            messagesItem.put("role", "user");
            messagesItem.put("content", "描述这张图片");
            messagesItem.put("images", List.of("data:image/png;base64,AAAA"));
            Map<String, Object> toolItem = new LinkedHashMap<>();
            toolItem.put("name", "lookup");
            toolItem.put("description", "查询");
            toolItem.put("parameters", Map.of("type", "object"));
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("capability", "chat");
            body.put("system", "你是视觉助手");
            body.put("messages", List.of(messagesItem));
            body.put("responseFormat", "json_object");
            body.put("tools", List.of(toolItem));
            body.put("stream", true);
            body.put("timeoutMs", 5000);
            body.put("maxTokens", 256);
            body.put("temperature", 0.1);
            body.put("agentCode", "studio-ai");

            Map<String, Object> out = service.invokeConversation(body, events::add);

            InvocationRequest req = captured.get();
            assertNotNull(req);
            assertEquals("你是视觉助手", req.system());
            assertEquals(1, req.messages().size());
            assertEquals("user", req.messages().get(0).role());
            assertEquals("描述这张图片", req.messages().get(0).content());
            assertEquals(List.of("data:image/png;base64,AAAA"), req.messages().get(0).images());
            assertEquals("json_object", req.responseFormat());
            assertEquals(1, req.tools().size());
            assertEquals("lookup", req.tools().get(0).name());
            assertTrue(req.tools().get(0).parametersJson().contains("\"type\":\"object\""));
            assertTrue(req.stream());
            assertEquals(5000L, req.timeoutMs());
            assertEquals(256, req.maxTokens());
            assertEquals(0.1, req.temperature());

            assertEquals(2, events.size());
            assertEquals("delta", events.get(0).type());
            assertEquals("hi", events.get(0).delta());
            assertEquals("stop", events.get(1).finishReason());

            assertEquals("hi", out.get("output"));
            assertEquals("hi", out.get("content"));
            assertEquals("rk", out.get("reasoning"));
            assertEquals("stop", out.get("finishReason"));
            assertEquals(Boolean.FALSE, out.get("degraded"));
            List<?> toolCalls = (List<?>) out.get("toolCalls");
            assertEquals(1, toolCalls.size());
            Map<?, ?> usage = (Map<?, ?>) out.get("usage");
            assertEquals(1, usage.get("promptTokens"));
            assertEquals(2, usage.get("completionTokens"));
            assertEquals(Boolean.TRUE, usage.get("measured"));
            assertEquals(List.of("chat-1:OK"), out.get("attempts"));
            verify(usageMapper).insert(any(SysModelUsage.class));
        } finally {
            System.clearProperty("model.gateway.secret.vision-test-key");
        }
    }

    @Test
    void availableModelsMapsActiveEndpointsWithoutSecretFields() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("portal:layout:query"));
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint e = endpoint(1L, "dashscope-kernel", "deepseek-v4.1-flash-1214", "[\"chat\"]", 100);
            e.setBaseUrl("https://example.invalid/v1");
            when(endpointMapper.selectList(any())).thenReturn(List.of(e));

            ModelGatewayActionService service = new ModelGatewayActionService(endpointMapper, usageMapper,
                    (ModelGatewayInvocationPort) null);
            List<Map<String, Object>> models = service.availableModels();
            assertEquals(1, models.size());
            Map<String, Object> m = models.get(0);
            assertEquals("dashscope-kernel", m.get("id"));
            assertEquals("deepseek-v4.1-flash-1214", m.get("model"));
            assertEquals(List.of("chat"), m.get("capabilities"));
            assertEquals(Boolean.TRUE, m.get("apiKeyConfigured"));
            assertFalse(m.containsKey("apiKeyRef"));
            verify(usageMapper, never()).insert(any(SysModelUsage.class));
        }
    }
}
