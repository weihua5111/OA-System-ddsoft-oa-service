package org.flowengine.web.service;

import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio AI 草稿 REST 兼容入口到 Action Gateway 的委派验收。 */
@Tag("local")
class StudioAiDraftActionGatewayAdapterTest {

    @Test
    void applyDelegatesToActionGatewayWithSchemaArgsAndGeneratedRequestKey() {
        ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
        when(gateway.invoke(eq("studio.ai.draft.apply"), isNull(), anyMap(), anyString(),
                eq("studio-rest"), eq(false), isNull(), eq(false)))
                .thenReturn(Map.of("status", "SUCCESS", "invocationId", 11L));
        StudioAiDraftActionGatewayAdapter adapter = new StudioAiDraftActionGatewayAdapter(gateway);

        Map<String, Object> outcome = adapter.apply("121", 3, "首页改版", null, null);

        assertEquals("SUCCESS", outcome.get("status"));
        assertEquals(11L, outcome.get("invocationId"));
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(gateway).invoke(eq("studio.ai.draft.apply"), isNull(), args.capture(),
                key.capture(), eq("studio-rest"), eq(false), isNull(), eq(false));
        assertEquals(Map.of("draftId", "121", "revision", 3, "versionLabel", "首页改版"), args.getValue());
        assertTrue(key.getValue().startsWith("studio-rest:"));
    }

    @Test
    void rollbackPreservesExplicitRequestKeyAndGatewayStatus() {
        ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
        Map<String, Object> pending = Map.of("status", "PENDING_CONFIRMATION", "hitlId", 77L);
        when(gateway.invoke(eq("studio.ai.draft.rollback"), isNull(), anyMap(), eq("req-rollback"),
                eq("studio-rest"), eq(false), eq("code-77"), eq(false))).thenReturn(pending);
        StudioAiDraftActionGatewayAdapter adapter = new StudioAiDraftActionGatewayAdapter(gateway);

        Map<String, Object> outcome = adapter.rollback("121", "req-rollback", "code-77");

        assertEquals(pending, outcome);
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(gateway).invoke(eq("studio.ai.draft.rollback"), isNull(), args.capture(), eq("req-rollback"),
                eq("studio-rest"), eq(false), eq("code-77"), eq(false));
        assertEquals(Map.of("draftId", "121"), args.getValue());
    }
}
