package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua STUDIO-AI-12 WP2：受管数据源代理控制器委派验收。
 * POST /studio/data-source/proxy 只转发 StudioWriteActionPort 执行 studio.data.source.resolve
 * （经 Action 网关：契约/Policy/幂等/审计统一承担）；幂等键与确认码来自请求头；
 * 未确认（PENDING_CONFIRMATION）/拒绝如实返回失败并带回执，不伪造成功。
 */
@Tag("local")
class StudioDataSourceProxyControllerTest {

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void bindHeaders(String requestKey, String confirmCode) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (requestKey != null) {
            request.addHeader("X-Request-Key", requestKey);
        }
        if (confirmCode != null) {
            request.addHeader("X-Confirm-Code", confirmCode);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static StudioDataSourceProxyController.ProxyRequest body(String pageId, String dataSourceId, String args) {
        StudioDataSourceProxyController.ProxyRequest body = new StudioDataSourceProxyController.ProxyRequest();
        body.setPageId(pageId);
        body.setDataSourceId(dataSourceId);
        body.setArgs(args);
        return body;
    }

    @Test
    @SuppressWarnings("unchecked")
    void proxyDelegatesToGatewayWithHeadersAndReturnsResolvedData() {
        bindHeaders("rk-ds", "cc-ds");
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.data.source.resolve"), anyMap(), eq("rk-ds"), eq("cc-ds")))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "dataSourceId", "ds_orders", "status", "SUCCESS", "type", "action",
                        "data", Map.of("total", 1))));
        StudioDataSourceProxyController controller = new StudioDataSourceProxyController(port);

        R<Map<String, Object>> response = controller.proxy(body("11", "ds_orders", "{\"pageNum\":1}"));

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals("ds_orders", response.getData().get("dataSourceId"));
        assertEquals("SUCCESS", response.getData().get("status"));
        ArgumentCaptor<Map<String, Object>> argsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.data.source.resolve"), argsCaptor.capture(), eq("rk-ds"), eq("cc-ds"));
        Map<String, Object> args = argsCaptor.getValue();
        assertEquals("11", args.get("pageId"));
        assertEquals("ds_orders", args.get("dataSourceId"));
        assertEquals("{\"pageNum\":1}", args.get("args"));
        assertEquals("cc-ds", args.get("confirmCode"));
        assertEquals("rk-ds", args.get("requestKey"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void bodyConfirmCodeAndRequestKeyTakePrecedenceOverHeaders() {
        bindHeaders("rk-header", "cc-header");
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.data.source.resolve"), anyMap(), eq("rk-body"), eq("cc-body")))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("dataSourceId", "ds_save")));
        StudioDataSourceProxyController controller = new StudioDataSourceProxyController(port);
        StudioDataSourceProxyController.ProxyRequest request = body("11", "ds_save", null);
        request.setConfirmCode("cc-body");
        request.setRequestKey("rk-body");

        R<Map<String, Object>> response = controller.proxy(request);

        assertEquals(R.SUCCESS, response.getCode());
        ArgumentCaptor<Map<String, Object>> argsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.data.source.resolve"), argsCaptor.capture(), eq("rk-body"), eq("cc-body"));
        Map<String, Object> args = argsCaptor.getValue();
        assertEquals("cc-body", args.get("confirmCode"));
        assertEquals("rk-body", args.get("requestKey"));
        assertFalse(args.containsKey("args"), "未提供 args 时不传空参");
    }

    @Test
    void pendingConfirmationFailsWithReceiptAndNeverFakesSuccess() {
        bindHeaders(null, null);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.data.source.resolve"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 77L,
                        "confirmCode", "HITL-abc", "message", "需要人工确认"));
        StudioDataSourceProxyController controller = new StudioDataSourceProxyController(port);

        R<Map<String, Object>> response = controller.proxy(body("11", "ds_save", null));

        assertTrue(response.getCode() != R.SUCCESS);
        assertTrue(response.getMsg().contains("77"), response.getMsg());
        assertEquals("PENDING_CONFIRMATION", response.getData().get("status"));
        assertEquals(77L, response.getData().get("hitlId"));
        assertEquals("HITL-abc", response.getData().get("confirmCode"));
    }

    @Test
    void deniedDelegationFailsWithGatewayMessage() {
        bindHeaders(null, null);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.data.source.resolve"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_FORBIDDEN",
                        "message", "无权调用 Action: studio.data.source.resolve"));
        StudioDataSourceProxyController controller = new StudioDataSourceProxyController(port);

        R<Map<String, Object>> response = controller.proxy(body("11", "ds_orders", null));

        assertTrue(response.getCode() != R.SUCCESS);
        assertTrue(response.getMsg().contains("无权调用 Action"), response.getMsg());
        assertEquals("FAILED", response.getData().get("status"));
    }

    @Test
    void invalidBodyIsRejectedBeforeGatewayDelegation() {
        bindHeaders(null, null);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        StudioDataSourceProxyController controller = new StudioDataSourceProxyController(port);

        assertThrows(IllegalArgumentException.class, () -> controller.proxy(null));
        assertThrows(IllegalArgumentException.class, () -> controller.proxy(body(" ", "ds_orders", null)));
        assertThrows(IllegalArgumentException.class, () -> controller.proxy(body("11", null, null)));
        verifyNoInteractions(port);
    }
}
