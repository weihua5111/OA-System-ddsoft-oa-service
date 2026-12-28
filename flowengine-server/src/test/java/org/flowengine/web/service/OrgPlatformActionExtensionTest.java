package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.bo.SysPostBo;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.bo.SysTenantBo;
import org.flowengine.system.domain.bo.SysTenantPackageBo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.OrgGovernanceActionPort;
import org.flowengine.system.service.TenantGovernanceActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

/** 组织/平台治理执行扩展：27 写入参归一化与 BO 映射、别名回退、必填校验与委派。 */
@Tag("local")
class OrgPlatformActionExtensionTest {

    private final OrgGovernanceActionPort org = mock(OrgGovernanceActionPort.class);
    private final TenantGovernanceActionPort tenant = mock(TenantGovernanceActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private OrgPlatformActionExtension extension() {
        return new OrgPlatformActionExtension(provider(org), provider(tenant));
    }

    @Test
    void supportsWriteActionsAndReadActions() {
        OrgPlatformActionExtension ext = extension();
        String[] codes = {"org.dept.create", "org.dept.update", "org.dept.delete",
                "org.position.create", "org.position.update", "org.position.delete",
                "org.role.create", "org.role.update", "org.role.delete", "org.role.status",
                "org.role.data-scope", "org.role.auth-user.grant", "org.role.auth-user.revoke",
                "org.user.create", "org.user.update", "org.user.delete", "org.user.status",
                "org.user.reset-password", "org.user.role.grant",
                "platform.tenant.create", "platform.tenant.update", "platform.tenant.status",
                "platform.tenant.switch", "platform.package.save", "platform.package.status",
                "platform.package.sync", "platform.quota.update"};
        for (String code : codes) {
            assertTrue(ext.supports(code), code);
        }
        // 20261228 修复：组织域/平台域只读动作已由本扩展经 OrgPlatformReadActionService 接入网关
        String[] readCodes = {"org.dept.query", "org.dept.list", "org.tree.query",
                "org.position.query", "org.post.list", "org.role.query", "org.user.query",
                "org.user.detail", "org.user.search", "org.user.role.query",
                "platform.tenant.query", "platform.quota.get"};
        for (String code : readCodes) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("meeting.list"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalStateException.class, () -> ext.execute("unknown", Map.of(), "t1", 1L));
    }

    @Test
    void deptCreateAndUpdateMapBoFields() {
        extension().execute("org.dept.create", Map.of(
                "deptName", "研发部", "orderNum", 1, "parentId", "0", "leader", "7", "status", "0"), "t1", 1L);
        ArgumentCaptor<SysDeptBo> create = ArgumentCaptor.forClass(SysDeptBo.class);
        verify(org).createDept(create.capture());
        assertEquals("研发部", create.getValue().getDeptName());
        assertEquals(1, create.getValue().getOrderNum());
        assertEquals(0L, create.getValue().getParentId());
        assertEquals(7L, create.getValue().getLeader());
        assertEquals("0", create.getValue().getStatus());

        extension().execute("org.dept.update", Map.of("id", "9", "deptName", "研发中心"), "t1", 1L);
        ArgumentCaptor<SysDeptBo> update = ArgumentCaptor.forClass(SysDeptBo.class);
        verify(org).updateDept(update.capture());
        assertEquals(9L, update.getValue().getDeptId());
        assertEquals("研发中心", update.getValue().getDeptName());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("org.dept.create", Map.of("orderNum", 1), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("org.dept.update", Map.of("deptName", "x"), "t1", 1L));
    }

    @Test
    void positionDeleteAcceptsArrayCommaStringAndFallbackId() {
        extension().execute("org.position.delete", Map.of("postIds", List.of(11, 12)), "t1", 1L);
        verify(org).deletePosts(List.of(11L, 12L));

        extension().execute("org.position.delete", Map.of("postIds", "13,14"), "t1", 1L);
        verify(org).deletePosts(List.of(13L, 14L));

        extension().execute("org.position.delete", Map.of("id", 15), "t1", 1L);
        verify(org).deletePosts(List.of(15L));
    }

    @Test
    void positionCreateDefaultsStatusAndRequiresCoreFields() {
        extension().execute("org.position.create", Map.of(
                "deptId", "2", "postCode", "DEV", "postName", "开发", "postSort", 3), "t1", 1L);
        ArgumentCaptor<SysPostBo> captor = ArgumentCaptor.forClass(SysPostBo.class);
        verify(org).createPost(captor.capture());
        assertEquals(2L, captor.getValue().getDeptId());
        assertEquals("DEV", captor.getValue().getPostCode());
        assertEquals("开发", captor.getValue().getPostName());
        assertEquals(3, captor.getValue().getPostSort());
        assertEquals("0", captor.getValue().getStatus());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("org.position.create", Map.of("postName", "缺编码"), "t1", 1L));
    }

