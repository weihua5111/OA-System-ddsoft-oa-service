package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysDigitalEmployee;
import org.flowengine.system.mapper.SysDigitalEmployeeMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-08 数字员工：Manifest 必填、通配符禁止、生命周期、权限收窄升级与回滚。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class DigitalEmployeeActionServiceTest {
    @Mock SysDigitalEmployeeMapper mapper;

    private DigitalEmployeeActionService service() { return new DigitalEmployeeActionService(mapper, new ObjectMapper()); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    private Map<String, Object> manifest(String version, List<String> perms) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "合同审查官"); m.put("owner", "legal"); m.put("version", version);
        m.put("permissions", perms); m.put("kpis", List.of("accuracy>=0.9"));
        m.put("evalSuite", "golden-contract-v1"); m.put("budget", Map.of("tokenBudget", 4000, "costBudget", 1));
        m.put("rollbackVersion", "1.0.0");
        return m;
    }

    @Test
    void registerShouldRejectMissingFieldsAndWildcardPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> bad = manifest("1.0.0", List.of("contract.read"));
            bad.remove("evalSuite");
            ServiceException missing = assertThrows(ServiceException.class, () -> service().register(Map.of("code", "contract-reviewer", "manifest", bad)));
            assertTrue(missing.getMessage().contains("DE_MANIFEST_INVALID"));
            ServiceException wildcard = assertThrows(ServiceException.class, () -> service().register(Map.of(
                "code", "contract-reviewer", "manifest", manifest("1.0.0", List.of("*")))));
            assertTrue(wildcard.getMessage().contains("DE_PERMISSION_CEILING_INVALID"));
            when(mapper.selectOne(any())).thenReturn(null);
            Map<String, Object> out = service().register(Map.of("code", "contract-reviewer", "manifest", manifest("1.0.0", List.of("contract.read"))));
            assertEquals("DRAFT", out.get("status"));
            verify(mapper).insert(any(SysDigitalEmployee.class));
        }
    }

    @Test
    void transitionShouldEnforceLifecycleAndPermissionCeiling() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysDigitalEmployee d = row("DRAFT", "[\"contract.read\"]", "1.0.0");
            when(mapper.selectOne(any())).thenReturn(d);
            assertEquals("GRAY", service().transition("contract-reviewer", "onboard").get("status"));
            assertEquals("ACTIVE", service().transition("contract-reviewer", "activate").get("status"));
            assertThrows(ServiceException.class, () -> service().transition("contract-reviewer", "onboard"));
            assertEquals("DISABLED", service().transition("contract-reviewer", "disable").get("status"));
            assertThrows(ServiceException.class, () -> service().upgrade("contract-reviewer", manifest("1.1.0", List.of("contract.read", "contract.delete"))));
            assertEquals("GRAY", service().upgrade("contract-reviewer", manifest("1.1.0", List.of("contract.read"))).get("status"));
            assertEquals("1.0.0", d.getPreviousVersion());
            Map<String, Object> rb = service().rollback("contract-reviewer");
            assertEquals("ACTIVE", rb.get("status"));
            assertEquals("1.0.0", rb.get("version"));
        }
    }

    private SysDigitalEmployee row(String status, String perms, String version) {
        SysDigitalEmployee d = new SysDigitalEmployee();
        d.setEmployeeId(5L); d.setTenantId("000000"); d.setCode("contract-reviewer"); d.setName("合同审查官");
        d.setOwner("legal"); d.setVersion(version); d.setStatus(status);
        Map<String, Object> m = manifest(version, List.of("contract.read"));
        d.setManifestJson(toJson(m));
        d.setPermissionsJson(perms); d.setKpisJson("[\"accuracy>=0.9\"]");
        d.setEvalSuite("golden-contract-v1"); d.setBudgetJson("{\"tokenBudget\":4000}"); d.setRollbackVersion("1.0.0");
        return d;
    }

    private String toJson(Object o) {
        try { return new ObjectMapper().writeValueAsString(o); } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
