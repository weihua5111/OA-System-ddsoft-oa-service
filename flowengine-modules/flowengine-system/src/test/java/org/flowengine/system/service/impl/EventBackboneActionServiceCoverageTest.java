package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEventConsumeLog;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.domain.SysEventSchema;
import org.flowengine.system.mapper.SysEventConsumeLogMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysEventSchemaMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** D-11 覆盖补齐：EventBackboneActionService 发布/Schema/兼容性/调度/重放/幂等消费全分支。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class EventBackboneActionServiceCoverageTest {

    @Mock SysEventOutboxMapper outboxMapper;
    @Mock SysEventSchemaMapper schemaMapper;
    @Mock SysEventConsumeLogMapper consumeMapper;

    private EventBackboneActionService service() {
        return new EventBackboneActionService(outboxMapper, schemaMapper, consumeMapper, new ObjectMapper());
    }

    private EventBackboneActionService service(ObjectMapper objectMapper) {
        return new EventBackboneActionService(outboxMapper, schemaMapper, consumeMapper, objectMapper);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private void stubEditor(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant) {
        login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    private void stubLister(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant) {
        login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    private static SysEventSchema schemaRow(String version, String schemaJson) {
        SysEventSchema row = new SysEventSchema();
        row.setVersion(version);
        row.setSchemaJson(schemaJson);
        return row;
    }

    private static SysEventOutbox outboxRow(Long outboxId, String eventId, String status, Integer retryCount) {
        SysEventOutbox row = new SysEventOutbox();
        row.setOutboxId(outboxId);
        row.setEventId(eventId);
        row.setStatus(status);
        row.setRetryCount(retryCount);
        return row;
    }

    @Test
    void publishRejectsUnauthenticatedUser() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(null);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().publish("Evt", "1.0.0", "Agg", "1", Map.of("id", "1"), "c"));
            assertTrue(ex.getMessage().contains("EVENT_FORBIDDEN"));
        }
    }

    @Test
    void publishRuntimeRejectsLoginUserWithoutId() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(new LoginUser());
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().publishRuntime("Evt", "1.0.0", "Agg", "1", Map.of(), "c"));
            assertTrue(ex.getMessage().contains("EVENT_FORBIDDEN"));
        }
    }

    @Test
    void publishRuntimeRejectsBlankTenantContext() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            tenant.when(TenantHelper::getTenantId).thenReturn("   ");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().publishRuntime("Evt", "1.0.0", "Agg", "1", Map.of(), "c"));
            assertTrue(ex.getMessage().contains("TENANT_CONTEXT_MISSING"));
        }
    }

    @Test
    void mutatingAndQueryEndpointsRejectMissingPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:other:read"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            assertTrue(assertThrows(ServiceException.class,
                () -> service().publish("Evt", "1.0.0", "Agg", "1", Map.of(), "c"))
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().registerSchema("Evt", "1.0.0", Map.of()))
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().checkCompatibility("Evt", "1.0.0", "2.0.0"))
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().dispatchPending(10))
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().listByCorrelation("c1"))
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().deadLetters())
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().replay("e1"))
                .getMessage().contains("缺少权限"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().consumeOnce("c1", "e1"))
                .getMessage().contains("缺少权限"));
            verifyNoInteractions(outboxMapper, schemaMapper, consumeMapper);
        }
    }

    @Test
    void publishRejectsUserWithoutMenuPermissionSet() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser bare = new LoginUser();
            bare.setUserId(1L);
            login.when(LoginHelper::getLoginUser).thenReturn(bare);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().publish("Evt", "1.0.0", "Agg", "1", Map.of("id", "1"), "c"));
            assertTrue(ex.getMessage().contains("EVENT_FORBIDDEN"));
        }
    }

    @Test
    void publishBySuperAdminDefaultsEnvelopeAndReturnsOutFields() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(true);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(schemaMapper.selectOne(any())).thenReturn(null);
            when(outboxMapper.insert(any(SysEventOutbox.class))).thenAnswer(inv -> {
                SysEventOutbox box = inv.getArgument(0);
                box.setOutboxId(77L);
                return 1;
            });

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("eventId", "evt-custom");
            payload.put("traceId", "trace-1");
            payload.put("id", "1");
            payload.put("tenantId", "spoofed");
            payload.put("event", "ignored-event");
            payload.put("body", Map.of("nestedKey", "nv"));

            Map<String, Object> out = service().publish("Evt", " ", "Agg", null, payload, null);

            assertEquals(77L, out.get("outboxId"));
            assertEquals("evt-custom", out.get("eventId"));
            assertEquals("Evt", out.get("eventType"));
            assertEquals("1.0.0", out.get("eventVersion"));
            assertNotNull(out.get("correlationId"));
            assertEquals("trace-1", out.get("traceId"));
            assertEquals("NEW", out.get("status"));

            ArgumentCaptor<SysEventOutbox> cap = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(cap.capture());
            SysEventOutbox box = cap.getValue();
            assertEquals("000000", box.getTenantId());
            assertEquals("evt-custom", box.getEventId());
            assertEquals("Evt", box.getEventType());
            assertEquals("1.0.0", box.getEventVersion());
            assertEquals("Agg", box.getAggregateType());
            assertNull(box.getAggregateId());
            assertEquals(out.get("correlationId"), box.getCorrelationId());
            assertEquals("NEW", box.getStatus());
            assertEquals(0, box.getRetryCount());
            assertNotNull(box.getCreatedAt());

            Map<?, ?> json = new ObjectMapper().readValue(box.getPayload(), Map.class);
            assertEquals("evt-custom", json.get("eventId"));
            assertEquals("Evt", json.get("event"));
            assertEquals("000000", json.get("tenantId"));
            assertEquals("trace-1", json.get("traceId"));
            assertEquals("1", json.get("id"));
            assertTrue(json.get("body") instanceof Map<?, ?>);
            Map<?, ?> body = (Map<?, ?>) json.get("body");
            assertEquals("nv", body.get("nestedKey"));
            assertEquals("1", body.get("id"));
            assertEquals("trace-1", body.get("traceId"));
            assertFalse(body.containsKey("body"));
            assertFalse(body.containsKey("tenantId"));
            assertFalse(body.containsKey("event"));
        }
    }

    @Test
    void publishGeneratesEventIdAndOmitsTraceIdWhenAbsent() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(null);
            when(outboxMapper.insert(any(SysEventOutbox.class))).thenReturn(1);

            Map<String, Object> out = service().publish("OrderPaid", "2.0.0", "Order", "42",
                Map.of("amount", 10), "corr-x");

            assertNotNull(out.get("eventId"));
            assertEquals("2.0.0", out.get("eventVersion"));
            assertEquals("corr-x", out.get("correlationId"));
            assertFalse(out.containsKey("traceId"));
            assertEquals("NEW", out.get("status"));

            ArgumentCaptor<SysEventOutbox> cap = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(cap.capture());
            SysEventOutbox box = cap.getValue();
            assertEquals(out.get("eventId"), box.getEventId());
            assertEquals("42", box.getAggregateId());
            assertEquals("corr-x", box.getCorrelationId());
            assertFalse(box.getPayload().contains("traceId"));
        }
    }

    @Test
    void publishRejectsMissingEventTypeOrPayload() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            assertTrue(assertThrows(ServiceException.class,
                () -> service().publish(null, "1.0.0", "Agg", "1", Map.of(), "c"))
                .getMessage().contains("EVENT_PAYLOAD_REQUIRED"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().publish("   ", "1.0.0", "Agg", "1", Map.of(), "c"))
                .getMessage().contains("EVENT_PAYLOAD_REQUIRED"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().publish("Evt", "1.0.0", "Agg", "1", null, "c"))
                .getMessage().contains("EVENT_PAYLOAD_REQUIRED"));
            verifyNoInteractions(outboxMapper, schemaMapper);
        }
    }

    @Test
    void publishAcceptsPayloadMatchingSchemaTypes() throws Exception {
        String schemaJson = """
            {
              "required": ["s", "i", "n", "b", "o", "a"],
              "properties": {
                "s": {"type": "string"},
                "i": {"type": "integer"},
                "n": {"type": "number"},
                "b": {"type": "boolean"},
                "o": {"type": "object"},
                "a": {"type": "array"},
                "custom": {"type": "unknown-type"},
                "body": {"type": "object"}
              }
            }
            """;
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(schemaRow("1.0.0", schemaJson));
            when(outboxMapper.insert(any(SysEventOutbox.class))).thenReturn(1);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("s", "text");
            payload.put("i", 1);
            payload.put("n", 1.5);
            payload.put("b", true);
            payload.put("o", Map.of("k", "v"));
            payload.put("a", List.of("x"));
            payload.put("custom", "anything");

            Map<String, Object> out = service().publish("Evt", "1.0.0", "Agg", "1", payload, "c");
            assertEquals("NEW", out.get("status"));
            verify(outboxMapper).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void publishRejectsPayloadMissingRequiredField() {
        String schemaJson = "{\"required\":[\"requiredField\"],\"properties\":{}}";
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(schemaRow("1.0.0", schemaJson));
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().publish("Evt", "1.0.0", "Agg", "1", Map.of("other", "x"), "c"));
            assertTrue(ex.getMessage().contains("EVENT_PAYLOAD_SCHEMA"));
            assertTrue(ex.getMessage().contains("requiredField"));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void publishRejectsPayloadTypeMismatchForAllSchemaTypes() {
        String schemaJson = """
            {
              "properties": {
                "s": {"type": "string"},
                "i": {"type": "integer"},
                "n": {"type": "number"},
                "b": {"type": "boolean"},
                "o": {"type": "object"},
                "a": {"type": "array"}
              }
            }
            """;
        List<Map<String, Object>> badPayloads = List.of(
            Map.of("s", 1),
            Map.of("i", "x"),
            Map.of("n", "x"),
            Map.of("b", "true"),
            Map.of("o", "x"),
            Map.of("a", "x")
        );
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(schemaRow("1.0.0", schemaJson));
            for (Map<String, Object> bad : badPayloads) {
                ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().publish("Evt", "1.0.0", "Agg", "1", bad, "c"));
                assertTrue(ex.getMessage().contains("字段类型不匹配"));
            }
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void publishToleratesMalformedAndNonMapSchemaSections() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            SysEventSchema malformed = schemaRow("1.0.0", "{not-json");
            SysEventSchema partial = schemaRow("1.0.0",
                "{\"required\":\"not-a-list\",\"properties\":\"not-a-map\"}");
            when(schemaMapper.selectOne(any())).thenReturn(malformed, partial);
            when(outboxMapper.insert(any(SysEventOutbox.class))).thenReturn(1);

            assertEquals("NEW", service().publish("Evt", "1.0.0", "Agg", "1", Map.of("k", "v"), "c").get("status"));
            assertEquals("NEW", service().publish("Evt", "1.0.0", "Agg", "1", Map.of("k", "v"), "c").get("status"));
            verify(outboxMapper, times(2)).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void publishRejectsWhenEnvelopeSerializationFails() throws Exception {
        ObjectMapper om = mock(ObjectMapper.class);
        when(om.writeValueAsString(any())).thenThrow(new RuntimeException("boom"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(null);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service(om).publish("Evt", "1.0.0", "Agg", "1", Map.of("id", "1"), "c"));
            assertTrue(ex.getMessage().contains("EVENT_PAYLOAD_INVALID"));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void registerSchemaRejectsInvalidEventTypeAndVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            assertTrue(assertThrows(ServiceException.class,
                () -> service().registerSchema(null, "1.0.0", Map.of()))
                .getMessage().contains("EVENT_SCHEMA_INVALID"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().registerSchema("  ", "1.0.0", Map.of()))
                .getMessage().contains("EVENT_SCHEMA_INVALID"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().registerSchema("Evt", null, Map.of()))
                .getMessage().contains("EVENT_SCHEMA_INVALID"));
            for (String badVersion : List.of("1.0", "v1.0.0", "1.0.0.0", "1.0.0-rc1")) {
                assertTrue(assertThrows(ServiceException.class,
                    () -> service().registerSchema("Evt", badVersion, Map.of()))
                    .getMessage().contains("EVENT_SCHEMA_INVALID"));
            }
            verifyNoInteractions(schemaMapper);
        }
    }

    @Test
    void registerSchemaRejectsBreakingChangeAgainstLatestVersion() {
        String oldJson = """
            {"properties":{"id":{"type":"string","enum":["A","B"]},"removed":{"type":"string"},"weird":"x"},
             "required":["id"]}
            """;
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(schemaRow("1.0.0", oldJson));

            Map<String, Object> newId = new LinkedHashMap<>();
            newId.put("type", "integer");
            newId.put("enum", List.of("A"));
            Map<String, Object> newProps = new LinkedHashMap<>();
            newProps.put("id", newId);
            newProps.put("weird", Map.of("type", "string"));
            newProps.put("added", Map.of("type", "string"));
            Map<String, Object> newSchema = new LinkedHashMap<>();
            newSchema.put("properties", newProps);
            newSchema.put("required", List.of("id", "added", "newReq"));

            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().registerSchema("Evt", "2.0.0", newSchema));
            assertTrue(ex.getMessage().contains("EVENT_SCHEMA_BREAKING"));
            assertTrue(ex.getMessage().contains("property removed: removed"));
            assertTrue(ex.getMessage().contains("type changed: id"));
            assertTrue(ex.getMessage().contains("enum value removed: id=B"));
            assertTrue(ex.getMessage().contains("required field added: added"));
            assertTrue(ex.getMessage().contains("required field added: newReq"));
            verify(schemaMapper, never()).selectCount(any());
            verify(schemaMapper, never()).insert(any(SysEventSchema.class));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void registerSchemaRejectsExistingVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any()))
                .thenReturn(schemaRow("1.0.0", "{\"properties\":{\"id\":{\"type\":\"string\"}}}"));
            when(schemaMapper.selectCount(any())).thenReturn(1L);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().registerSchema("Evt", "1.0.0",
                    Map.of("properties", Map.of("id", Map.of("type", "string")))));
            assertTrue(ex.getMessage().contains("EVENT_SCHEMA_EXISTS"));
            verify(schemaMapper, never()).insert(any(SysEventSchema.class));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void registerSchemaPersistsCompatibleVersionsAndReturnsMetadata() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            SysEventSchema old = schemaRow("0.9.0",
                "{\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}");
            when(schemaMapper.selectOne(any())).thenReturn(null, old);
            when(schemaMapper.selectCount(any())).thenReturn(0L);
            AtomicLong ids = new AtomicLong(50L);
            when(schemaMapper.insert(any(SysEventSchema.class))).thenAnswer(inv -> {
                SysEventSchema row = inv.getArgument(0);
                row.setSchemaId(ids.incrementAndGet());
                return 1;
            });

            Map<String, Object> schema = new LinkedHashMap<>();
            schema.put("properties", Map.of("id", Map.of("type", "string")));
            schema.put("required", List.of("id"));

            Map<String, Object> first = service().registerSchema("Evt", "1.0.0", schema);
            assertEquals(51L, first.get("schemaId"));
            assertEquals("Evt", first.get("eventType"));
            assertEquals("1.0.0", first.get("version"));
            assertEquals(Boolean.TRUE, first.get("compatible"));
            assertNotNull(first.get("checksum"));
            assertEquals(64, String.valueOf(first.get("checksum")).length());

            Map<String, Object> second = service().registerSchema("Evt", "1.0.0", schema);
            assertEquals(52L, second.get("schemaId"));
            assertEquals(Boolean.TRUE, second.get("compatible"));

            ArgumentCaptor<SysEventSchema> cap = ArgumentCaptor.forClass(SysEventSchema.class);
            verify(schemaMapper, times(2)).insert(cap.capture());
            SysEventSchema inserted = cap.getAllValues().get(0);
            assertEquals("000000", inserted.getTenantId());
            assertEquals("Evt", inserted.getEventType());
            assertEquals("1.0.0", inserted.getVersion());
            assertEquals("ACTIVE", inserted.getStatus());
            assertNotNull(inserted.getCreatedAt());
            assertEquals(first.get("checksum"), inserted.getChecksum());
            Map<?, ?> persisted = new ObjectMapper().readValue(inserted.getSchemaJson(), Map.class);
            assertTrue(persisted.get("properties") instanceof Map<?, ?>);
            assertTrue(((Map<?, ?>) persisted.get("properties")).containsKey("id"));
        }
    }

    @Test
    void registerSchemaRejectsWhenSerializationFails() throws Exception {
        ObjectMapper om = mock(ObjectMapper.class);
        when(om.writeValueAsString(any())).thenThrow(new RuntimeException("boom"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(null);
            when(schemaMapper.selectCount(any())).thenReturn(0L);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service(om).registerSchema("Evt", "1.0.0", Map.of("k", "v")));
            assertTrue(ex.getMessage().contains("EVENT_SCHEMA_INVALID"));
            verify(schemaMapper, never()).insert(any(SysEventSchema.class));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void checkCompatibilityRejectsMissingSchemaVersions() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubLister(login, tenant);
            SysEventSchema old = schemaRow("1.0.0", "{\"properties\":{\"id\":{\"type\":\"string\"}}}");
            SysEventSchema neo = schemaRow("2.0.0", "{\"properties\":{\"id\":{\"type\":\"string\"}}}");
            when(schemaMapper.selectOne(any())).thenReturn(old, null, null, neo);

            ServiceException missingNeo = assertThrows(ServiceException.class,
                () -> service().checkCompatibility("Evt", "1.0.0", "2.0.0"));
            assertTrue(missingNeo.getMessage().contains("EVENT_SCHEMA_NOT_FOUND"));
            ServiceException missingOld = assertThrows(ServiceException.class,
                () -> service().checkCompatibility("Evt", "1.0.0", "2.0.0"));
            assertTrue(missingOld.getMessage().contains("EVENT_SCHEMA_NOT_FOUND"));
            verify(schemaMapper, times(4)).selectOne(any());
        }
    }

    @Test
    void checkCompatibilityReportsViolationsAndCompatibleResults() {
        String oldJson = """
            {"properties":{
              "id":{"type":"string","enum":["A","B"]},
              "removed":{"type":"string"},
              "weird":"not-a-map",
              "same":{"type":"string"}},
             "required":["id"]}
            """;
        String newJson = """
            {"properties":{
              "id":{"type":"integer","enum":["A"]},
              "weird":{"type":"string"},
              "same":{"type":"string"}},
             "required":["id","newReq"]}
            """;
        String compatibleOld = "{\"properties\":{\"a\":{\"type\":\"string\"}},\"required\":\"not-a-list\"}";
        String compatibleNew = "{\"properties\":{\"a\":{\"type\":\"string\"}}}";
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubLister(login, tenant);
            when(schemaMapper.selectOne(any())).thenReturn(
                schemaRow("1.0.0", oldJson), schemaRow("2.0.0", newJson),
                schemaRow("1.0.0", compatibleOld), schemaRow("2.0.0", compatibleNew));

            Map<String, Object> bad = service().checkCompatibility("Evt", "1.0.0", "2.0.0");
            assertEquals("Evt", bad.get("eventType"));
            assertEquals("1.0.0", bad.get("fromVersion"));
            assertEquals("2.0.0", bad.get("toVersion"));
            assertEquals(Boolean.FALSE, bad.get("compatible"));
            @SuppressWarnings("unchecked")
            List<String> violations = (List<String>) bad.get("violations");
            assertTrue(violations.contains("property removed: removed"));
            assertTrue(violations.contains("type changed: id"));
            assertTrue(violations.contains("enum value removed: id=B"));
            assertTrue(violations.contains("required field added: newReq"));

            Map<String, Object> ok = service().checkCompatibility("Evt", "1.0.0", "2.0.0");
            assertEquals(Boolean.TRUE, ok.get("compatible"));
            assertEquals(List.of(), ok.get("violations"));
        }
    }

    @Test
    void dispatchPendingSkipsUnclaimedRowsAndCountsPublished() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(outboxMapper.selectList(any())).thenReturn(List.of(
                outboxRow(1L, "e1", "NEW", 0),
                outboxRow(2L, "e2", "NEW", 0)));
            when(outboxMapper.update(isNull(), any())).thenReturn(0, 1, 1);

            Map<String, Object> out = service().dispatchPending(10);
            assertEquals(2, out.get("scanned"));
            assertEquals(1, out.get("published"));
            assertEquals(0, out.get("failed"));
            assertEquals(0, out.get("dead"));
            verify(outboxMapper, times(3)).update(isNull(), any());
        }
    }

    @Test
    void dispatchPendingClampsLimitAndReturnsZeroCounts() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(outboxMapper.selectList(any())).thenReturn(List.of());

            Map<String, Object> low = service().dispatchPending(0);
            assertEquals(0, low.get("scanned"));
            assertEquals(0, low.get("published"));
            assertEquals(0, low.get("failed"));
            assertEquals(0, low.get("dead"));
            Map<String, Object> high = service().dispatchPending(9999);
            assertEquals(0, high.get("scanned"));
            verify(outboxMapper, times(2)).selectList(any());
        }
    }

    @Test
    void dispatchPendingMarksFailedAndDeadWithTruncatedErrors() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(outboxMapper.selectList(any())).thenReturn(List.of(
                outboxRow(1L, "e1", "NEW", null),
                outboxRow(2L, "e2", "NEW", 4),
                outboxRow(3L, "e3", "NEW", 2)));
            String longMsg = "x".repeat(650);
            when(outboxMapper.update(isNull(), any())).thenReturn(1)
                .thenThrow(new RuntimeException(longMsg)).thenReturn(1)
                .thenReturn(1).thenThrow(new RuntimeException("boom")).thenReturn(1)
                .thenReturn(1).thenThrow(new RuntimeException()).thenReturn(1);

            Map<String, Object> out = service().dispatchPending(10);
            assertEquals(3, out.get("scanned"));
            assertEquals(0, out.get("published"));
            assertEquals(2, out.get("failed"));
            assertEquals(1, out.get("dead"));
            verify(outboxMapper, times(9)).update(isNull(), any());
        }
    }

    @Test
    void listByCorrelationAndDeadLettersMapOutboxRows() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubLister(login, tenant);
            LocalDateTime created = LocalDateTime.of(2026, 12, 1, 10, 0);
            LocalDateTime published = LocalDateTime.of(2026, 12, 1, 10, 5);
            SysEventOutbox row = outboxRow(11L, "e-11", "PUBLISHED", 2);
            row.setEventType("Evt");
            row.setEventVersion("1.2.3");
            row.setAggregateType("Agg");
            row.setAggregateId("99");
            row.setCorrelationId("corr-1");
            row.setCreatedAt(created);
            row.setPublishedAt(published);
            SysEventOutbox dead = outboxRow(12L, "e-12", "DEAD", 5);
            dead.setCorrelationId("corr-1");
            when(outboxMapper.selectList(any())).thenReturn(List.of(row), List.of(dead));

            List<Map<String, Object>> correlated = service().listByCorrelation("corr-1");
            assertEquals(1, correlated.size());
            Map<String, Object> m = correlated.get(0);
            assertEquals(11L, m.get("outboxId"));
            assertEquals("e-11", m.get("eventId"));
            assertEquals("Evt", m.get("eventType"));
            assertEquals("1.2.3", m.get("eventVersion"));
            assertEquals("Agg", m.get("aggregateType"));
            assertEquals("99", m.get("aggregateId"));
            assertEquals("corr-1", m.get("correlationId"));
            assertEquals("PUBLISHED", m.get("status"));
            assertEquals(2, m.get("retryCount"));
            assertEquals(created, m.get("createdAt"));
            assertEquals(published, m.get("publishedAt"));

            List<Map<String, Object>> deadLetters = service().deadLetters();
            assertEquals(1, deadLetters.size());
            assertEquals(12L, deadLetters.get(0).get("outboxId"));
            assertEquals("DEAD", deadLetters.get(0).get("status"));
            assertEquals(5, deadLetters.get(0).get("retryCount"));
            verify(outboxMapper, times(2)).selectList(any());
        }
    }

    @Test
    void replayRejectsUnknownEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(outboxMapper.selectOne(any())).thenReturn(null);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().replay("ghost"));
            assertTrue(ex.getMessage().contains("EVENT_NOT_FOUND"));
            verify(outboxMapper, never()).updateById(any(SysEventOutbox.class));
        }
    }

    @Test
    void replayResetsStatusAndReturnsMappedRow() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            SysEventOutbox row = outboxRow(21L, "e-21", "DEAD", 5);
            row.setLastError("boom");
            row.setPublishedAt(LocalDateTime.now());
            when(outboxMapper.selectOne(any())).thenReturn(row);

            Map<String, Object> out = service().replay("e-21");
            assertEquals(21L, out.get("outboxId"));
            assertEquals("e-21", out.get("eventId"));
            assertEquals("NEW", out.get("status"));
            assertEquals(0, out.get("retryCount"));
            assertNull(row.getLastError());
            assertNull(row.getPublishedAt());
            verify(outboxMapper).updateById(row);
        }
    }

    @Test
    void consumeOnceRejectsInvalidArgsAndMissingEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            List<String[]> invalidPairs = List.<String[]>of(
                new String[]{null, "e1"},
                new String[]{" ", "e1"},
                new String[]{"c1", null},
                new String[]{"c1", " "});
            for (String[] pair : invalidPairs) {
                ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().consumeOnce(pair[0], pair[1]));
                assertTrue(ex.getMessage().contains("EVENT_CONSUME_INVALID"));
            }
            verifyNoInteractions(outboxMapper, consumeMapper);

            when(outboxMapper.selectOne(any())).thenReturn(null);
            ServiceException missing = assertThrows(ServiceException.class,
                () -> service().consumeOnce("c1", "ghost"));
            assertTrue(missing.getMessage().contains("EVENT_NOT_FOUND"));
            verify(consumeMapper, never()).insert(any(SysEventConsumeLog.class));
        }
    }

    @Test
    void consumeOnceIsIdempotentAndPersistsFirstConsumption() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubEditor(login, tenant);
            when(outboxMapper.selectOne(any())).thenReturn(outboxRow(31L, "e-31", "PUBLISHED", 0));
            when(consumeMapper.selectCount(any())).thenReturn(1L, 0L);

            Map<String, Object> duplicate = service().consumeOnce("consumer-1", "e-31");
            assertEquals(Boolean.TRUE, duplicate.get("duplicate"));
            assertEquals(Boolean.FALSE, duplicate.get("executed"));
            verify(consumeMapper, never()).insert(any(SysEventConsumeLog.class));

            Map<String, Object> first = service().consumeOnce("consumer-1", "e-31");
            assertEquals(Boolean.FALSE, first.get("duplicate"));
            assertEquals(Boolean.TRUE, first.get("executed"));
            ArgumentCaptor<SysEventConsumeLog> cap = ArgumentCaptor.forClass(SysEventConsumeLog.class);
            verify(consumeMapper).insert(cap.capture());
            SysEventConsumeLog log = cap.getValue();
            assertEquals("000000", log.getTenantId());
            assertEquals("consumer-1", log.getConsumer());
            assertEquals("e-31", log.getEventId());
            assertNotNull(log.getConsumedAt());
        }
    }
}
