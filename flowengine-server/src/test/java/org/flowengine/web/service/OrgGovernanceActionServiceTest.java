package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.system.service.ISysPostService;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.system.service.ISysTenantService;
import org.flowengine.system.service.ISysUserService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.ObjectProvider;

/** D0-02-01 组织/部门/岗位/用户/角色 Action Mesh 单元验收。 */
@Tag("dev")
class OrgGovernanceActionServiceTest {

    private final ISysDeptService dept = mock(ISysDeptService.class);
    private final ISysPostService post = mock(ISysPostService.class);
    private final ISysUserService user = mock(ISysUserService.class);
    private final ISysRoleService role = mock(ISysRoleService.class);
    private final ISysTenantService tenant = mock(ISysTenantService.class);
    private final AiEventOutbox outbox = mock(AiEventOutbox.class);

    @SuppressWarnings("unchecked")
    private OrgGovernanceActionService service() {
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        return new OrgGovernanceActionService(dept, post, user, role, tenant, provider);
    }

    @Test
    void createDept_superAdmin_shouldDelegateAndEmitTenantEvent() {
        OrgGovernanceActionService s = service();
        SysDeptBo bo = new SysDeptBo();
        bo.setDeptId(11L);
        bo.setDeptName("研发部");
        bo.setParentId(1L);
        when(dept.checkDeptNameUnique(bo)).thenReturn(true);
        when(dept.insertDept(bo)).thenReturn(1);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> t = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            login.when(() -> LoginHelper.isSuperAdmin(7L)).thenReturn(true);
            t.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            s.createDept(bo);
        }
        ArgumentCaptor<OutboxMessage> captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox).append(captor.capture());
        assertEquals("DeptCreated", captor.getValue().eventType());
        assertEquals("tenant-A", captor.getValue().tenantId());
        assertEquals("Dept", captor.getValue().aggregateType());
        assertTrue(captor.getValue().payloadJson().contains("\"deptId\":11"));
    }

    @Test
    void createUser_withRequiredPermission_shouldCheckQuotaAndEmitEvent() {
        OrgGovernanceActionService s = service();
        SysUserBo bo = new SysUserBo();
        bo.setUserId(21L);
        bo.setUserName("alice");
        bo.setNickName("Alice");
        bo.setPassword("secret");
        bo.setDeptId(11L);
        LoginUser loginUser = new LoginUser();
        loginUser.setMenuPermission(Set.of("system:user:add"));
        when(user.checkUserNameUnique(bo)).thenReturn(true);
        when(tenant.checkAccountBalance("tenant-A")).thenReturn(true);
        when(user.insertUser(bo)).thenReturn(1);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> t = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            login.when(() -> LoginHelper.isSuperAdmin(7L)).thenReturn(false);
            login.when(LoginHelper::getLoginUser).thenReturn(loginUser);
            t.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            s.createUser(bo);
        }
        verify(tenant).checkAccountBalance("tenant-A");
        ArgumentCaptor<OutboxMessage> captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox).append(captor.capture());
        assertEquals("UserCreated", captor.getValue().eventType());
        assertTrue(bo.getPassword().startsWith("$2"));
    }

    @Test
    void createUser_withoutPermission_shouldFailClosedBeforeWriteAndEvent() {
        OrgGovernanceActionService s = service();
        SysUserBo bo = new SysUserBo();
        bo.setUserName("bob");
        bo.setPassword("secret");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> t = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            login.when(() -> LoginHelper.isSuperAdmin(7L)).thenReturn(false);
            login.when(LoginHelper::getLoginUser).thenReturn(null);
            t.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            ServiceException e = assertThrows(ServiceException.class, () -> s.createUser(bo));
            assertTrue(e.getMessage().contains("[ORG_FORBIDDEN]"));
        }
        verify(user, never()).insertUser(any());
        verify(outbox, never()).append(any());
    }

    @Test
    void createRole_shouldEmitRoleCreatedAndKeepChineseName() {
        OrgGovernanceActionService s = service();
        SysRoleBo bo = new SysRoleBo();
        bo.setRoleId(31L);
        bo.setRoleName("组织管理员");
        bo.setRoleKey("org_admin");
        when(role.checkRoleNameUnique(bo)).thenReturn(true);
        when(role.checkRoleKeyUnique(bo)).thenReturn(true);
        when(role.insertRole(bo)).thenReturn(1);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> t = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            login.when(() -> LoginHelper.isSuperAdmin(7L)).thenReturn(true);
            t.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            s.createRole(bo);
        }
        ArgumentCaptor<OutboxMessage> captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox).append(captor.capture());
        assertEquals("RoleCreated", captor.getValue().eventType());
        assertTrue(captor.getValue().payloadJson().contains("组织管理员"));
    }

    @Test
    void missingTenantContext_shouldRejectWithTenantCode() {
        OrgGovernanceActionService s = service();
        SysDeptBo bo = new SysDeptBo();
        bo.setDeptName("X");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> t = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            login.when(() -> LoginHelper.isSuperAdmin(7L)).thenReturn(true);
            t.when(TenantHelper::getTenantId).thenReturn(null);
            ServiceException e = assertThrows(ServiceException.class, () -> s.createDept(bo));
            assertTrue(e.getMessage().contains("TENANT_CONTEXT_MISSING"));
        }
        verify(dept, never()).insertDept(any());
    }
}