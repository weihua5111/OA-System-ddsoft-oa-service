package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysConfig;
import org.flowengine.system.domain.SysConfigVersion;
import org.flowengine.system.domain.bo.SysConfigBo;
import org.flowengine.system.mapper.SysConfigMapper;
import org.flowengine.system.mapper.SysConfigVersionMapper;
import org.flowengine.system.service.ISysConfigService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D0-03-01 配置版本/审计/AI确认契约测试。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ConfigGovernanceActionServiceTest {

    @Mock ISysConfigService configService;
    @Mock SysConfigVersionMapper versionMapper;
    @Mock SysConfigMapper configMapper;

    private ConfigGovernanceActionService service() {
        return new ConfigGovernanceActionService(configService, versionMapper, configMapper);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void aiUpdateWithoutConfirmShouldFailBeforeWriteAndVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysConfigBo bo = new SysConfigBo();
            bo.setConfigId(10L); bo.setConfigKey("demo.key"); bo.setConfigName("demo"); bo.setConfigValue("v2");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().updateConfig(bo, true, null));
            assertTrue(ex.getMessage().contains("CONFIG_CONFIRM_REQUIRED"));
            verify(configService, never()).updateConfig(any());
            verify(versionMapper, never()).insert(any(SysConfigVersion.class));
        }
    }

    @Test
    void aiUpdateWithConfirmShouldWriteAndRecordVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysConfig current = new SysConfig();
            current.setConfigId(10L); current.setConfigKey("demo.key"); current.setConfigName("demo"); current.setConfigValue("v1");
            when(configMapper.selectById(10L)).thenReturn(current);
            SysConfigVersion latest = new SysConfigVersion();
            latest.setVersionNo(1);
            when(versionMapper.selectOne(any())).thenReturn(null, latest);
            SysConfigBo bo = new SysConfigBo();
            bo.setConfigId(10L); bo.setConfigKey("demo.key"); bo.setConfigName("demo"); bo.setConfigValue("v2");
            service().updateConfig(bo, true, "AI-CONFIRM:demo.key");
            verify(configService).updateConfig(bo);
            ArgumentCaptor<SysConfigVersion> cap = ArgumentCaptor.forClass(SysConfigVersion.class);
            verify(versionMapper, org.mockito.Mockito.times(2)).insert(cap.capture());
            assertEquals("BEFORE_UPDATE", cap.getAllValues().get(0).getChangeType());
            assertEquals("UPDATE", cap.getAllValues().get(1).getChangeType());
            assertEquals("v1", cap.getAllValues().get(0).getConfigValue());
            assertEquals("v2", cap.getAllValues().get(1).getConfigValue());
            assertEquals(1, cap.getAllValues().get(0).getVersionNo());
            assertEquals(2, cap.getAllValues().get(1).getVersionNo());
        }
    }

    @Test
    void withoutPermissionShouldRejectWithConfigForbidden() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysConfigBo bo = new SysConfigBo();
            bo.setConfigId(10L); bo.setConfigKey("demo.key"); bo.setConfigValue("v2");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().updateConfig(bo, false, null));
            assertTrue(ex.getMessage().contains("CONFIG_FORBIDDEN"));
        }
    }
}