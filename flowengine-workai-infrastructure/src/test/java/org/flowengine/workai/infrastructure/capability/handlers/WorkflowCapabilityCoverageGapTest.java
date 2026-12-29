package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 能力层补齐测试（W1/W2/W3/W4 新 handler）：
 * 1) 元数据方法（code/name/description/category/sideEffect/parametersSchema）必须可调用且非空；
 * 2) RouteEvaluate 参数解析工具对空值/非法字符串的防御性分支；
 * 3) AutoApprove 的 execute 入口、网关未装配 fail-closed 与审批委托异常向上传播。
 */
@Tag("dev")
@Tag("local")
class WorkflowCapabilityCoverageGapTest {

    private static CapabilityContext ctx() {
        return new CapabilityContext("000000", 7L, null, false, "test", null, null, null);
    }

    @Test
    void capabilityMetadataExposesContractFields() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<OaActionGateway> gateways = mock(ObjectProvider.class);

        WaCapabilityHandler[] handlers = new WaCapabilityHandler[] {
                new WorkflowPrecheckCapability(jdbc),
                new WorkflowRouteEvaluateCapability(jdbc),
                new WorkflowAutoApproveCapability(jdbc, gateways),
                new WorkflowAutoApproveRollbackCapability(jdbc),
                new WorkflowPostStatusCapability(mock(WorkflowPostApprovalService.class)),
        };
        List<String> codes = new ArrayList<>();
        for (WaCapabilityHandler h : handlers) {
            assertNotNull(h.code());
            assertFalse(h.code().isBlank(), "code 不能为空");
            assertNotNull(h.name());
            assertFalse(h.name().isBlank(), "name 不能为空: " + h.code());
            assertNotNull(h.description());
            assertFalse(h.description().isBlank(), "description 不能为空: " + h.code());
            assertNotNull(h.category());
            assertFalse(h.category().isBlank(), "category 不能为空: " + h.code());
            assertTrue("READ".equals(h.sideEffect()) || "WRITE".equals(h.sideEffect()),
                    "sideEffect 只能是 READ/WRITE: " + h.code());
            assertNotNull(h.parametersSchema());
        }
        for (WaCapabilityHandler h : handlers) {
            assertFalse(codes.contains(h.code()), "能力码重复: " + h.code());
            codes.add(h.code());
        }
        assertEquals(5, codes.size());
    }

    @Test
    void routeEvaluateHelperBranchesAreDefensive() {
        // nullableDouble：数字字符串解析 / 缺省 null / 非数字抛 IllegalArgumentException
        assertEquals(12.5d, WorkflowRouteEvaluateCapability.nullableDouble(Map.of("amount", "12.5"), "amount"));
        assertNull(WorkflowRouteEvaluateCapability.nullableDouble(null, "amount"));
        assertNull(WorkflowRouteEvaluateCapability.nullableDouble(Map.of("amount", "  "), "amount"));
        IllegalArgumentException badAmount = assertThrows(IllegalArgumentException.class,
                () -> WorkflowRouteEvaluateCapability.nullableDouble(Map.of("amount", "abc"), "amount"));
        assertTrue(badAmount.getMessage().contains("amount"), badAmount.getMessage());

        // boolArg：null 走默认 / 空串走默认 / 字符串解析
        assertTrue(WorkflowRouteEvaluateCapability.boolArg(null, "dryRun", true));
        assertTrue(WorkflowRouteEvaluateCapability.boolArg(Map.of("dryRun", " "), "dryRun", true));
        assertFalse(WorkflowRouteEvaluateCapability.boolArg(Map.of("dryRun", "false"), "dryRun", true));

        // asDouble / asInt：null 走默认 / 非法字符串走默认 / 合法字符串解析
        assertEquals(5.0d, WorkflowRouteEvaluateCapability.asDouble(null, 5.0d));
        assertEquals(5.0d, WorkflowRouteEvaluateCapability.asDouble("not-a-number", 5.0d));
        assertEquals(2.5d, WorkflowRouteEvaluateCapability.asDouble("2.5", 5.0d));
        assertEquals(9, WorkflowRouteEvaluateCapability.asInt(null, 9));
        assertEquals(9, WorkflowRouteEvaluateCapability.asInt("not-a-number", 9));
        assertEquals(3, WorkflowRouteEvaluateCapability.asInt("3", 9));

        // loadPolicy：jdbc 未装配时降级默认策略，不抛异常
        WorkflowRouteEvaluateCapability.LoadedPolicy loaded =
                WorkflowRouteEvaluateCapability.loadPolicy(null, 1L, "leave");
        assertNotNull(loaded.policy());
        assertFalse(loaded.tableAvailable());
        assertFalse(loaded.recordFound());
    }

    @Test
    void autoApproveExecuteAndGatewayUnavailableFailClosed() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<OaActionGateway> gateways = mock(ObjectProvider.class);
        when(gateways.getIfAvailable()).thenReturn(null);

        List<Map<String, Object>> taskRows = new ArrayList<>();
        taskRows.add(taskRow("T1", 0));
        List<Map<String, Object>> instanceRows = new ArrayList<>();
        instanceRows.add(instanceRow("I1"));
        List<Map<String, Object>> recordRows = new ArrayList<>();

        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("SELECT status FROM fe_wf_task")) {
                return List.of(Map.of("status", 2));
            }
            if (sql.contains("FROM fe_wf_task")) {
                return new ArrayList<>(taskRows);
            }
            if (sql.contains("FROM fe_wf_process_instance")) {
                return new ArrayList<>(instanceRows);
            }
            if (sql.contains("FROM fe_wf_auto_approve_record")) {
                return new ArrayList<>(recordRows);
            }
            return List.of();
        });
        when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(0);

        WorkflowAutoApproveCapability handler = new WorkflowAutoApproveCapability(jdbc, gateways);

        // execute 入口 dryRun：零写入预览（覆盖 execute -> apply 委托）
        Map<String, Object> dry = handler.execute(ctx(),
                Map.of("taskId", "T1", "amount", 100, "dryRun", true));
        assertEquals("DRY_RUN", dry.get("decision"));

        // 非 dryRun 且网关未装配：fail-closed 抛 WORKFLOW_AUTOAPPROVE_GATEWAY_UNAVAILABLE，不伪造成功
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> handler.execute(ctx(), Map.of("taskId", "T1", "amount", 100)));
        assertTrue(ex.getMessage().contains("WORKFLOW_AUTOAPPROVE_GATEWAY_UNAVAILABLE"), ex.getMessage());

        // 审批委托抛出运行时异常：向上传播，不吞异常/不标记成功
        WorkflowAutoApproveCapability.ApprovalExecutor boom =
                mock(WorkflowAutoApproveCapability.ApprovalExecutor.class);
        when(boom.approve(anyLong(), anyString(), anyString())).thenThrow(new RuntimeException("boom"));
        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> handler.apply(ctx(), Map.of("taskId", "T1", "amount", 100), boom));
        assertEquals("boom", thrown.getMessage());
    }

    private static Map<String, Object> taskRow(String taskId, int status) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("task_id", taskId);
        row.put("proc_inst_id", "I1");
        row.put("process_instance_id", "I1");
        row.put("task_name", "测试任务");
        row.put("assignee", "100");
        row.put("status", status);
        row.put("del_flag", 0);
        row.put("tenant_id", 0L);
        row.put("proc_def_key", "leave");
        row.put("definition_key", "leave");
        return row;
    }

    private static Map<String, Object> instanceRow(String instanceId) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", instanceId);
        row.put("definition_key", "leave");
        row.put("name", "请假流程");
        row.put("start_user_id", "5");
        row.put("variables", "{\"amount\":100}");
        row.put("tenant_id", 0L);
        return row;
    }
}
