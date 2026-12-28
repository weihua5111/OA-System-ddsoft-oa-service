package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.controller.system.ActionGatewayController;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * B-06 HTTP 语义验证：真实 ActionGatewayActionService 在「同 request_key 不同参数」时返回
 * {status:FAILED, code:ACTION_IDEMPOTENCY_CONFLICT}，真实 ActionGatewayController 必须将 HTTP 状态置为 409。
 * 仅 mapper/端口以 Mockito 模拟，不依赖 SaToken（standalone MockMvc 不处理 @SaCheckPermission）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ActionGatewayIdempotencyHttpTest {

    @Mock SysActionDefinitionMapper definitionMapper;
    @Mock SysActionInvocationMapper invocationMapper;
    @Mock SysActionHitlMapper hitlMapper;
    @Mock ObjectProvider<ActionExecutorPort> executorProvider;
    @Mock ObjectProvider<PolicyKernelActionPort> policyKernelProvider;
    @Mock ObjectProvider<EventBackboneActionPort> eventBackboneProvider;
    @Mock PolicyKernelActionPort policyKernel;
    @Mock EventBackboneActionPort eventBackbone;
    @Mock ActionExecutorPort executor;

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

    private static Map<String, Object> manifest(String code, String risk, boolean confirm, boolean approval,
                                                boolean agent) {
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

    private static LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private static String sha256(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void sameRequestKeyDifferentParamsIdempotencyConflictReturnsHttp409() throws Exception {
        String action = "collab.task.complete";
        String requestKey = "req-http-idem-conflict-1";
        activeDefinition(action, manifest(action, "L0", false, false, true));
        allowPolicy();

        SysActionInvocation existing = new SysActionInvocation();
        existing.setInvocationId(88L);
        existing.setTenantId("000000");
        existing.setRequestKey(requestKey);
        existing.setActionCode(action);
        existing.setVersion("1.0.0");
        existing.setStatus("SUCCESS");
        existing.setParamsDigest(sha256(objectMapper.writeValueAsString(Map.of("title", "旧参数"))));
        when(invocationMapper.selectOne(any())).thenReturn(existing);

        ActionGatewayController controller = new ActionGatewayController(service());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("version", "1.0.0");
        body.put("requestKey", requestKey);
        body.put("caller", "classic");
        body.put("args", Map.of("title", "新参数"));
        String requestJson = objectMapper.writeValueAsString(body);

        MvcResult result;
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            result = mvc.perform(post("/action/invoke")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestJson))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.data.status").value("FAILED"))
                    .andExpect(jsonPath("$.data.code").value("ACTION_IDEMPOTENCY_CONFLICT"))
                    .andReturn();

            assertEquals(409, result.getResponse().getStatus(), "HTTP 状态必须映射为 409 Conflict");
            String responseBody = result.getResponse().getContentAsString();
            JsonNode root = objectMapper.readTree(responseBody);
            assertEquals("FAILED", root.path("data").path("status").asText());
            assertEquals("ACTION_IDEMPOTENCY_CONFLICT", root.path("data").path("code").asText());
            verify(policyKernel).decideRuntime(any(), any());
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
            verify(invocationMapper, never()).updateById(any(SysActionInvocation.class));
            verify(executorProvider, never()).getIfAvailable();
            verifyNoInteractions(hitlMapper);
            verifyNoInteractions(executor);
        }
    }
}
