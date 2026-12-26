package org.flowengine.workai.application;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.service.AiCapabilityExecutor;
import org.flowengine.workai.application.service.AiContextTargetResolver;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.port.WaContextEnvelopePort;
import org.flowengine.workai.domain.port.WaEventBackbonePort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D1-02 Context Envelope 与 D1-04 Event Backbone 在 AI 能力执行器的真实接线契约
 * （生效路径 + 拒绝/降级路径）。
 */
@Tag("local")
class AiCapabilityExecutorKernelWiringTest {

    private static CapabilityContext adminCtx() {
        return new CapabilityContext("000000", 1L, 2L, true, "127.0.0.1", 123L, 9L, 8L);
    }

    private static final class TestHandler implements WaCapabilityHandler {
        private final String code;
        private final String sideEffect;
        private final BiFunction<CapabilityContext, Map<String, Object>, Map<String, Object>> body;
        private final AtomicBoolean invoked;

        TestHandler(String code, String sideEffect,
                    BiFunction<CapabilityContext, Map<String, Object>, Map<String, Object>> body) {
            this(code, sideEffect, body, new AtomicBoolean());
        }

        TestHandler(String code, String sideEffect,
                    BiFunction<CapabilityContext, Map<String, Object>, Map<String, Object>> body,
                    AtomicBoolean invoked) {
            this.code = code;
            this.sideEffect = sideEffect;
            this.body = body;
            this.invoked = invoked;
        }

        boolean wasInvoked() {
            return invoked.get();
        }

        @Override
        public String code() {
            return code;
        }

        @Override
        public String name() {
            return code + " 工具";
        }

        @Override
        public String description() {
            return "测试能力";
        }

        @Override
        public String category() {
            return "任务";
        }

        @Override
        public String sideEffect() {
            return sideEffect;
        }

        @Override
        public String parametersSchema() {
            return "{\"type\":\"object\"}";
        }

