package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.flowengine.workai.domain.port.WaRunConfirmationPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Agent Run 服务端确认台帐入口（invokeRunConfirmed，§9.2）：
 * 跳过网关自身 sys_action_hitl 确认单，改由 WaRunConfirmationPort（fe_ai_approval）校验；
 * 端口未装配或记录不匹配一律 fail-closed 返回 ACTION_APPROVAL_REQUIRED。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ActionGatewayRunConfirmedTest {

    @Mock SysActionDefinitionMapper definitionMapper;
    @Mock SysActionInvocationMapper invocationMapper;
    @Mock SysActionHitlMapper hitlMapper;
    @Mock ObjectProvider<ActionExecutorPort> executorProvider;
    @Mock ObjectProvider<PolicyKernelActionPort> policyKernelProvider;
    @Mock ObjectProvider<EventBackboneActionPort> eventBackboneProvider;
    @Mock PolicyKernelActionPort policyKernel;
    @Mock EventBackboneActionPort eventBackbone;
    @Mock ActionExecutorPort executor;
    @Mock WaRunConfirmationPort runConfirmationPort;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ActionGatewayActionService service() {
        return new ActionGatewayActionService(definitionMapper, invocationMapper, hitlMapper,
            objectMapper, executorProvider, policyKernelProvider, eventBackboneProvider);
    }

    private void allowPolicy() {
        lenient().when(policyKernelProvider.getIfAvailable()).thenReturn(policyKernel);
        lenient().when(eventBackboneProvider.getIfAvailable()).thenReturn(eventBackbone);
        lenient().when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        lenient().when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));
    }

    private static Map<String, Object> policyDecision(String decision, Map<String, Object> obligations) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("decisionId", 77L);
        out.put("decision", decision);
        out.put("reason", "policy matched");
        out.put("policy", "collab.policy@1.0.0");
        out.put("obligations", obligations);
        return out;
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    /** L2 且 requires_confirmation=true 的写动作：原 invoke 会落 PENDING_CONFIRMATION 且零业务写入。 */
    private Map<String, Object> confirmRequiredManifest(String code) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("action", code);
        m.put("version", "1.0.0");
        m.put("object_type", "CollabTask");
        m.put("display_name", "测试动作");
        m.put("business_definition", "以本人身份执行测试动作并留痕");
        m.put("capability_type", "COMMAND");
        m.put("risk", "L2");
        m.put("requires_confirmation", true);
        m.put("requires_human_approval", false);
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
        m.put("agent_allowed", true);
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
    void runConfirmedWithoutPortFailsClosedAndNeverCreatesHitl() throws Exception {
        Map<String, Object> m = confirmRequiredManifest("collab.task.create");
        activeDefinition("collab.task.create", m);
        allowPolicy();
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(anyLong())).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            // 未注入 runConfirmationPort（单测直接 new，字段为空）
            Map<String, Object> out = service().invokeRunConfirmed("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-run-noport", "agent", true,
                "run-1", "step-1", "prop-1", "idem-1", false);
            assertEquals("FAILED", out.get("status"), "端口未装配必须 fail-closed 拒绝: " + out);
            assertEquals("ACTION_APPROVAL_REQUIRED", out.get("code"));
            verify(hitlMapper, never()).insert(any(SysActionHitl.class));
            verify(executorProvider, never()).getIfAvailable();
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void runConfirmedWithUnconfirmedRecordFailsClosedAndNeverCreatesHitl() throws Exception {
        Map<String, Object> m = confirmRequiredManifest("collab.task.create");
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(runConfirmationPort.isConfirmed(eq("000000"), eq("run-2"), eq("step-2"), eq("prop-2"),
            eq("idem-2"), eq("collab.task.create"), eq(Map.of("title", "季度复盘")))).thenReturn(false);
        ActionGatewayActionService svc = service();
        svc.setRunConfirmationPort(runConfirmationPort);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(anyLong())).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = svc.invokeRunConfirmed("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-run-unconfirmed", "agent", true,
                "run-2", "step-2", "prop-2", "idem-2", false);
            assertEquals("FAILED", out.get("status"), "无服务端确认记录必须拒绝: " + out);
            assertEquals("ACTION_APPROVAL_REQUIRED", out.get("code"));
            verify(runConfirmationPort).isConfirmed(eq("000000"), eq("run-2"), eq("step-2"), eq("prop-2"),
                eq("idem-2"), eq("collab.task.create"), eq(Map.of("title", "季度复盘")));
            verify(hitlMapper, never()).insert(any(SysActionHitl.class));
            verify(executorProvider, never()).getIfAvailable();
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void runConfirmedWithValidRecordSkipsHitlAndExecutes() throws Exception {
        Map<String, Object> m = confirmRequiredManifest("collab.task.create");
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(runConfirmationPort.isConfirmed(eq("000000"), eq("run-3"), eq("step-3"), eq("prop-3"),
            eq("idem-3"), eq("collab.task.create"), eq(Map.of("title", "季度复盘")))).thenReturn(true);
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("id", "101");
        business.put("title", "季度复盘");
        // 输出需满足 collab.task.create.output.json（运行态出参校验）
        business.put("success", true);
        business.put("taskId", 101);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(business);
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenReturn(Map.of("outboxId", 9L, "eventId", "evt-1", "status", "NEW"));
        ActionGatewayActionService svc = service();
        svc.setRunConfirmationPort(runConfirmationPort);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(anyLong())).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = svc.invokeRunConfirmed("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-run-confirmed-ok", "agent", true,
                "run-3", "step-3", "prop-3", "idem-3", false);
            assertEquals("SUCCESS", out.get("status"), "服务端确认通过应正常执行: " + out);
            assertNotEquals("PENDING_CONFIRMATION", out.get("status"));
            verify(runConfirmationPort).isConfirmed(eq("000000"), eq("run-3"), eq("step-3"), eq("prop-3"),
                eq("idem-3"), eq("collab.task.create"), eq(Map.of("title", "季度复盘")));
            verify(hitlMapper, never()).insert(any(SysActionHitl.class));
            verify(executor).execute(eq("collab.task.create"), eq(Map.of("title", "季度复盘")),
                eq("000000"), eq(1L));
        }
    }
}