    @Test
    void roleUpdateRequiresMenuIdsWhileCreateDefaultsEmpty() {
        extension().execute("org.role.create", Map.of("roleName", "审计员", "roleKey", "auditor",
                "roleSort", 2), "t1", 1L);
        ArgumentCaptor<SysRoleBo> created = ArgumentCaptor.forClass(SysRoleBo.class);
        verify(org).createRole(created.capture());
        assertEquals("审计员", created.getValue().getRoleName());
        assertEquals(0, created.getValue().getMenuIds().length);
        assertEquals("0", created.getValue().getStatus());

        IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                () -> extension().execute("org.role.update", Map.of("roleId", "3"), "t1", 1L));
        assertTrue(missing.getMessage().contains("menuIds"));

        extension().execute("org.role.update", Map.of("roleId", "3", "menuIds", List.of(1, 2)), "t1", 1L);
        ArgumentCaptor<SysRoleBo> updated = ArgumentCaptor.forClass(SysRoleBo.class);
        verify(org).updateRole(updated.capture());
        assertEquals(3L, updated.getValue().getRoleId());
        assertArrayEquals(new Long[]{1L, 2L}, updated.getValue().getMenuIds());
    }

    @Test
    void userActionsMapAliasesAndArrays() {
        extension().execute("org.user.create", Map.of("userName", "zhangsan", "nickName", "张三",
                "password", "Init@2026", "deptId", "4", "phone", "13800000000",
                "roleIds", List.of(2, 3)), "t1", 1L);
        ArgumentCaptor<SysUserBo> created = ArgumentCaptor.forClass(SysUserBo.class);
        verify(org).createUser(created.capture());
        assertEquals("zhangsan", created.getValue().getUserName());
        assertEquals("张三", created.getValue().getNickName());
        assertEquals("Init@2026", created.getValue().getPassword());
        assertEquals("13800000000", created.getValue().getPhonenumber());
        assertArrayEquals(new Long[]{2L, 3L}, created.getValue().getRoleIds());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("org.user.create", Map.of("userName", "a", "nickName", "b"), "t1", 1L));

        extension().execute("org.user.reset-password", Map.of("userId", "8", "password", "New@2026"),
                "t1", 1L);
        verify(org).resetUserPwd(8L, "New@2026");

        extension().execute("org.user.role.grant", Map.of("userId", "8", "roleIds", "2,3"), "t1", 1L);
        verify(org).grantUserRoles(8L, new Long[]{2L, 3L});
    }

    @Test
    void tenantCreateRequiresCoreFieldsAndMapsMaxUsersAlias() {
        extension().execute("platform.tenant.create", Map.of(
                "companyName", "甲公司", "username", "admin", "password", "Init@2026",
                "packageId", "2", "maxUsers", "100"), "t1", 1L);
        ArgumentCaptor<SysTenantBo> created = ArgumentCaptor.forClass(SysTenantBo.class);
        verify(tenant).createTenant(created.capture());
        assertEquals("甲公司", created.getValue().getCompanyName());
        assertEquals("admin", created.getValue().getUsername());
        assertEquals("Init@2026", created.getValue().getPassword());
        assertEquals(2L, created.getValue().getPackageId());
        assertEquals(100L, created.getValue().getAccountCount());
        assertEquals("0", created.getValue().getStatus());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("platform.tenant.create", Map.of("companyName", "缺账号"), "t1", 1L));

        extension().execute("platform.tenant.update", Map.of("id", "6", "companyName", "乙公司"), "t1", 1L);
        ArgumentCaptor<SysTenantBo> updated = ArgumentCaptor.forClass(SysTenantBo.class);
        verify(tenant).updateTenant(updated.capture());
        assertEquals(6L, updated.getValue().getId());
        assertEquals("乙公司", updated.getValue().getCompanyName());
        assertNull(updated.getValue().getStatus());
    }

    @Test
    void tenantStatusAndSwitchSupportFallbackId() {
        extension().execute("platform.tenant.status", Map.of("id", "6", "status", "1"), "t1", 1L);
        ArgumentCaptor<SysTenantBo> status = ArgumentCaptor.forClass(SysTenantBo.class);
        verify(tenant).changeTenantStatus(status.capture());
        assertEquals(6L, status.getValue().getId());
        assertEquals("1", status.getValue().getStatus());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("platform.tenant.status", Map.of("status", "1"), "t1", 1L));

        extension().execute("platform.tenant.switch", Map.of("tenantId", "000000"), "t1", 1L);
        verify(tenant).switchTenant("000000");
        extension().execute("platform.tenant.switch", Map.of("id", 7), "t1", 1L);
        verify(tenant).switchTenant("7");
    }

    @Test
    void packageSaveOnlyMapsRealBoFieldsAndStatusUsesPackageId() {
        extension().execute("platform.package.save", Map.of("packageName", "专业版", "menuIds", List.of(1, 2)),
                "t1", 1L);
        ArgumentCaptor<SysTenantPackageBo> saved = ArgumentCaptor.forClass(SysTenantPackageBo.class);
        verify(tenant).savePackage(saved.capture());
        assertEquals("专业版", saved.getValue().getPackageName());
        assertArrayEquals(new Long[]{1L, 2L}, saved.getValue().getMenuIds());
        assertEquals("0", saved.getValue().getStatus());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("platform.package.status", Map.of("status", "1"), "t1", 1L));

        extension().execute("platform.package.status", Map.of("id", "5", "status", "1"), "t1", 1L);
        ArgumentCaptor<SysTenantPackageBo> status = ArgumentCaptor.forClass(SysTenantPackageBo.class);
        verify(tenant).changePackageStatus(status.capture());
        assertEquals(5L, status.getValue().getPackageId());
        assertEquals("1", status.getValue().getStatus());
    }

    @Test
    void packageSyncAndQuotaUpdateDelegateWithNormalizedNumbers() {
        extension().execute("platform.package.sync", Map.of("tenantId", "000000", "packageId", "2"), "t1", 1L);
        verify(tenant).syncTenantPackage("000000", 2L);

        extension().execute("platform.quota.update", Map.of("tenantId", "000000", "maxUsers", "200",
                "monthlyAiTokens", 5000000, "rateLimitPerMinute", "300"), "t1", 1L);
        verify(tenant).updateQuota("000000", 200L, null, 5000000L, 300);

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("platform.quota.update", Map.of("maxUsers", 1), "t1", 1L));
    }

    @Test
    void missingPortsFailFast() {
        OrgPlatformActionExtension noPorts = new OrgPlatformActionExtension(provider(null), provider(null));
        IllegalStateException orgEx = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("org.dept.delete", Map.of("deptId", "1"), "t1", 1L));
        assertTrue(orgEx.getMessage().contains("ORG_ACTION_PORT_MISSING"));
        IllegalStateException tenantEx = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("platform.tenant.switch", Map.of("tenantId", "000000"), "t1", 1L));
        assertTrue(tenantEx.getMessage().contains("TENANT_ACTION_PORT_MISSING"));
    }
}
