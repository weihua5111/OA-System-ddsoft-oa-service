package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysAgentOsDeadLetter;
import org.flowengine.system.domain.SysAgentOsStep;
import org.flowengine.system.domain.SysAgentOsTask;
import org.flowengine.system.mapper.SysAgentOsDeadLetterMapper;
import org.flowengine.system.mapper.SysAgentOsStepMapper;
import org.flowengine.system.mapper.SysAgentOsTaskMapper;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * D1-06-02 Agent OS：预算不可绕过、取消生效、重试退避不在事务内阻塞、
 * 绑定能力码的步骤必须真正经 Action 网关执行、未绑定步骤不得声称已执行。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class AgentOsActionServiceTest {

    @Mock SysAgentOsTaskMapper taskMapper;
    @Mock SysAgentOsStepMapper stepMapper;
    @Mock SysAgentOsDeadLetterMapper deadLetterMapper;
    @Mock ActionGatewayActionPort actionGateway;

    private final ObjectMapper om = new ObjectMapper();
    private final List<SysAgentOsTask> tasks = new ArrayList<>();
    private final List<SysAgentOsStep> steps = new ArrayList<>();
    private final List<SysAgentOsDeadLetter> deadLetters = new ArrayList<>();
    private final AtomicLong taskSeq = new AtomicLong(0);
    private final AtomicLong stepSeq = new AtomicLong(0);
    private final AtomicLong deadSeq = new AtomicLong(0);

    @BeforeAll
    static void initTableInfo() {
        org.apache.ibatis.builder.MapperBuilderAssistant assistant =
            new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), "");
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysAgentOsTask.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysAgentOsStep.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysAgentOsDeadLetter.class);
    }

    private AgentOsActionService service() {
        when(taskMapper.insert(any(SysAgentOsTask.class))).thenAnswer(i -> {
            SysAgentOsTask t = i.getArgument(0);
            t.setTaskId(taskSeq.incrementAndGet());
            tasks.add(t);
            return 1;
        });
        when(taskMapper.updateById(any(SysAgentOsTask.class))).thenReturn(1);
        when(taskMapper.selectOne(any())).thenAnswer(i -> {
            for (Object v : wrapperValues(i.getArgument(0))) {
                for (SysAgentOsTask t : tasks) if (v instanceof Number n && t.getTaskId() != null && n.longValue() == t.getTaskId()) return t;
            }
            return null;
        });
        when(taskMapper.selectList(any())).thenAnswer(i -> new ArrayList<>(tasks));

        when(stepMapper.insert(any(SysAgentOsStep.class))).thenAnswer(i -> {
            SysAgentOsStep s = i.getArgument(0);
            s.setStepId(stepSeq.incrementAndGet());
            steps.add(s);
            return 1;
        });
        when(stepMapper.updateById(any(SysAgentOsStep.class))).thenReturn(1);
        when(stepMapper.selectList(any())).thenAnswer(i -> {
            List<SysAgentOsStep> out = new ArrayList<>();
            Long taskId = null;
            for (Object v : wrapperValues(i.getArgument(0))) if (v instanceof Number n) taskId = n.longValue();
            for (SysAgentOsStep s : steps) if (taskId == null || taskId.equals(s.getTaskId())) out.add(s);
            return out;
        });

        when(deadLetterMapper.insert(any(SysAgentOsDeadLetter.class))).thenAnswer(i -> {
            SysAgentOsDeadLetter d = i.getArgument(0);
            d.setDeadId(deadSeq.incrementAndGet());
            deadLetters.add(d);
            return 1;
        });
        when(deadLetterMapper.selectCount(any())).thenReturn(0L);
        when(deadLetterMapper.selectList(any())).thenAnswer(i -> new ArrayList<>(deadLetters));
        return new AgentOsActionService(taskMapper, stepMapper, om, deadLetterMapper, actionGateway);
    }

    private static java.util.Collection<Object> wrapperValues(Object wrapper) {
        if (wrapper instanceof com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<?> lw) {
            try { lw.getSqlSegment(); } catch (Throwable ignore) { }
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> stepByKey(Map<String, Object> task, String stepKey) {
        List<Map<String, Object>> list = (List<Map<String, Object>>) task.get("steps");
        return list.stream().filter(s -> stepKey.equals(s.get("stepKey"))).findFirst().orElseThrow();
    }

    @Test
    @SuppressWarnings("unchecked")
    void budgetsShouldBeClampedAndCannotBeBypassedByCaller() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            Map<String, Object> out = service().createTask("generic", "intent", "目标", Map.of(),
                999, Map.of("tokenBudget", 999_999_999, "costBudget", "999999", "timeBudgetMs", 999_999_999L));
            Map<String, Object> budgets = (Map<String, Object>) out.get("budgets");
            assertEquals(200_000, budgets.get("tokenBudget"));
            assertEquals(0, new java.math.BigDecimal(String.valueOf(budgets.get("costBudget")))
                .compareTo(new java.math.BigDecimal("100")));
            assertEquals(600_000L, budgets.get("timeBudgetMs"));
            assertEquals(30, tasks.get(0).getMaxSteps(), "步数上限必须被服务端钳制");
        }
    }

    @Test
    void cancelShouldStopFurtherExecution() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标", Map.of(), null, null);
            Long taskId = ((Number) created.get("taskId")).longValue();
            assertEquals("CANCELLED", svc.cancelTask(taskId).get("status"));

            Map<String, Object> after = svc.executeTask(taskId);
            assertEquals("CANCELLED", after.get("status"));
            for (SysAgentOsStep s : steps) {
                assertTrue(!"RUNNING".equals(s.getStatus()), "取消后不得再有步骤进入 RUNNING");
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void retryShouldScheduleNextAttemptInsteadOfBlockingInsideTransaction() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标",
                Map.of("simulateFailure", true), null, null);
            Long taskId = ((Number) created.get("taskId")).longValue();

            long t0 = System.currentTimeMillis();
            Map<String, Object> out = svc.executeTask(taskId);
            long elapsed = System.currentTimeMillis() - t0;

            // 失败步骤进入退避：必须以“可再次驱动”的方式返回，而不是在事务里 sleep 重试
            assertEquals("RUNNING", out.get("status"));
            assertEquals(Boolean.TRUE, out.get("retryScheduled"));
            assertNotNull(out.get("nextAttemptAt"));
            assertTrue(elapsed < 1000, "退避不得阻塞调用: " + elapsed + "ms");

            Map<String, Object> exec = stepByKey(out, "s2_execute");
            assertEquals("PENDING", exec.get("status"));
            assertEquals(1, exec.get("attempt"));
            assertTrue(((Number) exec.get("backoffMs")).longValue() > 0);
            assertNotNull(exec.get("nextAttemptAt"));
        }
    }

    @Test
    void retriesExhaustedShouldFailAndRecordDeadLetter() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标",
                Map.of("simulateFailure", true), null, null);
            Long taskId = ((Number) created.get("taskId")).longValue();

            for (int i = 0; i < 5; i++) {
                // 模拟退避窗口已过
                for (SysAgentOsStep s : steps) {
                    if (s.getFinishedAt() != null) s.setFinishedAt(LocalDateTime.now().minusMinutes(5));
                }
                Map<String, Object> out = svc.executeTask(taskId);
                if ("FAILED".equals(out.get("status"))) break;
            }
            Map<String, Object> finalState = svc.getTask(taskId);
            assertEquals("FAILED", finalState.get("status"));
            assertEquals("human_review", finalState.get("escalation"));
            assertTrue(deadLetters.stream().anyMatch(d -> "RETRY_EXHAUSTED".equals(d.getReason())),
                "重试耗尽必须落死信");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void boundStepShouldExecuteThroughActionGateway() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            when(actionGateway.invoke(anyString(), isNull(), any(), anyString(), anyString(), anyBoolean(), isNull(), anyBoolean()))
                .thenReturn(Map.of("status", "DRY_RUN", "action", "workflow.task.approve"));

            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标", Map.of(
                "actionBindings", Map.of("execute", Map.of(
                    "actionCode", "workflow.task.approve",
                    "args", Map.of("taskId", 1),
                    "execute", false))), null, null);
            Long taskId = ((Number) created.get("taskId")).longValue();

            Map<String, Object> out = svc.executeTask(taskId);
            verify(actionGateway, times(1)).invoke(eq("workflow.task.approve"), isNull(), any(), anyString(),
                anyString(), eq(true), isNull(), eq(true));

            Map<String, Object> exec = stepByKey(out, "s2_execute");
            Map<String, Object> output = (Map<String, Object>) exec.get("output");
            assertEquals("dry-run", output.get("executionMode"));
            assertEquals(Boolean.FALSE, output.get("executed"));
            assertEquals("workflow.task.approve", output.get("boundAction"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void gatewayDenialMustNotSilentlySucceed() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            when(actionGateway.invoke(anyString(), isNull(), any(), anyString(), anyString(), anyBoolean(), isNull(), anyBoolean()))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_AGENT_FORBIDDEN", "message", "denied"));

            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标", Map.of(
                "actionBindings", Map.of("execute", Map.of("actionCode", "workflow.task.approve", "execute", true))),
                null, null);
            Long taskId = ((Number) created.get("taskId")).longValue();

            Map<String, Object> out = svc.executeTask(taskId);
            Map<String, Object> exec = stepByKey(out, "s2_execute");
            assertTrue(!"SUCCEEDED".equals(exec.get("status")), "网关拒绝不得判为成功");
            assertNotNull(exec.get("error"));
            assertTrue(String.valueOf(exec.get("error")).contains("AGENT_ACTION_DENIED"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void unboundExecuteStepMustNotClaimExecution() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标", Map.of(), null, null);
            Long taskId = ((Number) created.get("taskId")).longValue();
            Map<String, Object> out = svc.executeTask(taskId);

            Map<String, Object> exec = stepByKey(out, "s2_execute");
            Map<String, Object> output = (Map<String, Object>) exec.get("output");
            assertEquals(Boolean.FALSE, output.get("executed"), "未绑定能力码的步骤不得声称已执行");
            assertEquals("unbound-no-action", output.get("executionMode"));
            assertEquals(Boolean.TRUE, output.get("requiresActionBinding"));
        }
    }

    @Test
    void budgetExceededHoldShouldBeResumedAfterHumanOverride() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            AgentOsActionService svc = service();
            Map<String, Object> created = svc.createTask("generic", "intent", "目标", Map.of(), null,
                Map.of("tokenBudget", 100));
            Long taskId = ((Number) created.get("taskId")).longValue();

            Map<String, Object> held = svc.executeTask(taskId);
            assertEquals("WAITING_HUMAN", held.get("status"));
            assertEquals("EXCEEDED", held.get("budgetStatus"));
            assertEquals("WAITING_HUMAN", stepByKey(held, "s2_execute").get("status"),
                "预算挂起必须同步到步骤，否则 /resume 会因找不到挂起点而拒绝恢复");

            Map<String, Object> resumed = svc.resumeTask(taskId, true, "人工明确覆盖预算");
            assertEquals("SUCCEEDED", resumed.get("status"));
            assertEquals("HUMAN_OVERRIDE", resumed.get("budgetStatus"));
            assertEquals("SUCCEEDED", stepByKey(resumed, "s2_execute").get("status"),
                "被预算挂起的步骤恢复后必须真正执行，不得被伪造成已完成");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void planGraphNodesShouldRecordDependsOnAsList() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            Map<String, Object> out = service().createTask("generic", "intent", "目标", Map.of(), null, null);
            Map<String, Object> graph = (Map<String, Object>) out.get("graph");
            List<Map<String, Object>> nodes = (List<Map<String, Object>>) graph.get("nodes");
            assertEquals(4, nodes.size());
            assertEquals(List.of(), nodes.get(0).get("dependsOn"));
            assertEquals(List.of("s1_understand"), nodes.get(1).get("dependsOn"),
                "dependsOn 必须保持数组结构，不能被反序列化成空对象");
        }
    }

    @Test
    void createTaskShouldRejectBlankGoal() {
        try (MockedStatic<LoginHelper> l = login(); MockedStatic<TenantHelper> t = tenant()) {
            ServiceException e = assertThrows(ServiceException.class,
                () -> service().createTask("generic", "intent", "  ", Map.of(), null, null));
            assertTrue(e.getMessage().contains("AGENT_GOAL_REQUIRED"));
        }
    }
}
