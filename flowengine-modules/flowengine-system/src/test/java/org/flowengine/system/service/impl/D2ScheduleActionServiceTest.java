package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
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

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** D2-04-01 真双轨行为不变量单测：闸门/幂等/委派/投影/事件。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D2ScheduleActionServiceTest {

    @Mock SysD2AiProjectionMapper projectionMapper;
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

    private D2ScheduleActionService service(D2BusinessDelegate target) {
        return new D2ScheduleActionService(projectionMapper, support(target));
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
                    () -> service(delegate).createSchedule("站会", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1"));
            assertTrue(ex.getMessage().contains("D2_FORBIDDEN"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }
    }

    @Test
    void shouldReplayIdempotently() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("crm:schedule:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection existing = new SysD2AiProjection();
            existing.setId(99L);
            existing.setTenantId("000000");
            existing.setAction("schedule.create");
            existing.setPayloadJson("{\"bizId\":\"B-EXIST\"}");
            when(projectionMapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> result = service(delegate).createSchedule("站会", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1");
            assertEquals(true, result.get("idempotent"));
            assertEquals("B-EXIST", result.get("bizId"));
            assertEquals(99L, result.get("projectionId"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }
    }

    @Test
    void shouldRejectUnsafeInput() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("crm:schedule:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).createSchedule("", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1"));
            assertTrue(ex.getMessage().contains("D2_SCHEDULE_TITLE_REQUIRED"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }
    }

    @Test
    void shouldFailClosedWhenDelegateMissing() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("crm:schedule:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(null).createSchedule("站会", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1"));
            assertTrue(ex.getMessage().contains("D2_DELEGATE_NOT_WIRED"));
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }
    }

    @Test
    void shouldDelegateAndRecordProjection() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("crm:schedule:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(delegate.execute(eq("schedule.create"), eq("000000"), eq(1L), anyMap()))
                    .thenReturn(Map.of("bizId", "B-NEW"));
            Map<String, Object> result = service(delegate).createSchedule("站会", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1");
            assertEquals(true, result.get("success"));
            assertEquals(false, result.get("idempotent"));
            assertEquals("B-NEW", result.get("bizId"));
            verify(delegate).execute(eq("schedule.create"), eq("000000"), eq(1L), anyMap());
            verify(projectionMapper).insert(any(SysD2AiProjection.class));
            verify(outboxMapper).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldQueryTenantScopedProjections() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("task:schedule:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection row = new SysD2AiProjection();
            row.setId(1L); row.setTenantId("000000"); row.setAction("schedule.create");
            when(projectionMapper.selectList(any())).thenReturn(List.of(row));
            assertEquals(1, service(delegate).query("APPLIED").size());
            verify(projectionMapper).selectList(any());
        }
    }
}
