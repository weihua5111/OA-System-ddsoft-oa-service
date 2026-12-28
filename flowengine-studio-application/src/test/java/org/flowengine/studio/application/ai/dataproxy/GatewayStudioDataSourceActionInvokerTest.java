package org.flowengine.studio.application.ai.dataproxy;

import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua STUDIO-AI-12 WP2：数据源代理内层 Action 网关适配器单测。
 * 验证固定 caller=studio-data-proxy、agent=false、不自动确认 HITL（dot 不置 true）、
 * 幂等键规范化为 <=128 字符。
 */
@Tag("local")
class GatewayStudioDataSourceActionInvokerTest {

    @Test
    @SuppressWarnings("unchecked")
    void invokesGatewayWithoutAgentOrAutomaticHitlConfirmation() {
        ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
        GatewayStudioDataSourceActionInvoker invoker = new GatewayStudioDataSourceActionInvoker(gateway);
        when(gateway.invoke(eq("studio.page.update"), isNull(), anyMap(), anyString(),
                eq("studio-data-proxy"), eq(false), eq("cc-1"), eq(false)))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 9L));

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("pageId", "11");
        Map<String, Object> outcome = invoker.invoke("studio.page.update", input, "rk-1", "cc-1");

        assertEquals("PENDING_CONFIRMATION", outcome.get("status"));
        ArgumentCaptor<Map<String, Object>> argsCaptor = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(gateway).invoke(eq("studio.page.update"), isNull(), argsCaptor.capture(),
                keyCaptor.capture(), eq("studio-data-proxy"), eq(false), eq("cc-1"), eq(false));
        assertEquals("11", argsCaptor.getValue().get("pageId"));
        assertEquals("rk-1", keyCaptor.getValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    void blankRequestKeyGeneratesCallerScopedKeyAndOversizedKeyIsHashed() {
        ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
        GatewayStudioDataSourceActionInvoker invoker = new GatewayStudioDataSourceActionInvoker(gateway);
        when(gateway.invoke(eq("studio.page.list"), isNull(), anyMap(), anyString(),
                eq("studio-data-proxy"), eq(false), isNull(), eq(false)))
                .thenReturn(Map.of("status", "SUCCESS"));

        invoker.invoke("studio.page.list", Map.of(), null, null);
        invoker.invoke("studio.page.list", Map.of(), "k".repeat(300), "  ");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(gateway, org.mockito.Mockito.times(2))
                .invoke(eq("studio.page.list"), isNull(), anyMap(), keyCaptor.capture(),
                        eq("studio-data-proxy"), eq(false), isNull(), eq(false));
        String generated = keyCaptor.getAllValues().get(0);
        assertTrue(generated.startsWith("studio-data-proxy:"));
        String hashed = keyCaptor.getAllValues().get(1);
        assertTrue(hashed.startsWith("studio-data-proxy:"));
        assertTrue(hashed.length() <= 128, "幂等键长度必须 <= 128");
        assertNotEquals("k".repeat(300), hashed);
    }
}
