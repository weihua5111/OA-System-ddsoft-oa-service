package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysD2NoticePolicy;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.mapper.SysD2NoticePolicyMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.service.D2BusinessDelegate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** D2-07-01 真双轨 + sys_d2_notice_policy 受控记录不变量单测：闸门/幂等/委派/投影/事件/状态流转/租户隔离。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D2NoticeActionServiceTest {

    @Mock SysD2AiProjectionMapper projectionMapper;
    @Mock SysD2NoticePolicyMapper policyMapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock D2BusinessDelegate delegate;

    private static final class DelegateProvider implements ObjectProvider<D2BusinessDelegate> {
        private final D2BusinessDelegate target;
        DelegateProvider(D2BusinessDelegate target) { this.target = target; }
        @Override public D2BusinessDelegate getIfAvailable() { return target; }
    }

    private D2ActionSupport support(D2BusinessDelegate target) {
        return new D2ActionSupport(outboxMapper, projectionMapper, new ObjectMapper(),
                new DelegateProvider(target));
    }

    private D2NoticeActionService service(D2BusinessDelegate target) {
        return new D2NoticeActionService(projectionMapper, policyMapper, support(target));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void shouldRejectWithoutPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("unrelated:perm"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).publishPolicy("制度标题", "v1", "正文", "rk1"));
            assertTrue(ex.getMessage().contains("D2_FORBIDDEN"));
            verifyNoInteractions(delegate, policyMapper, projectionMapper);
        }
    }

    @Test
    void shouldReplayIdempotently() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection existing = new SysD2AiProjection();
            existing.setId(99L);
            existing.setTenantId("000000");
            existing.setAction("notice.publish");
            existing.setPayloadJson("{\"bizId\":\"B-EXIST\"}");
            when(projectionMapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> result = service(delegate).publishPolicy("制度标题", "v1", "正文", "rk1");
            assertEquals(true, result.get("idempotent"));
            assertEquals("B-EXIST", result.get("bizId"));
            assertEquals(99L, result.get("projectionId"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
            verify(policyMapper, never()).insert(any(SysD2NoticePolicy.class));
        }
    }

    @Test
    void shouldRejectUnsafeInput() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).publishPolicy("制度标题", "", "正文", "rk1"));
            assertTrue(ex.getMessage().contains("D2_NOTICE_VERSION_REQUIRED"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
            verify(policyMapper, never()).insert(any(SysD2NoticePolicy.class));
        }
    }

    @Test
    void shouldFailClosedWhenDelegateMissing() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(null).publishPolicy("制度标题", "v1", "正文", "rk1"));
            assertTrue(ex.getMessage().contains("D2_DELEGATE_NOT_WIRED"));
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
            verify(policyMapper, never()).insert(any(SysD2NoticePolicy.class));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldDelegateAndRecordProjection() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(delegate.execute(eq("notice.publish"), eq("000000"), eq(1L), anyMap()))
                    .thenReturn(Map.of("id", 7L, "bizKey", "v1", "status", "ACTIVE", "success", true));
            Map<String, Object> result = service(delegate).publishPolicy("制度标题", "v1", "正文", "rk1");
            assertEquals(true, result.get("success"));
            assertEquals(false, result.get("idempotent"));
            assertEquals("ACTIVE", result.get("status"));
            assertEquals(7L, result.get("id"));
            ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
            verify(delegate).execute(eq("notice.publish"), eq("000000"), eq(1L), args.capture());
            assertEquals("PUBLISH", args.getValue().get("operation"));
            assertEquals("v1", args.getValue().get("bizKey"));
            assertEquals("v1", args.getValue().get("docCode"));
            assertEquals("制度标题", args.getValue().get("title"));
            assertEquals("正文", args.getValue().get("content"));
            assertEquals("rk1", args.getValue().get("requestKey"));
            verify(projectionMapper).insert(any(SysD2AiProjection.class));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D2NoticePublished", ev.getValue().getEventType());
            assertEquals("D2NoticePolicy", ev.getValue().getAggregateType());
            verify(policyMapper, never()).insert(any(SysD2NoticePolicy.class));
        }
    }

    @Test
    void shouldQueryTenantScopedProjections() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection row = new SysD2AiProjection();
            row.setId(1L); row.setTenantId("000000"); row.setAction("notice.publish");
            when(projectionMapper.selectList(any())).thenReturn(List.of(row));
            assertEquals(1, service(delegate).query("APPLIED").size());
            verify(projectionMapper).selectList(any());
        }
    }

    @Test
    void shouldSavePolicyAsDraft() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            doAnswer(inv -> {
                SysD2NoticePolicy row = inv.getArgument(0);
                row.setId(55L);
                return 1;
            }).when(policyMapper).insert(any(SysD2NoticePolicy.class));
            Map<String, Object> result = service(delegate).applyPolicy(
                    "SAVE", "DOC-001", null, null, "{\"content\":\"制度正文\"}", "rk-save");
            assertEquals(true, result.get("success"));
            assertEquals(false, result.get("idempotent"));
            assertEquals(55L, result.get("id"));
            assertEquals("DOC-001", result.get("bizKey"));
            assertEquals("DRAFT", result.get("status"));
            ArgumentCaptor<SysD2NoticePolicy> saved = ArgumentCaptor.forClass(SysD2NoticePolicy.class);
            verify(policyMapper).insert(saved.capture());
            SysD2NoticePolicy row = saved.getValue();
            assertEquals("000000", row.getTenantId());
            assertEquals(1L, row.getOwnerId());
            assertEquals("DOC-001", row.getBizKey());
            assertEquals("DRAFT", row.getStatus());
            assertEquals("{\"content\":\"制度正文\"}", row.getPayloadJson());
            assertEquals("rk-save", row.getRequestKey());
            assertNotNull(row.getCreatedAt());
            assertNotNull(row.getUpdatedAt());
            verifyNoInteractions(delegate);
        }
    }

    @Test
    void shouldReplayPolicyByRequestKeyOnDuplicateSubmit() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2NoticePolicy existing = new SysD2NoticePolicy();
            existing.setId(88L);
            existing.setTenantId("000000");
            existing.setBizKey("DOC-001");
            existing.setStatus("DRAFT");
            existing.setRequestKey("rk-dup");
            when(policyMapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> result = service(delegate).applyPolicy(
                    "SAVE", "DOC-001", null, null, "{}", "rk-dup");
            assertEquals(true, result.get("idempotent"));
            assertEquals(88L, result.get("id"));
            assertEquals("DRAFT", result.get("status"));
            verify(policyMapper, never()).insert(any(SysD2NoticePolicy.class));
            verifyNoInteractions(delegate);
        }
    }

    @Test
    void shouldReplayDuplicateKeyAsIdempotent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2NoticePolicy existing = new SysD2NoticePolicy();
            existing.setId(77L);
            existing.setTenantId("000000");
            existing.setBizKey("DOC-002");
            existing.setStatus("DRAFT");
            existing.setRequestKey("rk-race");
            when(policyMapper.selectOne(any())).thenReturn(null, existing);
            doThrow(new DuplicateKeyException("uk_notice_req"))
                    .when(policyMapper).insert(any(SysD2NoticePolicy.class));
            Map<String, Object> result = service(delegate).applyPolicy(
                    "SAVE", "DOC-002", null, null, "{}", "rk-race");
            assertEquals(true, result.get("idempotent"));
            assertEquals(77L, result.get("id"));
            verify(policyMapper).insert(any(SysD2NoticePolicy.class));
        }
    }

    @Test
    void shouldPublishPolicyAndArchivePreviousActiveVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2NoticePolicy previous = new SysD2NoticePolicy();
            previous.setId(4L);
            previous.setTenantId("000000");
            previous.setBizKey("v2");
            previous.setStatus("ACTIVE");
            when(policyMapper.selectList(any())).thenReturn(List.of(previous));
            doAnswer(inv -> {
                SysD2NoticePolicy row = inv.getArgument(0);
                row.setId(66L);
                return 1;
            }).when(policyMapper).insert(any(SysD2NoticePolicy.class));
            Map<String, Object> result = service(delegate).applyPolicy(
                    "PUBLISH", "v2", "制度标题", "正文", null, "rk-pub");
            assertEquals("ACTIVE", result.get("status"));
            assertEquals(66L, result.get("id"));
            assertEquals("ARCHIVED", previous.getStatus());
            verify(policyMapper).updateById(previous);
            ArgumentCaptor<SysD2NoticePolicy> saved = ArgumentCaptor.forClass(SysD2NoticePolicy.class);
            verify(policyMapper).insert(saved.capture());
            SysD2NoticePolicy row = saved.getValue();
            assertEquals("000000", row.getTenantId());
            assertEquals("v2", row.getBizKey());
            assertEquals("ACTIVE", row.getStatus());
            assertTrue(row.getPayloadJson().contains("\"docCode\":\"v2\""));
            assertTrue(row.getPayloadJson().contains("制度标题"));
            assertTrue(row.getPayloadJson().contains("正文"));
        }
    }

    @Test
    void shouldTransitionPolicyStatus() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2NoticePolicy row = new SysD2NoticePolicy();
            row.setId(10L);
            row.setTenantId("000000");
            row.setBizKey("v3");
            row.setStatus("DRAFT");
            when(policyMapper.selectById(10L)).thenReturn(row);
            when(policyMapper.selectList(any())).thenReturn(List.of());
            Map<String, Object> pending = service(delegate).transition(10L, "PENDING_REVIEW");
            assertEquals("PENDING_REVIEW", pending.get("status"));
            assertEquals("PENDING_REVIEW", row.getStatus());
            Map<String, Object> active = service(delegate).transition(10L, "ACTIVE");
            assertEquals("ACTIVE", active.get("status"));
            assertEquals("ACTIVE", row.getStatus());
            verify(policyMapper, times(2)).updateById(row);
            verify(outboxMapper, times(2)).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldRejectInvalidStateTransition() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2NoticePolicy row = new SysD2NoticePolicy();
            row.setId(11L);
            row.setTenantId("000000");
            row.setBizKey("v4");
            row.setStatus("ARCHIVED");
            when(policyMapper.selectById(11L)).thenReturn(row);
            ServiceException terminal = assertThrows(ServiceException.class,
                    () -> service(delegate).transition(11L, "ACTIVE"));
            assertTrue(terminal.getMessage().contains("D2_NOTICE_STATE_INVALID"));
            ServiceException unknown = assertThrows(ServiceException.class,
                    () -> service(delegate).transition(11L, "UNKNOWN"));
            assertTrue(unknown.getMessage().contains("D2_NOTICE_STATE_INVALID"));
            assertEquals("ARCHIVED", row.getStatus());
            verify(policyMapper, never()).updateById(any(SysD2NoticePolicy.class));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void shouldRejectCrossTenantPolicyTransition() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2NoticePolicy foreign = new SysD2NoticePolicy();
            foreign.setId(12L);
            foreign.setTenantId("999999");
            foreign.setBizKey("v5");
            foreign.setStatus("DRAFT");
            when(policyMapper.selectById(12L)).thenReturn(foreign);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).transition(12L, "PENDING_REVIEW"));
            assertTrue(ex.getMessage().contains("D2_NOTICE_NOT_FOUND"));
            verify(policyMapper, never()).updateById(any(SysD2NoticePolicy.class));
            verifyNoInteractions(outboxMapper);
        }
    }

    @Test
    void shouldRejectInvalidPayloadOnSave() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("notice:options:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).save("DOC-3", "not-json", "rk-bad"));
            assertTrue(ex.getMessage().contains("D2_NOTICE_PAYLOAD_INVALID"));
            verifyNoInteractions(delegate);
            verify(policyMapper, never()).insert(any(SysD2NoticePolicy.class));
        }
    }
}
