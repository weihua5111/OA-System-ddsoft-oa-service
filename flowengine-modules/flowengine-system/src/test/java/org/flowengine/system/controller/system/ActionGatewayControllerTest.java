package org.flowengine.system.controller.system;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Action 网关 HTTP 入口安全收敛：P0-1 双人复核不可降级、P0-2 studio-rest 归属标识不可伪造。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ActionGatewayControllerTest {

    @Mock ActionGatewayActionPort port;

    private ActionGatewayController controller() {
        return new ActionGatewayController(port);
    }

    @Test
    void invokeRejectsForgedStudioRestCaller() {
        ActionGatewayController c = controller();
        Map<String, Object> exact = invokeBody("collab.task.create", "ui-x");
        exact.put("caller", "studio-rest");
        ServiceException e1 = assertThrows(ServiceException.class, () -> c.invoke(exact, new MockHttpServletResponse()));
        assertTrue(e1.getMessage().contains("[ACTION_CALLER_FORBIDDEN]"));
        verifyNoInteractions(port);

        Map<String, Object> prefixed = invokeBody("collab.task.create", "ui-x");
        prefixed.put("caller", "studio-rest:1:req-self");
        ServiceException e2 = assertThrows(ServiceException.class, () -> c.invoke(prefixed, new MockHttpServletResponse()));
        assertTrue(e2.getMessage().contains("[ACTION_CALLER_FORBIDDEN]"));
        verifyNoInteractions(port);
    }

    @Test
    void invokeRejectsForgedStudioRestRequestKey() {
        ActionGatewayController c = controller();
        Map<String, Object> body = invokeBody("collab.task.create", "studio-rest:1:req-self");
        ServiceException ex = assertThrows(ServiceException.class, () -> c.invoke(body, new MockHttpServletResponse()));
        assertTrue(ex.getMessage().contains("[ACTION_REQUEST_KEY_FORBIDDEN]"));
        verifyNoInteractions(port);
    }

    @Test
    void invokeDelegatesNormalClassicCallAndDefaultsBlankCaller() {
        when(port.invoke(eq("collab.task.create"), isNull(), eq(Map.of("title", "t")),
            eq("ui-x"), eq("classic"), eq(false), isNull(), isNull()))
            .thenReturn(Map.of("status", "SUCCESS"));
        Map<String, Object> body = invokeBody("collab.task.create", "ui-x");
        R<Map<String, Object>> out = controller().invoke(body, new MockHttpServletResponse());
        assertEquals("SUCCESS", out.getData().get("status"));
        verify(port).invoke("collab.task.create", null, Map.of("title", "t"),
            "ui-x", "classic", false, null, null);

        // caller 缺省时服务端默认 classic（与网关 recordInvocation 的空值兜底一致）
        when(port.invoke(eq("collab.task.create"), isNull(), eq(Map.of("title", "t")),
            eq("ui-y"), eq("classic"), eq(false), isNull(), isNull()))
            .thenReturn(Map.of("status", "SUCCESS"));
        Map<String, Object> noCaller = invokeBody("collab.task.create", "ui-y");
        noCaller.remove("caller");
        controller().invoke(noCaller, new MockHttpServletResponse());
        verify(port).invoke("collab.task.create", null, Map.of("title", "t"),
            "ui-y", "classic", false, null, null);
    }

    @Test
    void confirmIgnoresClientApproverIdAndDualReviewFlag() {
        when(port.confirm(7L, "APPROVE", null, true)).thenReturn(Map.of("state", "WAIT_DUAL_REVIEW"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("decision", "APPROVE");
        body.put("approverId", 999);
        body.put("dualReview", false);
        R<Map<String, Object>> out = controller().confirm(7L, body);
        assertEquals("WAIT_DUAL_REVIEW", out.getData().get("state"));
        // 请求体 approverId/dualReview 一律不采信：审批人由服务端取当前登录用户，双人复核由服务端判定
        verify(port).confirm(eq(7L), eq("APPROVE"), isNull(), eq(true));
    }

    @Test
    void manifestDiscoveryActivationAuditAndStatsDelegateToPort() {
        Map<String, Object> discovered = Map.of("items", List.of("a"));
        when(port.discover("true", "L2", "write")).thenReturn(discovered);
        assertEquals(discovered, controller().discover("true", "L2", "write").getData());
        when(port.discover(null, null, null)).thenReturn(discovered);
        assertEquals(discovered, controller().discover(null, null, null).getData());

        Map<String, Object> manifest = Map.of("action", "a");
        when(port.manifest("a", "1.0.0")).thenReturn(manifest);
        assertEquals(manifest, controller().manifest("a", "1.0.0").getData());
        when(port.manifest("a", null)).thenReturn(manifest);
        assertEquals(manifest, controller().manifest("a", null).getData());

        Map<String, Object> activated = Map.of("status", "ACTIVE");
        when(port.activate("a", "1.0.0")).thenReturn(activated);
        assertEquals(activated, controller().activate("a", "1.0.0").getData());

        Map<String, Object> audit = Map.of("size", 1);
        when(port.audit("a", 20)).thenReturn(audit);
        assertEquals(audit, controller().audit("a", 20).getData());
        when(port.audit(null, null)).thenReturn(audit);
        assertEquals(audit, controller().audit(null, null).getData());

        Map<String, Object> stats = Map.of("calls", 3);
        when(port.stats()).thenReturn(stats);
        assertEquals(stats, controller().stats().getData());
    }

    @Test
    void registerUsesNestedManifestMapOrBodyItself() {
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("action", "collab.x");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", "collab.x");
        body.put("version", "1.0.0");
        body.put("manifest", manifest);
        Map<String, Object> ok = Map.of("registered", true);
        when(port.register("collab.x", "1.0.0", manifest)).thenReturn(ok);
        assertEquals(ok, controller().register(body).getData());
        verify(port).register("collab.x", "1.0.0", manifest);

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("title", "t");
        when(port.register("", "", raw)).thenReturn(ok);
        assertEquals(ok, controller().register(raw).getData());
        verify(port).register("", "", raw);

        Map<String, Object> nonMapManifest = new LinkedHashMap<>();
        nonMapManifest.put("action", "collab.y");
        nonMapManifest.put("version", "2.0.0");
        nonMapManifest.put("manifest", "not-a-map");
        when(port.register("collab.y", "2.0.0", nonMapManifest)).thenReturn(ok);
        assertEquals(ok, controller().register(nonMapManifest).getData());
        verify(port).register("collab.y", "2.0.0", nonMapManifest);
    }

    @Test
    void invokeRejectsForgedStudioRestRequestKeyWithLeadingWhitespace() {
        Map<String, Object> body = invokeBody("collab.task.create", "  studio-rest:1:req-self");
        ServiceException ex = assertThrows(ServiceException.class,
            () -> controller().invoke(body, null));
        assertTrue(ex.getMessage().contains("[ACTION_REQUEST_KEY_FORBIDDEN]"));
        verifyNoInteractions(port);
    }

    @Test
    void invokePassesThroughCallerAgentDryRunConfirmCodeAndTrimsCaller() {
        Map<String, Object> args = Map.of("title", "t");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", "collab.task.create");
        body.put("version", "2.0.0");
        body.put("requestKey", "req-1");
        body.put("caller", "  agent-ui  ");
        body.put("confirmCode", "conf-1");
        body.put("agent", Boolean.TRUE);
        body.put("dryRun", Boolean.TRUE);
        body.put("args", args);
        when(port.invoke("collab.task.create", "2.0.0", args, "req-1", "agent-ui", true, "conf-1", Boolean.TRUE))
            .thenReturn(Map.of("status", "SUCCESS"));
        R<Map<String, Object>> out = controller().invoke(body, new MockHttpServletResponse());
        assertEquals("SUCCESS", out.getData().get("status"));
        verify(port).invoke("collab.task.create", "2.0.0", args, "req-1", "agent-ui", true, "conf-1", Boolean.TRUE);
    }

    @Test
    void invokeDefaultsBlankCallerEmptyArgsAndNonBooleanFlags() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", 123);
        body.put("caller", "   ");
        body.put("agent", "yes");
        body.put("dryRun", Boolean.FALSE);
        body.put("args", "not-a-map");
        when(port.invoke("123", null, Map.of(), null, "classic", false, null, Boolean.FALSE))
            .thenReturn(Map.of("status", "OK"));
        R<Map<String, Object>> out = controller().invoke(body, new MockHttpServletResponse());
        assertEquals("OK", out.getData().get("status"));
        verify(port).invoke("123", null, Map.of(), null, "classic", false, null, Boolean.FALSE);

        Map<String, Object> body2 = new LinkedHashMap<>();
        body2.put("requestKey", "k-2");
        body2.put("dryRun", "true");
        when(port.invoke(null, null, Map.of(), "k-2", "classic", false, null, null))
            .thenReturn(Map.of("status", "OK"));
        R<Map<String, Object>> out2 = controller().invoke(body2, new MockHttpServletResponse());
        assertEquals("OK", out2.getData().get("status"));
        verify(port).invoke(null, null, Map.of(), "k-2", "classic", false, null, null);
    }

    @Test
    void invokeMapsFailedResultsToHttpStatusCodes() {
        AtomicReference<Map<String, Object>> next = new AtomicReference<>();
        when(port.invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any()))
            .thenAnswer(invocation -> next.get());

        Map<String, Integer> expected = new LinkedHashMap<>();
        expected.put("ACTION_UNAUTHENTICATED", 401);
        expected.put("ACTION_TENANT_MISMATCH", 403);
        expected.put("ACTION_FORBIDDEN", 403);
        expected.put("ACTION_DRY_RUN_UNSUPPORTED", 422);
        expected.put("ACTION_SCHEMA_INVALID", 422);
        expected.put("ACTION_INPUT_INVALID", 422);
        expected.put("ACTION_EXECUTION_FAILED", 422);
        expected.put("ACTION_IDEMPOTENCY_CONFLICT", 409);
        expected.put("ACTION_IN_PROGRESS", 409);
        expected.put("ACTION_IN_FLIGHT", 409);
        expected.put("ACTION_UNKNOWN_CODE", 200);
        for (Map.Entry<String, Integer> entry : expected.entrySet()) {
            next.set(Map.of("status", "FAILED", "code", entry.getKey()));
            MockHttpServletResponse response = new MockHttpServletResponse();
            R<Map<String, Object>> out = controller().invoke(new LinkedHashMap<>(), response);
            assertEquals(entry.getValue().intValue(), response.getStatus());
            assertEquals("FAILED", out.getData().get("status"));
        }

        next.set(Map.of("status", "SUCCESS", "code", "ACTION_UNAUTHENTICATED"));
        MockHttpServletResponse successResponse = new MockHttpServletResponse();
        controller().invoke(new LinkedHashMap<>(), successResponse);
        assertEquals(200, successResponse.getStatus());

        Map<String, Object> nullCode = new LinkedHashMap<>();
        nullCode.put("status", "FAILED");
        nullCode.put("code", null);
        next.set(nullCode);
        MockHttpServletResponse nullCodeResponse = new MockHttpServletResponse();
        controller().invoke(new LinkedHashMap<>(), nullCodeResponse);
        assertEquals(200, nullCodeResponse.getStatus());

        next.set(null);
        MockHttpServletResponse nullResultResponse = new MockHttpServletResponse();
        R<Map<String, Object>> nullResult = controller().invoke(new LinkedHashMap<>(), nullResultResponse);
        assertNull(nullResult.getData());
        assertEquals(200, nullResultResponse.getStatus());

        // response 为 null 时失败结果不抛异常
        next.set(Map.of("status", "FAILED", "code", "ACTION_UNAUTHENTICATED"));
        R<Map<String, Object>> withoutResponse = controller().invoke(new LinkedHashMap<>(), null);
        assertEquals("FAILED", withoutResponse.getData().get("status"));
        verify(port, times(expected.size() + 4))
            .invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any());
    }

    @Test
    void compensateHandlesNullBodyArgsWrapperAndDirectBody() {
        when(port.compensate(9L, Map.of())).thenReturn(Map.of("mode", "empty"));
        assertEquals("empty", controller().compensate(9L, null).getData().get("mode"));

        Map<Object, Object> rawArgs = new LinkedHashMap<>();
        rawArgs.put("reason", "r");
        rawArgs.put(1, "num");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("args", rawArgs);
        Map<String, Object> casted = new LinkedHashMap<>();
        casted.put("reason", "r");
        casted.put("1", "num");
        when(port.compensate(9L, casted)).thenReturn(Map.of("mode", "inner"));
        assertEquals("inner", controller().compensate(9L, body).getData().get("mode"));

        Map<String, Object> direct = new LinkedHashMap<>();
        direct.put("reason", "direct");
        direct.put("args", "not-a-map");
        when(port.compensate(9L, direct)).thenReturn(Map.of("mode", "direct"));
        assertEquals("direct", controller().compensate(9L, direct).getData().get("mode"));

        verify(port).compensate(9L, Map.of());
        verify(port).compensate(9L, casted);
        verify(port).compensate(9L, direct);
    }

    @Test
    void confirmPassesNullDecisionWhenBodyOmitsIt() {
        when(port.confirm(3L, null, null, true)).thenReturn(Map.of("state", "NOOP"));
        assertEquals("NOOP", controller().confirm(3L, new LinkedHashMap<>()).getData().get("state"));
        verify(port).confirm(3L, null, null, true);
    }

    @Test
    void invokeServiceExceptionMapsHttpStatusAndFailureEnvelope() {
        // §11.3 / §16.6：未注册 Action 必须 HTTP 404 + ACTION_NOT_FOUND + 外层 code 非 200 + msg 以 [CODE] 开头
        doThrow(new ServiceException("[ACTION_NOT_FOUND] 未注册 Action: no.such.action"))
            .when(port).invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any());
        MockHttpServletResponse nfResponse = new MockHttpServletResponse();
        R<Map<String, Object>> nf = controller().invoke(invokeBody("no.such.action", "req-nf-1"), nfResponse);
        assertEquals(404, nfResponse.getStatus());
        assertEquals(404, nf.getCode());
        assertTrue(nf.getMsg().startsWith("[ACTION_NOT_FOUND]"));
        assertTrue(nf.getMsg().contains("未注册 Action: no.such.action"));
        Map<String, Object> nfData = nf.getData();
        assertEquals("FAILED", nfData.get("status"));
        assertEquals("ACTION_NOT_FOUND", nfData.get("code"));
        assertEquals("ACTION_NOT_FOUND", nfData.get("errorCode"));
        assertEquals("req-nf-1", nfData.get("traceId"));
        assertEquals(List.of(), nfData.get("fieldErrors"));

        // 输出不符合 Schema → ACTION_OUTPUT_INVALID + HTTP 500，绝不包装成 HTTP 200/code=200 假成功
        doThrow(new ServiceException("[ACTION_OUTPUT_INVALID] 输出不符合 Schema: 缺少必填参数: taskId"))
            .when(port).invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any());
        MockHttpServletResponse outResponse = new MockHttpServletResponse();
        R<Map<String, Object>> out = controller().invoke(invokeBody("collab.task.create", "req-out-1"), outResponse);
        assertEquals(500, outResponse.getStatus());
        assertEquals(500, out.getCode());
        assertTrue(out.getMsg().startsWith("[ACTION_OUTPUT_INVALID]"));
        assertEquals("ACTION_OUTPUT_INVALID", out.getData().get("errorCode"));
        assertEquals("req-out-1", out.getData().get("traceId"));
        assertEquals(List.of(), out.getData().get("fieldErrors"));

        // 无 [CODE] 前缀的异常回退 ACTION_EXECUTION_FAILED（422）
        doThrow(new ServiceException("boom"))
            .when(port).invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any());
        MockHttpServletResponse defResponse = new MockHttpServletResponse();
        R<Map<String, Object>> def = controller().invoke(invokeBody("collab.task.create", "req-err-1"), defResponse);
        assertEquals(422, defResponse.getStatus());
        assertEquals(422, def.getCode());
        assertEquals("[ACTION_EXECUTION_FAILED] boom", def.getMsg());
        assertEquals("ACTION_EXECUTION_FAILED", def.getData().get("errorCode"));
    }

    @Test
    void invokeFailedResultFillsFailureEnvelopeWithErrorCodeTraceIdFieldErrors() {
        Map<String, Object> failed = new LinkedHashMap<>();
        failed.put("status", "FAILED");
        failed.put("code", "ACTION_INPUT_INVALID");
        failed.put("message", "args.question: must not be blank");
        when(port.invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any())).thenReturn(failed);
        MockHttpServletResponse response = new MockHttpServletResponse();
        R<Map<String, Object>> out = controller().invoke(invokeBody("im.faq.draft", "req-bad-1"), response);
        assertEquals(422, response.getStatus());
        assertEquals(422, out.getCode());
        assertEquals("[ACTION_INPUT_INVALID] args.question: must not be blank", out.getMsg());
        Map<String, Object> data = out.getData();
        // 保留原 outcome 字段兼容调用方，同时补齐 §11.3/§16.6 失败信封字段
        assertEquals("FAILED", data.get("status"));
        assertEquals("ACTION_INPUT_INVALID", data.get("code"));
        assertEquals("args.question: must not be blank", data.get("message"));
        assertEquals("ACTION_INPUT_INVALID", data.get("errorCode"));
        assertEquals("req-bad-1", data.get("traceId"));
        assertEquals(List.of(), data.get("fieldErrors"));
    }

    @Test
    void invokeFailedResultWithUnmappedCodeKeepsHttp200ButNon200Envelope() {
        Map<String, Object> failed = new LinkedHashMap<>();
        failed.put("status", "FAILED");
        failed.put("code", "ACTION_LEGACY_CODE");
        failed.put("message", "legacy");
        when(port.invoke(any(), any(), any(), any(), any(), anyBoolean(), any(), any())).thenReturn(failed);
        MockHttpServletResponse response = new MockHttpServletResponse();
        R<Map<String, Object>> out = controller().invoke(invokeBody("legacy.action", "req-lg-1"), response);
        assertEquals(200, response.getStatus());
        assertEquals(500, out.getCode());
        assertEquals("[ACTION_LEGACY_CODE] legacy", out.getMsg());
        assertEquals("ACTION_LEGACY_CODE", out.getData().get("errorCode"));
        assertEquals("req-lg-1", out.getData().get("traceId"));
    }

    private static Map<String, Object> invokeBody(String action, String requestKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("requestKey", requestKey);
        body.put("caller", "classic");
        body.put("args", Map.of("title", "t"));
        return body;
    }
}
