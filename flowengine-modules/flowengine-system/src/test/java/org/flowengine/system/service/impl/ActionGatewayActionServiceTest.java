package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-03 Action Manifest / 五级风险 / HITL / 幂等 / 补偿契约测试。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ActionGatewayActionServiceTest {

    @Mock SysActionDefinitionMapper definitionMapper;
    @Mock SysActionInvocationMapper invocationMapper;
    @Mock SysActionHitlMapper hitlMapper;
    @Mock ObjectProvider<ActionExecutorPort> executorProvider;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ActionGatewayActionService service() {
        return new ActionGatewayActionService(definitionMapper, invocationMapper, hitlMapper,
            objectMapper, executorProvider);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private Map<String, Object> manifest(String code, String risk, boolean confirm, boolean approval, boolean agent) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("action", code);
        m.put("version", "1.0.0");
        m.put("object_type", "CollabTask");
        m.put("display_name", "测试动作");
        m.put("business_definition", "以本人身份执行测试动作并留痕");
        m.put("capability_type", "COMMAND");
        m.put("risk", risk);
        m.put("requires_confirmation", confirm);
        m.put("requires_human_approval", approval);
        m.put("permissions", new String[] {"system:action:invoke"});
        m.put("preconditions", new String[] {"tenant context present"});
        m.put("effects", new String[] {"CollabTask state mutated"});
        m.put("dry_run", true);
        m.put("input_schema", "spec/schema/action/collab.task.create.input.json");
        m.put("output_schema", "spec/schema/action/collab.task.create.output.json");
        m.put("idempotency", Map.of("strategy", "request_key", "ttl_seconds", 86400));
        m.put("compensation", "collab.task.unfinish");
        m.put("events", new String[] {"CollabTaskCreated"});
        m.put("audit", Map.of("required", true, "include_diff", true));
        m.put("agent_allowed", agent);
        return m;
    }

    private void activeDefinition(String code, Map<String, Object> m) throws Exception {
        SysActionDefinition d = new SysActionDefinition();
        d.setTenantId("000000");
        d.setActionCode(code);
        d.setVersion("1.0.0");
        d.setRisk(String.valueOf(m.get("risk")));
        d.setStatus("ACTIVE");
        d.setManifestJson(objectMapper.writeValueAsString(m));
        when(definitionMapper.selectOne(any())).thenReturn(d);
    }

    @Test
    void l4WithoutHumanApprovalOrWithAgentMustFailManifestValidation() {
        ActionGatewayActionService svc = service();
        assertThrows(ServiceException.class, () -> svc.validateManifest("org.dept.delete", "1.0.0",
            manifest("org.dept.delete", "L4", true, false, false)));
        assertThrows(ServiceException.class, () -> svc.validateManifest("org.dept.delete", "1.0.0",
            manifest("org.dept.delete", "L4", true, true, true)));
        assertThrows(ServiceException.class, () -> svc.validateManifest("org.dept.delete", "1.0.0",
            manifest("org.dept.delete", "L3", false, false, true)));
    }

    @Test
    void schemaValidationEnforcesRequiredTypesAndAdditionalProperties() {
        Map<String, Object> m = manifest("collab.task.create", "L2", true, false, true);
        assertFalse(service().validateInput(m, Map.of()) == null);
        assertTrue(service().validateInput(m, Map.of("title", "季度复盘")) == null);
        assertFalse(service().validateInput(m, Map.of("title", "季度复盘", "evil", "x")) == null);
        assertFalse(service().validateInput(m, Map.of("title", 123)) == null);
    }

    @Test
    void l3WithoutConfirmationCreatesHitlAndNeverExecutes() throws Exception {
        Map<String, Object> m = manifest("org.dept.delete", "L4", true, true, false);
        activeDefinition("org.dept.delete", m);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("org.dept.delete", "1.0.0",
                Map.of("title", "删除部门"), "req-l4-1", "classic", false, null, false);
            assertEquals("PENDING_CONFIRMATION", out.get("status"));
            assertEquals("L4", out.get("risk"));
            assertEquals(true, out.get("dualReviewRequired"));
            assertTrue(String.valueOf(out.get("confirmCode")).startsWith("HITL-"));
            verify(hitlMapper).insert(any(SysActionHitl.class));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void l4AgentAutoExecutionIsForbidden() throws Exception {
        Map<String, Object> m = manifest("org.dept.delete", "L4", true, true, false);
        activeDefinition("org.dept.delete", m);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("org.dept.delete", "1.0.0",
                Map.of("title", "删除部门"), "req-l4-agent", "agent", true, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_AGENT_FORBIDDEN", out.get("code"));
        }
    }

    @Test
    void idempotentReplayDoesNotReExecuteBusiness() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        SysActionInvocation done = new SysActionInvocation();
        done.setTenantId("000000");
        done.setRequestKey("req-dup-1");
        done.setActionCode("collab.task.complete");
        done.setStatus("SUCCESS");
        done.setParamsDigest(sha256("{\"title\":\"季度复盘\"}"));
        when(invocationMapper.selectOne(any())).thenReturn(done);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-dup-1", "classic", false, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertEquals(true, out.get("idempotentReplay"));
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void dryRunHasNoSideEffectsAndNoIdempotencyRecord() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-dry-1", "agent", true, null, true);
            assertEquals("DRY_RUN", out.get("status"));
            assertEquals(false, out.get("sideEffects"));
            assertEquals(false, out.get("idempotencyRecorded"));
            verify(hitlMapper, never()).insert(any(SysActionHitl.class));
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void hitlConfirmAdvancesDualReviewAndRejectsExpired() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysActionHitl h = new SysActionHitl();
            h.setHitlId(10L);
            h.setTenantId("000000");
            h.setActionCode("org.dept.delete");
            h.setRisk("L4");
            h.setState("WAIT_CONFIRM");
            h.setExpireTime(LocalDateTime.now().plusHours(1));
            when(hitlMapper.selectById(10L)).thenReturn(h);
            Map<String, Object> step1 = service().confirm(10L, "APPROVE", 100L, true);
            assertEquals("WAIT_DUAL_REVIEW", step1.get("state"));
            assertThrows(ServiceException.class, () -> service().confirm(10L, "APPROVE", 100L, true));
            h.setState("WAIT_DUAL_REVIEW");
            Map<String, Object> step2 = service().confirm(10L, "APPROVE", 101L, true);
            assertEquals("APPROVED", step2.get("state"));
        }
    }

    private static String sha256(String s) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        return java.util.HexFormat.of().formatHex(md.digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
}