        @Override
        public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
            invoked.set(true);
            return body.apply(ctx, args);
        }
    }

    private static AiCapabilityExecutor.ToolMeta tool(String code, String sideEffect) {
        return new AiCapabilityExecutor.ToolMeta(code, code + " 工具", "测试能力", "任务", sideEffect, "{}",
                true, "DIRECT", false);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<WaContextEnvelopePort> ctxProvider(WaContextEnvelopePort port) {
        ObjectProvider<WaContextEnvelopePort> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(port);
        return provider;
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<WaEventBackbonePort> eventProvider(WaEventBackbonePort port) {
        ObjectProvider<WaEventBackbonePort> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(port);
        return provider;
    }

    private static AiCapabilityExecutor executor(WaCapabilityHandler handler, AiContextTargetResolver resolver,
                                                 WaContextEnvelopePort contextPort, WaEventBackbonePort eventPort) {
        return new AiCapabilityExecutor(List.of(handler), mock(AiModelAgentRepository.class),
                mock(AiChatRepository.class), null, resolver, ctxProvider(contextPort), eventProvider(eventPort));
    }

    @Test
    void readCapabilityConsumesContextEnvelopeMaskingAndMetadata() {
        TestHandler handler = new TestHandler("task.detail", "READ", (ctx, args) -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", 42L);
            out.put("name", "张伟");
            out.put("phone", "13800000000");
            return out;
        });
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        when(resolver.resolve(eq("task.detail"), any())).thenReturn(new AiContextTargetResolver.Target("CollabTask", 42L));
        WaContextEnvelopePort contextPort = mock(WaContextEnvelopePort.class);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("contextId", 5L);
        envelope.put("tokenBudget", 1200);
        envelope.put("tokenUsed", 88);
        envelope.put("truncated", false);
        envelope.put("cacheHit", true);
        envelope.put("permissionFiltered", true);
        envelope.put("maskedFields", List.of("phone"));
        when(contextPort.build("CollabTask", 42L, "capability:task.detail", 1200, null, "agent"))
                .thenReturn(envelope);
        WaEventBackbonePort eventPort = mock(WaEventBackbonePort.class);
        AiCapabilityExecutor svc = executor(handler, resolver, contextPort, eventPort);

        AiCapabilityExecutor.Outcome outcome = svc.execute(adminCtx(), tool("task.detail", "READ"),
                Map.of("taskId", "42"), null, null);

        assertTrue(outcome.success());
        Map<String, Object> result = AiJson.map(outcome.resultJson());
        assertEquals("***", result.get("phone"), "信封 maskedFields 必须真实作用到能力输出");
        assertEquals("张伟", result.get("name"));
        @SuppressWarnings("unchecked")
        Map<String, Object> meta = (Map<String, Object>) result.get("_contextEnvelope");
        assertNotNull(meta);
        assertEquals("APPLIED", meta.get("status"));
        assertEquals(5L, ((Number) meta.get("contextId")).longValue());
        assertEquals(88, meta.get("tokenUsed"));
        assertEquals(true, meta.get("cacheHit"));
        assertEquals(List.of("phone"), meta.get("maskedFields"));
        verify(contextPort).build("CollabTask", 42L, "capability:task.detail", 1200, null, "agent");
        verify(eventPort, never()).publish(anyString(), anyString(), anyString(), any(), any(), anyString());
    }

    @Test
    void workerThreadSeesCallerSaTokenContext() {
        // 回归：CAPABILITY_POOL 虚拟线程此前拿不到调用线程 Sa-Token 上下文，
        // 凡依赖 LoginHelper/StpUtil/TenantHelper 的能力（内核能力经 Action 网关、会议创建等）
        // 全部报「未登录」或「SaTokenContext 上下文尚未初始化」。执行器必须在虚拟线程内重新绑定。
        TestHandler handler = new TestHandler("task.detail", "READ", (ctx, args) -> {
            Object probe = SaHolder.getStorage().get("probe");
            // 未绑定上下文时该调用会抛 SaTokenContextException
            String token = StpUtil.getTokenValue();
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("probe", probe == null ? null : String.valueOf(probe));
            out.put("tokenReadable", token == null ? "null" : token);
            return out;
        });
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        AiCapabilityExecutor svc = executor(handler, resolver, mock(WaContextEnvelopePort.class),
                mock(WaEventBackbonePort.class));

        AiCapabilityExecutor.Outcome outcome = SaTokenContextMockUtil.setMockContext(() -> {
            SaHolder.getStorage().set("probe", "caller-ctx");
            return svc.execute(adminCtx(), tool("task.detail", "READ"), Map.of("id", "42"), null, null);
        });

        assertTrue(outcome.success(), outcome.text());
        Map<String, Object> result = AiJson.map(outcome.resultJson());
        assertEquals("caller-ctx", result.get("probe"), "虚拟线程必须读到调用线程的 Sa-Token 请求存储");
        assertEquals("null", result.get("tokenReadable"));
    }

    @Test
    void contextEnvelopeForbiddenRejectsCapabilityBeforeHandlerRuns() {
        AtomicBoolean invoked = new AtomicBoolean();
        TestHandler handler = new TestHandler("task.detail", "READ", (ctx, args) -> Map.of("ok", true), invoked);
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        when(resolver.resolve(eq("task.detail"), any())).thenReturn(new AiContextTargetResolver.Target("CollabTask", 42L));
        WaContextEnvelopePort contextPort = mock(WaContextEnvelopePort.class);
        when(contextPort.build(anyString(), any(), anyString(), any(), any(), anyString()))
                .thenThrow(new ServiceException("[CONTEXT_FORBIDDEN] 缺少权限: system:config:list"));
        AiCapabilityExecutor svc = executor(handler, resolver, contextPort, mock(WaEventBackbonePort.class));

        AiCapabilityExecutor.Outcome outcome = svc.execute(adminCtx(), tool("task.detail", "READ"),
                Map.of("taskId", "42"), null, null);

        assertFalse(outcome.success());
        assertEquals("FAILED", outcome.status());
        assertTrue(outcome.text().contains("上下文权限裁剪拒绝"));
        assertFalse(invoked.get(), "权限裁剪拒绝后不得执行 handler");
    }

    @Test
    void contextEnvelopeFailureDegradesExplicitlyAndStillExecutes() {
        TestHandler handler = new TestHandler("task.detail", "READ", (ctx, args) -> Map.of("phone", "13800000000"));
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        when(resolver.resolve(eq("task.detail"), any())).thenReturn(new AiContextTargetResolver.Target("CollabTask", 42L));
        WaContextEnvelopePort contextPort = mock(WaContextEnvelopePort.class);
        when(contextPort.build(anyString(), any(), anyString(), any(), any(), anyString()))
                .thenThrow(new IllegalStateException("[CONTEXT_OBJECT_NOT_FOUND] 对象不存在"));
        AiCapabilityExecutor svc = executor(handler, resolver, contextPort, mock(WaEventBackbonePort.class));

        AiCapabilityExecutor.Outcome outcome = svc.execute(adminCtx(), tool("task.detail", "READ"),
                Map.of("taskId", "42"), null, null);

        assertTrue(outcome.success());
        Map<String, Object> result = AiJson.map(outcome.resultJson());
        assertEquals("13800000000", result.get("phone"), "降级时不做无依据脱敏");
        @SuppressWarnings("unchecked")
        Map<String, Object> meta = (Map<String, Object>) result.get("_contextEnvelope");
        assertEquals("DEGRADED", meta.get("status"));
        assertTrue(String.valueOf(meta.get("detail")).contains("CONTEXT_OBJECT_NOT_FOUND"));
    }

    @Test
    void writeCapabilityPublishesEventThroughBackboneOutbox() {
        TestHandler handler = new TestHandler("task.complete", "WRITE", (ctx, args) -> Map.of("id", "42", "status", "COMPLETED"));
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        when(resolver.resolve(eq("task.complete"), any())).thenReturn(new AiContextTargetResolver.Target("CollabTask", 42L));
        WaContextEnvelopePort contextPort = mock(WaContextEnvelopePort.class);
        when(contextPort.build(anyString(), any(), anyString(), any(), any(), anyString()))
                .thenReturn(Map.of("contextId", 7L, "tokenBudget", 1200, "tokenUsed", 10, "maskedFields", List.of()));
        WaEventBackbonePort eventPort = mock(WaEventBackbonePort.class);
        Map<String, Object> published = new LinkedHashMap<>();
        published.put("outboxId", 99L);
        published.put("eventId", "evt-42");
        published.put("correlationId", "ai:123:task.complete:abcd");
        when(eventPort.publish(eq("AiCapabilityWriteSucceeded"), eq("1.0.0"), eq("CollabTask"), eq("42"),
                any(), anyString())).thenReturn(published);
        AiCapabilityExecutor svc = executor(handler, resolver, contextPort, eventPort);

        AiCapabilityExecutor.Outcome outcome = svc.execute(adminCtx(), tool("task.complete", "WRITE"),
                Map.of("taskId", "42"), null, null);

        assertTrue(outcome.success());
        Map<String, Object> result = AiJson.map(outcome.resultJson());
        @SuppressWarnings("unchecked")
        Map<String, Object> meta = (Map<String, Object>) result.get("_eventBackbone");
        assertNotNull(meta, "写操作结果必须带 Outbox 回执");
        assertEquals(99L, ((Number) meta.get("outboxId")).longValue());
        assertEquals("AiCapabilityWriteSucceeded", meta.get("eventType"));
        verify(eventPort).publish(eq("AiCapabilityWriteSucceeded"), eq("1.0.0"), eq("CollabTask"), eq("42"),
                any(), anyString());
    }

    @Test
    void writeCapabilityWithoutEventBackboneIsRejectedBeforeHandlerRuns() {
        AtomicBoolean invoked = new AtomicBoolean();
        TestHandler handler = new TestHandler("task.complete", "WRITE", (ctx, args) -> Map.of("id", "42"), invoked);
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        AiCapabilityExecutor svc = executor(handler, resolver, mock(WaContextEnvelopePort.class), null);

        AiCapabilityExecutor.Outcome outcome = svc.execute(adminCtx(), tool("task.complete", "WRITE"),
                Map.of("taskId", "42"), null, null);

        assertFalse(outcome.success());
        assertTrue(outcome.text().contains("事件骨干未装配"));
        assertFalse(invoked.get(), "事件骨干缺失时写能力不得绕开执行");
    }

    @Test
    void writeCapabilityEventPublishFailureIsReportedAsFailure() {
        TestHandler handler = new TestHandler("task.complete", "WRITE", (ctx, args) -> Map.of("id", "42"));
        AiContextTargetResolver resolver = mock(AiContextTargetResolver.class);
        when(resolver.resolve(eq("task.complete"), any())).thenReturn(new AiContextTargetResolver.Target("CollabTask", 42L));
        WaContextEnvelopePort contextPort = mock(WaContextEnvelopePort.class);
        when(contextPort.build(anyString(), any(), anyString(), any(), any(), anyString()))
                .thenReturn(Map.of("contextId", 7L, "maskedFields", List.of()));
        WaEventBackbonePort eventPort = mock(WaEventBackbonePort.class);
        when(eventPort.publish(anyString(), anyString(), anyString(), any(), any(), anyString()))
                .thenThrow(new ServiceException("[EVENT_FORBIDDEN] boom"));
        AiCapabilityExecutor svc = executor(handler, resolver, contextPort, eventPort);

        AiCapabilityExecutor.Outcome outcome = svc.execute(adminCtx(), tool("task.complete", "WRITE"),
                Map.of("taskId", "42"), null, null);

        assertFalse(outcome.success());
        assertEquals("FAILED", outcome.status());
        assertTrue(outcome.text().contains("AI_EVENT_PUBLISH_FAILED"));
        verify(eventPort).publish(eq("AiCapabilityWriteSucceeded"), eq("1.0.0"), eq("CollabTask"), eq("42"),
                any(), anyString());
    }
}
