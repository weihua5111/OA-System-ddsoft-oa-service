package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3FormDesign;
import org.flowengine.system.mapper.D3FormDesignMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AbstractD3SliceService 模板方法单测：权限/租户隔离、幂等与 DuplicateKey 竞态兜底、
 * 状态机守卫、乐观锁条件更新、HITL 确认令牌绑定、查询过滤与结果包装。
 */
@Tag("dev")
@Tag("local")
class AbstractD3SliceServiceCoverageTest {

    private D3FormDesignMapper mapper;
    private D3ActionSupport support;
    private D3ConfirmationStore confirmations;
    private D3SecuritySupport security;
    private TestSliceService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mapper = mock(D3FormDesignMapper.class);
        support = mock(D3ActionSupport.class);
        confirmations = mock(D3ConfirmationStore.class);
        security = new D3SecuritySupport("0123456789abcdef");
        service = new TestSliceService(mapper, support, security, confirmations);
        objectMapper = new ObjectMapper();
    }

    private static D3FormDesign row(Long id, String tenantId, String status, Integer version) {
        D3FormDesign r = new D3FormDesign();
        r.setId(id);
        r.setTenantId(tenantId);
        r.setBizKey("biz-" + id);
        r.setStatus(status);
        r.setOrigin("HUMAN");
        r.setVersion(version);
        return r;
    }

    @Test
    @SuppressWarnings("unchecked")
    void queryAppliesTenantStatusBizKeyAndOrdering() {
        when(support.requirePermission("test:query")).thenReturn("tenant-1");
        List<D3FormDesign> rows = List.of(row(1L, "tenant-1", "DRAFT", 1));
        when(mapper.selectList(any())).thenReturn(rows);

        List<D3FormDesign> found = service.query("DRAFT", "BIZ-1");

        assertSame(rows, found);
        verify(support).requirePermission("test:query");
        ArgumentCaptor<QueryWrapper<D3FormDesign>> captor =
                (ArgumentCaptor) ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        QueryWrapper<D3FormDesign> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("tenant_id ="), sql);
        assertTrue(sql.contains("status ="), sql);
        assertTrue(sql.contains("biz_key ="), sql);
        assertTrue(sql.contains("ORDER BY updated_at DESC"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("tenant-1"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("DRAFT"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("BIZ-1"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void queryOmitsBlankStatusAndBizKeyFilters() {
        when(support.requirePermission("test:query")).thenReturn("tenant-1");
        when(mapper.selectList(any())).thenReturn(List.of());

        assertTrue(service.query(null, "  ").isEmpty());
        assertTrue(service.query(" ", null).isEmpty());

        ArgumentCaptor<QueryWrapper<D3FormDesign>> captor =
                (ArgumentCaptor) ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper, times(2)).selectList(captor.capture());
        for (QueryWrapper<D3FormDesign> wrapper : captor.getAllValues()) {
            String sql = wrapper.getSqlSegment();
            assertTrue(sql.contains("tenant_id ="), sql);
            assertFalse(sql.contains("status"), sql);
            assertFalse(sql.contains("biz_key"), sql);
            assertTrue(sql.contains("ORDER BY updated_at DESC"), sql);
            assertTrue(wrapper.getParamNameValuePairs().containsValue("tenant-1"));
        }
    }

    @Test
    void saveInsertsRowAndPublishesOutboxEvent() {
        when(support.requirePermission("test:write")).thenReturn("tenant-1");
        when(support.actorId()).thenReturn(7L);
        when(mapper.insert(any(D3FormDesign.class))).thenAnswer(invocation -> {
            D3FormDesign inserted = invocation.getArgument(0);
            inserted.setId(55L);
            return 1;
        });

        Map<String, Object> out = service.save("BIZ-1", "{\"a\":1}", "req-1", false);

        assertEquals(true, out.get("success"));
        assertEquals(55L, out.get("id"));
        assertEquals("BIZ-1", out.get("bizKey"));
        assertEquals("DRAFT", out.get("status"));
        assertEquals("HUMAN", out.get("origin"));
        assertEquals(1, out.get("version"));
        assertEquals(false, out.get("idempotent"));
        assertEquals(1, service.guardSaveCalls);

        ArgumentCaptor<D3FormDesign> rowCaptor = ArgumentCaptor.forClass(D3FormDesign.class);
        verify(mapper).insert(rowCaptor.capture());
        D3FormDesign saved = rowCaptor.getValue();
        assertEquals("tenant-1", saved.getTenantId());
        assertEquals("BIZ-1", saved.getBizKey());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals("HUMAN", saved.getOrigin());
        assertEquals("{\"a\":1}", saved.getPayloadJson());
        assertEquals("{}", saved.getSnapshotJson());
        assertEquals(1, saved.getVersion());
        assertEquals("req-1", saved.getRequestKey());
        assertEquals(7L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertEquals(saved.getCreatedAt(), saved.getUpdatedAt());

        ArgumentCaptor<Object> bodyCaptor = ArgumentCaptor.forClass(Object.class);
        verify(support).appendEvent(eq("TestSaved"), eq("TestSlice"), eq("55"), eq("tenant-1"),
                bodyCaptor.capture());
        Map<?, ?> body = (Map<?, ?>) bodyCaptor.getValue();
        assertEquals("BIZ-1", body.get("bizKey"));
        assertEquals("DRAFT", body.get("status"));
        assertEquals("HUMAN", body.get("origin"));
    }

    @Test
    void saveWithBlankRequestKeyAndAiOriginSkipsIdempotencyLookupAndDefaultsPayload() {
        when(support.requirePermission("test:write")).thenReturn("tenant-1");
        when(support.actorId()).thenReturn(null);
        when(mapper.insert(any(D3FormDesign.class))).thenAnswer(invocation -> {
            D3FormDesign inserted = invocation.getArgument(0);
            inserted.setId(56L);
            return 1;
        });

        Map<String, Object> out = service.save("BIZ-2", "   ", "  ", true);

        assertEquals("AI_DRAFT", out.get("origin"));
        assertEquals(false, out.get("idempotent"));
        verify(mapper, never()).selectOne(any());

        ArgumentCaptor<D3FormDesign> rowCaptor = ArgumentCaptor.forClass(D3FormDesign.class);
        verify(mapper).insert(rowCaptor.capture());
        D3FormDesign saved = rowCaptor.getValue();
        assertEquals("{}", saved.getPayloadJson());
        assertNull(saved.getRequestKey());
        assertNull(saved.getCreatedBy());
        assertEquals("AI_DRAFT", saved.getOrigin());
        verify(support).appendEvent(eq("TestSaved"), eq("TestSlice"), eq("56"), eq("tenant-1"), any());
    }

    @Test
    void saveReturnsExistingRowWhenRequestKeyAlreadyProcessed() {
        when(support.requirePermission("test:write")).thenReturn("tenant-1");
        D3FormDesign existing = row(10L, "tenant-1", "ACTIVE", 3);
        when(mapper.selectOne(any())).thenReturn(existing);

        Map<String, Object> out = service.save("BIZ-1", "{}", "req-1", false);

        assertEquals(true, out.get("idempotent"));
        assertEquals(10L, out.get("id"));
        assertEquals("ACTIVE", out.get("status"));
        assertEquals(3, out.get("version"));
        assertEquals(0, service.guardSaveCalls);
        verify(mapper, never()).insert(any(D3FormDesign.class));
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    @Test
    void saveRecoversFromDuplicateKeyRaceWhenRacedRowExists() {
        when(support.requirePermission("test:write")).thenReturn("tenant-1");
        when(support.actorId()).thenReturn(7L);
        D3FormDesign raced = row(11L, "tenant-1", "DRAFT", 1);
        when(mapper.selectOne(any())).thenReturn(null, raced);
        when(mapper.insert(any(D3FormDesign.class))).thenThrow(new DuplicateKeyException("uk_request_key"));

        Map<String, Object> out = service.save("BIZ-1", "{}", "req-1", false);

        assertEquals(true, out.get("idempotent"));
        assertEquals(11L, out.get("id"));
        verify(mapper, times(2)).selectOne(any());
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    @Test
    void saveThrowsIdempotencyConflictWhenRaceRowCannotBeLocated() {
        when(support.requirePermission("test:write")).thenReturn("tenant-1");
        when(support.actorId()).thenReturn(7L);
        when(mapper.selectOne(any())).thenReturn(null);
        when(mapper.insert(any(D3FormDesign.class))).thenThrow(new DuplicateKeyException("duplicate"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.save("BIZ-1", "{}", "req-1", false));

        assertTrue(ex.getMessage().contains("[D3_IDEMPOTENCY_CONFLICT]"), ex.getMessage());
        verify(mapper, times(2)).selectOne(any());
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void actUpdatesRowWithOptimisticVersionAndPublishesDetail() {
        when(support.requirePermission("test:act")).thenReturn("tenant-1");
        D3FormDesign row = row(10L, "tenant-1", "DRAFT", 1);
        when(mapper.selectById(10L)).thenReturn(row);
        when(mapper.update(any(D3FormDesign.class), any())).thenReturn(1);

        Map<String, Object> out = service.act(10L, "submit", "{\"x\":1}");

        assertEquals(true, out.get("success"));
        assertEquals(10L, out.get("id"));
        assertEquals("ACTIVE", out.get("status"));
        assertEquals(2, out.get("version"));
        assertEquals(false, out.get("idempotent"));
        assertEquals("ok", out.get("detail"));
        assertEquals("ACTIVE", row.getStatus());
        assertEquals(2, row.getVersion());
        assertNotNull(row.getUpdatedAt());
        assertEquals(1, service.guardActCalls);
        verify(confirmations, never()).consume(any(), any(), any(), any(), any(), any(), any());

        ArgumentCaptor<UpdateWrapper<D3FormDesign>> wrapperCaptor =
                (ArgumentCaptor) ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(mapper).update(eq(row), wrapperCaptor.capture());
        String where = wrapperCaptor.getValue().getSqlSegment();
        assertTrue(where.contains("id ="), where);
        assertTrue(where.contains("tenant_id ="), where);
        assertTrue(where.contains("version ="), where);
        verify(support).appendEvent(eq("submit"), eq("TestSlice"), eq("10"), eq("tenant-1"), any());
    }

    @Test
    void actSetsVersionToOneWhenRowVersionIsNull() {
        when(support.requirePermission("test:act")).thenReturn("tenant-1");
        D3FormDesign row = row(12L, "tenant-1", "DRAFT", null);
        when(mapper.selectById(12L)).thenReturn(row);
        when(mapper.update(any(D3FormDesign.class), any())).thenReturn(1);

        Map<String, Object> out = service.act(12L, "submit", "{}");

        assertEquals(1, out.get("version"));
        assertEquals(1, row.getVersion());
        verify(support).appendEvent(eq("submit"), eq("TestSlice"), eq("12"), eq("tenant-1"), any());
    }

    @Test
    void actRejectsMissingIdMissingRowAndCrossTenantRow() {
        when(support.requirePermission("test:act")).thenReturn("tenant-1");

        ServiceException idEx = assertThrows(ServiceException.class,
                () -> service.act(null, "submit", "{}"));
        assertTrue(idEx.getMessage().contains("[D3_ID_REQUIRED]"), idEx.getMessage());
        verify(mapper, never()).selectById(any());

        when(mapper.selectById(99L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.act(99L, "submit", "{}"));
        assertTrue(missing.getMessage().contains("[D3_NOT_FOUND]"), missing.getMessage());

        when(mapper.selectById(10L)).thenReturn(row(10L, "other-tenant", "DRAFT", 1));
        ServiceException crossTenant = assertThrows(ServiceException.class,
                () -> service.act(10L, "submit", "{}"));
        assertTrue(crossTenant.getMessage().contains("[D3_NOT_FOUND]"), crossTenant.getMessage());

        verify(mapper, never()).update(any(), any());
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    @Test
    void actRejectsVersionConflictWhenConditionalUpdateAffectsNoRow() {
        when(support.requirePermission("test:act")).thenReturn("tenant-1");
        D3FormDesign row = row(10L, "tenant-1", "DRAFT", 1);
        when(mapper.selectById(10L)).thenReturn(row);
        when(mapper.update(any(D3FormDesign.class), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.act(10L, "submit", "{}"));

        assertTrue(ex.getMessage().contains("[D3_VERSION_CONFLICT]"), ex.getMessage());
        assertEquals(2, row.getVersion());
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    @Test
    void actRejectsIllegalStateTransitionFromGuardAct() {
        when(support.requirePermission("test:act")).thenReturn("tenant-1");
        D3FormDesign row = row(10L, "tenant-1", "DRAFT", 1);
        when(mapper.selectById(10L)).thenReturn(row);
        service.onGuardAct = (r, action) -> {
            r.setStatus("UNKNOWN");
            return new LinkedHashMap<>();
        };

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.act(10L, "submit", "{}"));

        assertTrue(ex.getMessage().contains("[D3_STATE_MISMATCH]"), ex.getMessage());
        verify(mapper, never()).update(any(), any());
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    @Test
    void actConsumesConfirmationTokenBoundToPayloadAndUsesMappedEventName() throws Exception {
        ConfirmingSliceService confirming =
                new ConfirmingSliceService(mapper, support, security, confirmations);
        when(support.requirePermission("test:act")).thenReturn("tenant-1");
        when(support.actorId()).thenReturn(9L);
        D3FormDesign row = row(10L, "tenant-1", "DRAFT", 1);
        when(mapper.selectById(10L)).thenReturn(row);
        String payload = "{\"b\":2,\"confirmToken\":\"tok-1\",\"a\":1}";
        when(support.parseJson(payload)).thenReturn(objectMapper.readTree(payload));
        when(mapper.update(any(D3FormDesign.class), any())).thenReturn(1);

        Map<String, Object> out = confirming.act(10L, "approve", payload);

        assertEquals("ACTIVE", out.get("status"));
        assertEquals(2, out.get("version"));
        assertEquals("ok", out.get("detail"));
        String expectedDigest = security.confirmDigest("approve", "TestSlice", "10", payload);
        verify(confirmations).consume(eq("tenant-1"), eq("tok-1"), eq("approve"), eq("TestSlice"),
                eq("10"), eq(expectedDigest), eq(9L));
        verify(support).appendEvent(eq("TestApproved"), eq("TestSlice"), eq("10"), eq("tenant-1"), any());
    }

    @Test
    void actStopsBeforeUpdateWhenConfirmationIsRejected() throws Exception {
        ConfirmingSliceService confirming =
                new ConfirmingSliceService(mapper, support, security, confirmations);
        when(support.requirePermission("test:act")).thenReturn("tenant-1");
        when(support.actorId()).thenReturn(9L);
        D3FormDesign row = row(10L, "tenant-1", "DRAFT", 1);
        when(mapper.selectById(10L)).thenReturn(row);
        String payload = "{}";
        when(support.parseJson(payload)).thenReturn(objectMapper.readTree(payload));
        doThrow(new ServiceException("[D3_CONFIRM_REQUIRED] 高风险操作需人工确认令牌"))
                .when(confirmations).consume(any(), any(), any(), any(), any(), any(), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> confirming.act(10L, "approve", payload));

        assertTrue(ex.getMessage().contains("[D3_CONFIRM_REQUIRED]"), ex.getMessage());
        verify(mapper, never()).update(any(), any());
        verify(support, never()).appendEvent(any(), any(), any(), any(), any());
    }

    /** 最小具体子类：不覆写 requiresConfirmation/actEventName，用于覆盖抽象类默认行为。 */
    private static class TestSliceService extends AbstractD3SliceService<D3FormDesign> {
        int guardSaveCalls;
        int guardActCalls;
        Consumer<D3FormDesign> onGuardSave = row -> { };
        BiFunction<D3FormDesign, String, Map<String, Object>> onGuardAct = (row, action) -> {
            row.setStatus("ACTIVE");
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("detail", "ok");
            return detail;
        };

        TestSliceService(D3FormDesignMapper mapper, D3ActionSupport support,
                         D3SecuritySupport security, D3ConfirmationStore confirmations) {
            super(mapper, support, security, confirmations);
        }

        @Override
        protected String permQuery() {
            return "test:query";
        }

        @Override
        protected String permWrite() {
            return "test:write";
        }

        @Override
        protected String permAct() {
            return "test:act";
        }

        @Override
        protected String aggregateType() {
            return "TestSlice";
        }

        @Override
        protected String saveEvent() {
            return "TestSaved";
        }

        @Override
        protected Map<String, Set<String>> stateTransitions() {
            return Map.of("DRAFT", Set.of("ACTIVE"), "ACTIVE", Set.of("DRAFT"));
        }

        @Override
        protected void guardSave(D3FormDesign row, String bizKey, String payloadJson, boolean aiOriginated) {
            guardSaveCalls++;
            onGuardSave.accept(row);
        }

        @Override
        protected Map<String, Object> guardAct(D3FormDesign row, String action, String payloadJson) {
            guardActCalls++;
            return onGuardAct.apply(row, action);
        }

        @Override
        protected D3FormDesign newEmptyRow() {
            return new D3FormDesign();
        }
    }

    /** 覆写确认门禁与事件名映射的子类。 */
    private static class ConfirmingSliceService extends TestSliceService {
        ConfirmingSliceService(D3FormDesignMapper mapper, D3ActionSupport support,
                               D3SecuritySupport security, D3ConfirmationStore confirmations) {
            super(mapper, support, security, confirmations);
        }

        @Override
        protected boolean requiresConfirmation(String action) {
            return "approve".equals(action);
        }

        @Override
        protected String actEventName(String action) {
            return "approve".equals(action) ? "TestApproved" : action;
        }
    }
}
