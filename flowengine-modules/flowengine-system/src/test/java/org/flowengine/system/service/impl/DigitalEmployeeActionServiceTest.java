package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysDigitalEmployee;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.mapper.SysDigitalEmployeeMapper;
import org.flowengine.system.mapper.SysEvalRunMapper;
import org.flowengine.system.mapper.SysEvalSuiteMapper;
import org.flowengine.system.mapper.SysEvolutionProposalMapper;
import org.flowengine.system.mapper.SysReleasePlanMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-08 数字员工：Manifest 必填、通配符禁止、生命周期、权限收窄升级与回滚。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class DigitalEmployeeActionServiceTest {
    @Mock SysDigitalEmployeeMapper mapper;
    @Mock SysEvalSuiteMapper suiteMapper;
    @Mock SysEvalRunMapper runMapper;
    @Mock SysReleasePlanMapper releaseMapper;
    @Mock SysEvolutionProposalMapper proposalMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** LambdaUpdateWrapper 需要 SysDigitalEmployee 的 TableInfo/lambda 缓存（单测无 MyBatis 启动流程，需手工灌一次）。 */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(SysDigitalEmployee.class.getName());
        TableInfoHelper.initTableInfo(assistant, SysDigitalEmployee.class);
    }

    private DigitalEmployeeActionService service() {
        EvalOpsActionService evalOps = new EvalOpsActionService(suiteMapper, runMapper, releaseMapper, proposalMapper, objectMapper);
        return new DigitalEmployeeActionService(mapper, objectMapper, evalOps);
    }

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

    private SysEvalRun evalRun(String suite, String version, String status, boolean gate) {
        SysEvalRun r = new SysEvalRun();
        r.setRunId(1L); r.setTenantId("000000"); r.setSuiteCode(suite); r.setTargetType("AGENT");
        r.setTargetVersion(version); r.setStatus(status); r.setScore(new BigDecimal("0.95")); r.setGatePassed(gate);
        return r;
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
            // 未评测不得激活
            ServiceException blocked = assertThrows(ServiceException.class, () -> service().transition("contract-reviewer", "activate"));
            assertTrue(blocked.getMessage().contains("DE_EVAL_GATE_FAILED"));
            assertEquals("GRAY", d.getStatus());
            when(runMapper.selectList(any())).thenReturn(List.of(evalRun("golden-contract-v1", "1.0.0", "PASSED", true)));
            assertEquals("ACTIVE", service().transition("contract-reviewer", "activate").get("status"));
            assertThrows(ServiceException.class, () -> service().transition("contract-reviewer", "onboard"));
            assertEquals("DISABLED", service().transition("contract-reviewer", "disable").get("status"));
            assertThrows(ServiceException.class, () -> service().upgrade("contract-reviewer", manifest("1.1.0", List.of("contract.read", "contract.delete"))));
            assertEquals("GRAY", service().upgrade("contract-reviewer", manifest("1.1.0", List.of("contract.read"))).get("status"));
            assertEquals("1.0.0", d.getPreviousVersion());
            Map<String, Object> rb = service().rollback("contract-reviewer");
            // 回滚只恢复 Manifest/版本，不得绕过评测门禁直接上线：必须回到 GRAY
            assertEquals("GRAY", rb.get("status"));
            assertEquals("1.0.0", rb.get("version"));
            assertTrue(String.valueOf(rb.get("rollbackStatusReason")).contains("GRAY"));
            assertEquals("GRAY", d.getStatus());
        }
    }

    @Test
    void activateShouldRequirePassingEvalSuiteForTheEmployee() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysDigitalEmployee d = row("GRAY", "[\"contract.read\"]", "1.0.0");
            when(mapper.selectOne(any())).thenReturn(d);
            SysEvalRun failedRun = evalRun("golden-contract-v1", "1.0.0", "FAILED", false);
            SysEvalRun passedRun = evalRun("golden-contract-v1", "1.0.0", "PASSED", true);
            when(runMapper.selectList(any())).thenReturn(List.of()).thenReturn(List.of(failedRun)).thenReturn(List.of(passedRun));

            ServiceException noRun = assertThrows(ServiceException.class, () -> service().transition("contract-reviewer", "activate"));
            assertTrue(noRun.getMessage().contains("DE_EVAL_GATE_FAILED"));
            assertTrue(noRun.getMessage().contains("no_eval_run"));
            assertEquals("GRAY", d.getStatus());
            ServiceException failedGate = assertThrows(ServiceException.class, () -> service().transition("contract-reviewer", "activate"));
            assertTrue(failedGate.getMessage().contains("DE_EVAL_GATE_FAILED"));
            assertTrue(failedGate.getMessage().contains("eval_gate_failed"));
            assertEquals("GRAY", d.getStatus());
            assertEquals("ACTIVE", service().transition("contract-reviewer", "activate").get("status"));
        }
    }

    @Test
    void bootstrapRosterShouldNotActivateUnevaluatedEmployees() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null);
            when(mapper.selectList(any())).thenReturn(List.of());
            Map<String, Object> out = service().bootstrapRoster();
            assertEquals(10, out.get("total"));
            assertEquals(0L, out.get("active"));
            // 本轮范围内无已映射能力码的岗位必须如实计数，不得编造能力码
            assertEquals(7, out.get("withoutMappedCapability"));
            ArgumentCaptor<SysDigitalEmployee> cap = ArgumentCaptor.forClass(SysDigitalEmployee.class);
            verify(mapper, times(10)).insert(cap.capture());
            int withCapability = 0;
            for (SysDigitalEmployee e : cap.getAllValues()) {
                assertTrue(e.getManifestJson().contains("NOT_EVALUATED"));
                assertTrue(e.getManifestJson().contains("\"traditionalParity\":false"));
                boolean hasPerms = !"[]".equals(e.getPermissionsJson());
                if (hasPerms) {
                    withCapability++;
                    assertEquals("GRAY", e.getStatus(), e.getCode() + " 有真实能力码应为 GRAY");
                } else {
                    assertEquals("DRAFT", e.getStatus(), e.getCode() + " 无真实能力码只能 DRAFT");
                    assertTrue(e.getManifestJson().contains("no_mapped_capability_in_scope"));
                }
                // 权限必须是已映射的真实能力码，不得出现编造码
                assertFalse(e.getPermissionsJson().contains("approval.classify"));
                assertFalse(e.getPermissionsJson().contains("kb.publish"));
                assertFalse(e.getPermissionsJson().contains("bi.query"));
            }
            assertEquals(3, withCapability);
        }
    }

    /**
     * 回归（D1-08-01）：updateById 默认跳过 null 字段，rollback 里 setPreviousVersion(null) /
     * setPreviousManifestJson(null) 不会进 SET，库里旧值残留。修复：回滚时额外用显式 UpdateWrapper
     * 把 previous_version / previous_manifest_json 写 NULL（带主键 + tenant_id 条件）。
     */
    @Test
    void rollbackShouldExplicitlyClearPreviousVersionAndPreviousManifest() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysDigitalEmployee d = row("GRAY", "[\"contract.read\"]", "1.1.0");
            d.setPreviousVersion("1.0.0");
            d.setPreviousManifestJson(toJson(manifest("1.0.0", List.of("contract.read"))));
            when(mapper.selectOne(any())).thenReturn(d);

            Map<String, Object> out = service().rollback("contract-reviewer");
            assertEquals("1.0.0", out.get("version"));
            assertNull(d.getPreviousVersion());
            assertNull(d.getPreviousManifestJson());

            ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysDigitalEmployee>> cap =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
            verify(mapper).update(isNull(), cap.capture());
            String setSql = cap.getValue().getSqlSet();
            assertTrue(setSql.contains("previous_version"), "显式更新必须包含 previous_version: " + setSql);
            assertTrue(setSql.contains("previous_manifest_json"), "显式更新必须包含 previous_manifest_json: " + setSql);
            long nullBindings = cap.getValue().getParamNameValuePairs().values().stream().filter(Objects::isNull).count();
            assertEquals(2L, nullBindings, "两列都必须绑定 NULL 参数");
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
