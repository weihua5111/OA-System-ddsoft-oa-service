package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-10 会话 REST 入口验收：
 * 全部经 StudioWriteActionPort（Action 网关）委派、参数解析与夹紧、请求头幂等键/确认码透传、
 * 未确认/拒绝如实返回失败并带确认回执（绝不伪造成功）。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioAiSessionControllerTest {

    private StudioWriteActionPort actionPort;
    private StudioAiSessionController controller;

    @BeforeEach
    void setUp() {
        actionPort = mock(StudioWriteActionPort.class);
        controller = new StudioAiSessionController(actionPort);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listParsesFiltersClampsLimitAndProjectsItems() {
        when(actionPort.invoke(eq("studio.ai.session.list"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS",
                        "result", Map.of("items", List.of(Map.of("sessionId", "s-1", "status", "ACTIVE")))));

        R<List<Map<String, Object>>> response = controller.sessions("7", "11", "active", 500);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals(1, response.getData().size());
        assertEquals("s-1", response.getData().get(0).get("sessionId"));
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.session.list"), args.capture(), isNull(), isNull());
        assertEquals("7", args.getValue().get("projectId"));
        assertEquals("11", args.getValue().get("pageId"));
        assertEquals("ACTIVE", args.getValue().get("status"));
        assertEquals(50, args.getValue().get("limit"), "limit 必须夹紧到契约最大值 50");
    }

    @Test
    void listDefaultsAndInvalidProjectIdFailFast() {
        when(actionPort.invoke(eq("studio.ai.session.list"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("items", List.of())));
        R<List<Map<String, Object>>> response = controller.sessions(null, null, "  ", 0);
        assertEquals(R.SUCCESS, response.getCode());
        assertTrue(response.getData().isEmpty());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.session.list"), args.capture(), isNull(), isNull());
        assertEquals(20, args.getValue().get("limit"), "limit<=0 使用默认 20");
        assertTrue(!args.getValue().containsKey("projectId"));
        assertTrue(!args.getValue().containsKey("pageId"));
        assertTrue(!args.getValue().containsKey("status"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> controller.sessions("not-a-number", null, null, 20));
        assertTrue(error.getMessage().contains("projectId"));
        IllegalArgumentException pageError = assertThrows(IllegalArgumentException.class,
                () -> controller.sessions(null, "bad", null, 20));
        assertTrue(pageError.getMessage().contains("pageId"));
    }

    @Test
    void detailDelegatesAndProjectsFailureReceipt() {
        when(actionPort.invoke(eq("studio.ai.session.detail"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("sessionId", "s-1", "turnCount", 2)));
        R<Map<String, Object>> detail = controller.sessionDetail("s-1");
        assertEquals(R.SUCCESS, detail.getCode());
        assertEquals("s-1", detail.getData().get("sessionId"));
        assertEquals(2, detail.getData().get("turnCount"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.session.detail"), args.capture(), isNull(), isNull());
        assertEquals(Map.of("sessionId", "s-1"), args.getValue());

        when(actionPort.invoke(eq("studio.ai.session.detail"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_EXECUTION_FAILED",
                        "message", "无权访问该会话"));
        R<Map<String, Object>> denied = controller.sessionDetail("s-2");
        assertTrue(denied.getCode() != R.SUCCESS);
        assertTrue(denied.getMsg().contains("无权访问"), denied.getMsg());
        assertEquals("FAILED", denied.getData().get("status"));
    }

    @Test
    void resetForwardsIdempotencyKeyAndConfirmCodeFromHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-Key", "req-reset-1");
        request.addHeader("X-Confirm-Code", "code-9");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        when(actionPort.invoke(eq("studio.ai.session.reset"), anyMap(), eq("req-reset-1"), eq("code-9")))
                .thenReturn(Map.of("status", "SUCCESS",
                        "result", Map.of("sessionId", "s-1", "reset", true, "status", "ACTIVE")));

        R<Map<String, Object>> reset = controller.reset("s-1");

        assertEquals(R.SUCCESS, reset.getCode());
        assertEquals("s-1", reset.getData().get("sessionId"));
        assertEquals(true, reset.getData().get("reset"));
        assertEquals("ACTIVE", reset.getData().get("status"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.session.reset"), args.capture(), eq("req-reset-1"), eq("code-9"));
        assertEquals(Map.of("sessionId", "s-1"), args.getValue());
    }

    @Test
    void resetPendingHitlNeverFakesSuccessAndReturnsConfirmationInfo() {
        when(actionPort.invoke(eq("studio.ai.session.reset"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 77L, "confirmCode", "code-7"));

        R<Map<String, Object>> pending = controller.reset("s-1");

        assertTrue(pending.getCode() != R.SUCCESS);
        assertTrue(pending.getMsg().contains("77"), pending.getMsg());
        assertEquals("PENDING_CONFIRMATION", pending.getData().get("status"));
        assertEquals("code-7", pending.getData().get("confirmCode"));
    }
}
