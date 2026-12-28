package org.flowengine.system.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.service.EventBackboneActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D3ClassicRestAudit 全分支单测（D-11 覆盖率：整类行覆盖 >=85%）。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D3ClassicRestAuditTest {

    @Mock D3AuditTrailService auditTrail;
    @Mock EventBackboneActionPort eventBackbone;

    @Test
    void currentTraceIdPrefersMdcAndGeneratesUuidWhenAbsent() {
        MDC.put("traceId", "mdc-1");
        try {
            assertEquals("mdc-1", D3ClassicRestAudit.currentTraceId());
            MDC.remove("traceId");
            String generated = D3ClassicRestAudit.currentTraceId();
            assertFalse(generated.isBlank());
            assertTrue(generated.length() >= 32, "无 MDC 时应生成 UUID: " + generated);
        } finally {
            MDC.remove("traceId");
        }
    }

    @Test
    void buildActionEventPayloadIncludesSemanticAndChannelMetadata() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("instId", "i-1");
        Map<String, Object> payload = D3ClassicRestAudit.buildActionEventPayload(
                "workflow.instance.start", "L2", "000000", 101L, "classic-rest", false,
                "req-1", "trace-1", Map.of("title", "t"), out);
        assertEquals("workflow.instance.start", payload.get("action"));
        assertEquals("1.0.0", payload.get("version"));
        assertEquals("L2", payload.get("risk"));
        assertEquals("000000", payload.get("tenantId"));
        assertEquals(101L, payload.get("actorId"));
        assertEquals("classic-rest", payload.get("caller"));
        assertEquals(false, payload.get("agent"));
        assertEquals("req-1", payload.get("requestKey"));
        assertEquals("trace-1", payload.get("traceId"));
        assertEquals(64, String.valueOf(payload.get("paramsDigest")).length());
        assertEquals(64, String.valueOf(payload.get("resultDigest")).length());
        Map<String, Object> nullIo = D3ClassicRestAudit.buildActionEventPayload(
                "workflow.instance.start", "L2", "000000", null, "classic-rest", true,
                null, null, null, null);
        assertEquals(64, String.valueOf(nullIo.get("paramsDigest")).length());
        assertEquals(64, String.valueOf(nullIo.get("resultDigest")).length());
    }

    @Test
    void publishDeclaredEventHandlesNullBackboneSuccessNullEventIdAndFailure() {
        assertNull(D3ClassicRestAudit.publishDeclaredEvent(null, "E", "1.0.0", "T", "a1", Map.of(), "c1"));
        when(eventBackbone.publishRuntime("E", "1.0.0", "T", "a1", Map.of("k", "v"), "c1"))
                .thenReturn(Map.of("eventId", "evt-1"));
        assertEquals("evt-1", D3ClassicRestAudit.publishDeclaredEvent(
                eventBackbone, "E", "1.0.0", "T", "a1", Map.of("k", "v"), "c1"));
        when(eventBackbone.publishRuntime("E2", "1.0.0", "T", "a2", Map.of(), "c2"))
                .thenReturn(Map.of());
        assertNull(D3ClassicRestAudit.publishDeclaredEvent(
                eventBackbone, "E2", "1.0.0", "T", "a2", Map.of(), "c2"));
        when(eventBackbone.publishRuntime("E3", "1.0.0", "T", "a3", Map.of(), "c3"))
                .thenReturn(null);
        assertNull(D3ClassicRestAudit.publishDeclaredEvent(
                eventBackbone, "E3", "1.0.0", "T", "a3", Map.of(), "c3"));
        when(eventBackbone.publishRuntime("E4", "1.0.0", "T", "a4", Map.of(), "c4"))
                .thenThrow(new IllegalStateException("boom"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> D3ClassicRestAudit.publishDeclaredEvent(
                        eventBackbone, "E4", "1.0.0", "T", "a4", Map.of(), "c4"));
        assertTrue(ex.getMessage().contains("ACTION_EVENT_PUBLISH_FAILED"));
        assertTrue(ex.getMessage().contains("boom"));
        when(eventBackbone.publishRuntime("E5", "1.0.0", "T", "a5", Map.of(), "c5"))
                .thenThrow(new IllegalStateException());
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> D3ClassicRestAudit.publishDeclaredEvent(
                        eventBackbone, "E5", "1.0.0", "T", "a5", Map.of(), "c5"));
        assertTrue(ex2.getMessage().contains("IllegalStateException"));
    }

    @Test
    void nullAuditTrailSkipsRecording() {
        assertNull(D3ClassicRestAudit.recordSuccess(null, "d30101.save", "L1", "COMMAND",
                "req-skip", Map.of("a", 1), Map.of("id", 1), 5L));
    }

    @Test
    void recordsWithRequestKeyAndNullInputOutputClampsDuration() {
        when(auditTrail.record(any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), anyBoolean(), anyInt(), any(), any(), anyBoolean(), any()))
                .thenReturn("aud-1");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(9L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            String id = D3ClassicRestAudit.recordSuccess(auditTrail, "d30101.save", "L1", "COMMAND",
                    "req-1", null, null, -10L);
            assertEquals("aud-1", id);
            verify(auditTrail).record(eq("000000"), eq("d30101.save"), eq("req-1"), eq(9L),
                    eq("CLASSIC_REST"), eq("classic-rest"), isNull(), isNull(), isNull(),
                    anyString(), anyString(), eq(true), eq(0), isNull(), isNull(), eq(false), any());
        }
    }

    @Test
    void traceIdFallsBackToMdcThenGeneratedUuid() {
        when(auditTrail.record(any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), anyBoolean(), anyInt(), any(), any(), anyBoolean(), any()))
                .thenReturn("aud-2", "aud-3");
        MDC.put("traceId", "mdc-trace-1");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(9L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            D3ClassicRestAudit.recordSuccess(auditTrail, "d30101.save", "L1", "COMMAND",
                    "   ", Map.of(), Map.of(), 1L);
            ArgumentCaptor<String> traceCap = ArgumentCaptor.forClass(String.class);
            verify(auditTrail).record(any(), any(), traceCap.capture(), any(), any(), any(), any(), any(), any(),
                    any(), any(), anyBoolean(), anyInt(), any(), any(), anyBoolean(), any());
            assertEquals("mdc-trace-1", traceCap.getValue());

            MDC.remove("traceId");
            D3ClassicRestAudit.recordSuccess(auditTrail, "d30101.save", "L1", "COMMAND",
                    null, Map.of(), Map.of(), 1L);
            ArgumentCaptor<String> generatedCap = ArgumentCaptor.forClass(String.class);
            verify(auditTrail, org.mockito.Mockito.times(2)).record(any(), any(), generatedCap.capture(),
                    any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean(), anyInt(),
                    any(), any(), anyBoolean(), any());
            String generated = generatedCap.getValue();
            assertFalse(generated.isBlank());
            assertTrue(generated.length() >= 32, "traceId 应回退为 UUID: " + generated);
        } finally {
            MDC.remove("traceId");
        }
    }

    @Test
    void unserializableInputFailsFastWithSerializeError() {
        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("object", new Object());
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(9L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> D3ClassicRestAudit.recordSuccess(auditTrail, "d30101.save", "L1", "COMMAND",
                            "req-bad", bad, Map.of(), 1L));
            assertTrue(ex.getMessage().contains("AUDIT_SERIALIZE_FAILED"));
        }
    }
}
