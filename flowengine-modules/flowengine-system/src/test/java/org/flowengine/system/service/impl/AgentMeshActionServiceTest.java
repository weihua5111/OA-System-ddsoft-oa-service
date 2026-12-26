package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysMeshAgent;
import org.flowengine.system.domain.SysMeshCollab;
import org.flowengine.system.mapper.SysMeshAgentMapper;
import org.flowengine.system.mapper.SysMeshCollabMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D1-06-03 Agent Mesh：能力码必须真实、禁止通配、交接必须真正经 Action 网关执行，
 * 以及幂等去重 / 跳数防环 / 升级人工。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class AgentMeshActionServiceTest {

    @Mock SysMeshAgentMapper agentMapper;
    @Mock SysMeshCollabMapper collabMapper;
    @Mock ActionGatewayActionPort actionGateway;

    /** LambdaQueryWrapper 渲染 SQL 段需要实体 TableInfo，单测环境需显式初始化。 */
    @BeforeAll
    static void initTableInfo() {
        org.apache.ibatis.builder.MapperBuilderAssistant assistant =
            new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), "");
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysMeshAgent.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysMeshCollab.class);
    }

    private final ObjectMapper om = new ObjectMapper();
    private final List<SysMeshAgent> agents = new ArrayList<>();
    private final List<SysMeshCollab> collabs = new ArrayList<>();
    private final AtomicLong agentSeq = new AtomicLong(0);
    private final AtomicLong collabSeq = new AtomicLong(0);

    private AgentMeshActionService service() {
        when(agentMapper.selectList(any())).thenAnswer(i -> new ArrayList<>(agents));
        when(agentMapper.selectOne(any())).thenAnswer(i -> {
            // findAgent(tenantId, code)：从 wrapper 的参数值里取 code 精确匹配
            for (Object v : wrapperValues(i.getArgument(0))) {
                for (SysMeshAgent a : agents) if (v != null && String.valueOf(v).equals(a.getCode())) return a;
            }
            return null;
        });
        when(agentMapper.insert(any(SysMeshAgent.class))).thenAnswer(i -> {
            SysMeshAgent a = i.getArgument(0);
            a.setAgentId(agentSeq.incrementAndGet());
            agents.add(a);
            return 1;
        });
        when(collabMapper.insert(any(SysMeshCollab.class))).thenAnswer(i -> {
            SysMeshCollab c = i.getArgument(0);
            c.setCollabId(collabSeq.incrementAndGet());
            collabs.add(c);
            return 1;
        });
        when(collabMapper.selectOne(any())).thenAnswer(i -> {
            for (Object v : wrapperValues(i.getArgument(0))) {
                for (SysMeshCollab c : collabs) if (v instanceof Number n && c.getCollabId() != null && n.longValue() == c.getCollabId()) return c;
            }
            return null;
        });
        when(collabMapper.updateById(any(SysMeshCollab.class))).thenReturn(1);
        when(collabMapper.selectList(any())).thenAnswer(i -> new ArrayList<>(collabs));
        return new AgentMeshActionService(agentMapper, collabMapper, om, actionGateway);
    }

    /** 取出 LambdaQueryWrapper 里绑定的参数值（MP 的参数是懒填充的，需先渲染 SQL 段）。 */
    private static java.util.Collection<Object> wrapperValues(Object wrapper) {
        if (wrapper instanceof com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<?> lw) {
            try { lw.getSqlSegment(); } catch (Throwable ignore) { /* 渲染失败时按空处理 */ }
            Map<String, Object> pairs = lw.getParamNameValuePairs();
            return pairs == null ? List.of() : pairs.values();
        }
        return List.of();
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        return login;
    }

    private MockedStatic<TenantHelper> tenant() {
        MockedStatic<TenantHelper> t = mockStatic(TenantHelper.class);
        t.when(TenantHelper::getTenantId).thenReturn("000000");
        return t;
    }

    private static Map<String, Object> gwOk(String action) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "SUCCESS");
        m.put("action", action);
        m.put("invocationId", 99L);
        return m;
    }

    private static Map<String, Object> gwDenied(String code) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "FAILED");
        m.put("code", code);
        m.put("message", "denied");
        return m;
    }

    @Test
    void registerShouldRejectWildcardCapabilityAndPermission() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            ServiceException e1 = assertThrows(ServiceException.class, () -> service().registerAgent(Map.of(
                "code", "a1", "capabilities", List.of("*"), "permissions", List.of("workflow.todo.list"))));
            assertTrue(e1.getMessage().contains("MESH_WILDCARD_FORBIDDEN"));
            ServiceException e2 = assertThrows(ServiceException.class, () -> service().registerAgent(Map.of(
                "code", "a1", "capabilities", List.of("workflow.todo.list"), "permissions", List.of("*"))));
            assertTrue(e2.getMessage().contains("MESH_WILDCARD_FORBIDDEN"));
        }
    }

    @Test
    void startCollabShouldRejectScenariosWithoutMappedCapabilityCodes() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            for (String sc : List.of("contract", "ticket", "unknown")) {
                ServiceException e = assertThrows(ServiceException.class,
                    () -> service().startCollab(sc, "目标", "orchestrator"));
                assertTrue(e.getMessage().contains("MESH_SCENARIO_UNSUPPORTED"), sc);
            }
        }
    }

    @Test
    void startCollabShouldExecuteEveryHandoffThroughActionGatewayWithRealActionCodes() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            when(actionGateway.invoke(anyString(), isNull(), any(), anyString(), anyString(), anyBoolean(), isNull(), anyBoolean()))
                .thenAnswer(i -> gwOk(i.getArgument(0)));

            Map<String, Object> out = service().startCollab("approval", "审批高额合同", "orchestrator");

            assertEquals("SUCCEEDED", out.get("status"));
            assertEquals(3, out.get("hops"));
            // 只使用 spec/mapping 中已映射的真实能力码
            verify(actionGateway, times(1)).invoke(eq("workflow.todo.list"), isNull(), any(), anyString(), anyString(), eq(true), isNull(), eq(true));
            verify(actionGateway, times(1)).invoke(eq("workflow.inst.detail"), isNull(), any(), anyString(), anyString(), eq(true), isNull(), eq(true));
            verify(actionGateway, times(1)).invoke(eq("workflow.task.approve"), isNull(), any(), anyString(), anyString(), eq(true), isNull(), eq(true));

            // 默认 Agent 的能力/权限必须是真实能力码，且不含通配
            assertFalse(agents.isEmpty());
            for (SysMeshAgent a : agents) {
                assertFalse(a.getPermissions().contains("*"), a.getCode());
                assertFalse(a.getCapabilities().contains("*"), a.getCode());
                assertTrue(a.getPermissions().contains("workflow") || a.getPermissions().contains("collab.task")
                    || a.getPermissions().contains("meeting"), a.getCode() + " 权限不是已映射能力码: " + a.getPermissions());
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void startCollabShouldPassSchemaConformingArgsWithoutOrchestrationMetadata() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            when(actionGateway.invoke(anyString(), isNull(), any(), anyString(), anyString(), anyBoolean(), isNull(), anyBoolean()))
                .thenAnswer(i -> gwOk(i.getArgument(0)));
            @SuppressWarnings("rawtypes")
            org.mockito.ArgumentCaptor<Map> captor = org.mockito.ArgumentCaptor.forClass(Map.class);

            service().startCollab("task", "协管任务", "orchestrator");

            verify(actionGateway, times(3)).invoke(anyString(), isNull(), captor.capture(), anyString(),
                anyString(), anyBoolean(), isNull(), anyBoolean());
            List<Object> sent = new ArrayList<>(captor.getAllValues());
            Map<String, Object> listArgs = (Map<String, Object>) sent.get(0);
            Map<String, Object> detailArgs = (Map<String, Object>) sent.get(1);
            Map<String, Object> updateArgs = (Map<String, Object>) sent.get(2);
            // 入参须符合各动作 input_schema（additionalProperties=false），不得混入 goal/capability/agent/action
            assertEquals(Set.of("limit"), listArgs.keySet());
            assertEquals(Set.of("id"), detailArgs.keySet());
            assertTrue(detailArgs.get("id") instanceof String);
            assertEquals(Set.of("id", "status", "reason"), updateArgs.keySet());
            assertTrue(updateArgs.get("status") instanceof Integer);
            for (Object a : sent) {
                Map<String, Object> args = (Map<String, Object>) a;
                assertFalse(args.containsKey("goal"), "编排元数据不得混入业务入参");
                assertFalse(args.containsKey("capability"));
                assertFalse(args.containsKey("agent"));
                assertFalse(args.containsKey("action"));
            }
        }
    }

    @Test
    void handoffShouldEscalateToHumanWhenGatewayDenies() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            when(actionGateway.invoke(anyString(), isNull(), any(), anyString(), anyString(), anyBoolean(), isNull(), anyBoolean()))
                .thenReturn(gwDenied("ACTION_AGENT_FORBIDDEN"));

            Map<String, Object> out = service().startCollab("task", "协管任务", "orchestrator");

            assertEquals("WAITING_HUMAN", out.get("status"));
            assertTrue(String.valueOf(out.get("escalation")).startsWith("gateway_denied:collab.task.list"),
                "必须如实升级人工而不是只记录边: " + out.get("escalation"));
            assertEquals(0, out.get("hops"));
        }
    }

    @Test
    void discoverShouldNotAllowWildcardPermissionRows() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            SysMeshAgent legacy = new SysMeshAgent();
            legacy.setAgentId(1L);
            legacy.setTenantId("000000");
            legacy.setCode("legacy-agent");
            legacy.setName("存量通配 Agent");
            legacy.setStatus("ACTIVE");
            legacy.setCapabilities("[\"workflow.todo.list\"]");
            legacy.setPermissions("[\"*\"]");
            agents.add(legacy);

            List<Map<String, Object>> found = service().discover("workflow.todo.list", "workflow.task.approve");
            assertEquals(1, found.size());
            assertEquals(Boolean.FALSE, found.get(0).get("actionAllowed"), "通配权限不得再被视为可执行");
        }
    }

    @Test
    void handoffShouldBeIdempotentByMessageIdAndGuardMaxHops() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            when(actionGateway.invoke(anyString(), isNull(), any(), anyString(), anyString(), anyBoolean(), isNull(), anyBoolean()))
                .thenAnswer(i -> gwOk(i.getArgument(0)));
            AgentMeshActionService svc = service();

            // 预置一个 RUNNING 协作与具备真实能力码的目标 Agent
            SysMeshAgent approver = new SysMeshAgent();
            approver.setAgentId(10L);
            approver.setTenantId("000000");
            approver.setCode("approver-agent");
            approver.setStatus("ACTIVE");
            approver.setCapabilities("[\"workflow.task.approve\"]");
            approver.setPermissions("[\"workflow.task.approve\"]");
            agents.add(approver);

            SysMeshCollab c = new SysMeshCollab();
            c.setCollabId(1L);
            c.setTenantId("000000");
            c.setScenario("approval");
            c.setGoal("g");
            c.setStatus("RUNNING");
            c.setInitiatorAgent("orchestrator");
            c.setCurrentAgent("orchestrator");
            c.setBlackboardJson("{\"items\":[],\"seenMessages\":[]}");
            c.setPathJson("[]");
            c.setVersion(0);
            c.setHops(0);
            c.setMaxHops(8);
            collabs.add(c);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("fromAgent", "orchestrator");
            body.put("toAgent", "approver-agent");
            body.put("action", "workflow.task.approve");
            body.put("messageId", "m-1");
            body.put("payload", Map.of("taskId", 1));

            Map<String, Object> first = svc.handoff(1L, body);
            assertEquals(1, first.get("hops"));
            // 同一 messageId 重复交接：幂等去重，不再增加跳数、不再调网关
            Map<String, Object> repeat = new LinkedHashMap<>(body);
            repeat.put("fromAgent", "approver-agent");
            Map<String, Object> second = svc.handoff(1L, repeat);
            assertEquals(1, second.get("hops"));
            verify(actionGateway, times(1)).invoke(eq("workflow.task.approve"), isNull(), any(), anyString(), anyString(), eq(true), isNull(), eq(true));

            // 跳数耗尽：必须升级人工而不是继续交接
            c.setHops(8);
            Map<String, Object> third = svc.handoff(1L, Map.of(
                "fromAgent", "approver-agent", "toAgent", "approver-agent",
                "action", "workflow.task.approve", "messageId", "m-2"));
            assertEquals("WAITING_HUMAN", third.get("status"));
            assertEquals("loop_guard:max_hops", third.get("escalation"));
        }
    }
}
