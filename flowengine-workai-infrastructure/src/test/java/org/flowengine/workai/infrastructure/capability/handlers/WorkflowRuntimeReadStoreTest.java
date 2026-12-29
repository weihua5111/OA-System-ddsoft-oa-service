package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * T-02 统一运行时读层测试：
 * 租户谓词与 fail-closed、int 状态映射、真实 fe_wf_inst_info/fe_wf_task/桥表形状模拟、
 * 无变量诚实返回 null、formKey 无法解析的中文 notice、真实表优先于 canonical 回退。
 * 不连真实数据库，按 SQL 片段返回构造行（与既有测试风格一致）。
 */
@Tag("local")
@Tag("dev")
class WorkflowRuntimeReadStoreTest {

    private final List<CapturedQuery> queries = new ArrayList<>();
    private final Map<String, List<Map<String, Object>>> routes = new LinkedHashMap<>();
    private boolean forbidQueries;

    private record CapturedQuery(String sql, SqlParameterSource params) {
    }

    private WorkflowRuntimeReadStore store() {
        NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(
                new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:5432/fake", "u", "p")) {
            @Override
            public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
                if (forbidQueries) {
                    throw new AssertionError("非法租户上下文禁止发起任何查询: " + sql);
                }
                queries.add(new CapturedQuery(sql, paramSource));
                for (Map.Entry<String, List<Map<String, Object>>> e : routes.entrySet()) {
                    if (sql.contains(e.getKey())) {
                        return e.getValue();
                    }
                }
                return List.of();
            }
        };
        return new WorkflowRuntimeReadStore(jdbc);
    }

    private void route(String fragment, List<Map<String, Object>> rows) {
        routes.put(fragment, rows);
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    @Test
    void negativeTenantFailsClosedWithoutQuery() {
        forbidQueries = true;
        WorkflowRuntimeReadStore reader = store();
        assertNull(reader.findInstance(-1L, "I1"));
        assertNull(reader.findTask(-1L, "T1"));
        assertEquals(List.of(), reader.listTerminalInstances(-1L, null, null, 20));
        WorkflowRuntimeReadStore.FormKeyResolution r = reader.resolveFormKey(-1L, "fd_2");
        assertFalse(r.resolved());
        assertTrue(r.notice().contains("租户"));
    }

    @Test
    void bigintAndVarcharTenantPredicatesAreBuiltSeparately() {
        WorkflowRuntimeReadStore reader = store();
        route("FROM fe_wf_inst_info", List.of(instRow("I1", 3, "101", "{\"amount\":100}")));
        reader.findInstance(0L, "I1");

        CapturedQuery real = queries.stream()
                .filter(q -> q.sql().contains("FROM fe_wf_inst_info") && q.sql().contains("inst_id = :instId"))
                .findFirst().orElseThrow();
        assertTrue(real.sql().contains("tenant_id IN (:tenantNum, 0)"));
        assertEquals(0L, real.params().getValue("tenantNum"));

        // formKey 归一先走 varchar 租户列 fe_wf_proc_info
        reader.resolveFormKey(0L, "fd_2");
        CapturedQuery procInfo = queries.stream()
                .filter(q -> q.sql().contains("FROM fe_wf_proc_info"))
                .findFirst().orElseThrow();
        assertTrue(procInfo.sql().contains(
                "tenant_id IN (:tenantText, :tenantPadded, '0', '000000')"));
        assertEquals("0", procInfo.params().getValue("tenantText"));
        assertEquals("000000", procInfo.params().getValue("tenantPadded"));
    }

    @Test
    void statusIntMappingMatchesProcessInstanceStatusEnum() {
        assertEquals("WITHDRAWN", WorkflowRuntimeReadStore.mapStatusInt(0));
        assertEquals("APPLY", WorkflowRuntimeReadStore.mapStatusInt(1));
        assertEquals("RUNNING", WorkflowRuntimeReadStore.mapStatusInt(2));
        assertEquals("COMPLETED", WorkflowRuntimeReadStore.mapStatusInt(3));
        assertEquals("CANCELLED", WorkflowRuntimeReadStore.mapStatusInt(4));
        assertEquals("RETURNED", WorkflowRuntimeReadStore.mapStatusInt(5));
        assertEquals("TERMINATED", WorkflowRuntimeReadStore.mapStatusInt(9));
        assertEquals("ORPHAN", WorkflowRuntimeReadStore.mapStatusInt(99));
        assertEquals("UNKNOWN", WorkflowRuntimeReadStore.mapStatusInt(77));
        assertEquals("UNKNOWN", WorkflowRuntimeReadStore.mapStatusInt(null));
        assertEquals("COMPLETED", WorkflowRuntimeReadStore.normalizeStatus("3"));
        assertEquals("RUNNING", WorkflowRuntimeReadStore.normalizeStatus("RUNNING"));
        assertTrue(WorkflowRuntimeReadStore.statusLabel("3").contains("已办结"));
        // 未知 int 码归一 UNKNOWN；未知字符串枚举透传大写原值（下游 classify/statusLabel 仍按未知处理，不得视为完成）
        assertEquals("WHATEVER", WorkflowRuntimeReadStore.normalizeStatus("whatever"));
        assertTrue(WorkflowRuntimeReadStore.statusLabel("WHATEVER").contains("未知状态"));
    }

    @Test
    void realInstanceRowMappedWithIntStatusAndStepFormVariables() {
        WorkflowRuntimeReadStore reader = store();
        route("FROM fe_wf_inst_info", List.of(instRow("I1", 3, "101", "{\"amount\":12000,\"budgetLimit\":50000}")));

        WorkflowRuntimeReadStore.RuntimeInstance inst = reader.findInstance(0L, "I1");

        assertNotNull(inst);
        assertEquals("I1", inst.instId());
        assertEquals("COMPLETED", inst.statusToken());
        assertEquals("3", inst.statusRaw());
        assertEquals("101", inst.starterUserId());
        assertEquals("fe_wf_inst_info", inst.sourceTable());
        assertNotNull(inst.variables());
        assertEquals(12000, ((Number) inst.variables().get("amount")).intValue());
        assertTrue(inst.variablesJson().contains("12000"));
    }

    @Test
    void nullVariablesWhenNoCarrierAndNoFdTables() {
        WorkflowRuntimeReadStore reader = store();
        // information_schema 发现不到动态分表；step_form_info 为空
        route("information_schema.columns", List.of());
        route("FROM fe_wf_inst_info", List.of(instRow("I2", 1, "101", null)));
        route("FROM fe_wf_submit_snapshot", List.of());

        WorkflowRuntimeReadStore.RuntimeInstance inst = reader.findInstance(0L, "I2");

        assertNotNull(inst);
        assertNull(inst.variables(), "无 step_form_info 且无 fe_frm_fd_* 数据时必须诚实返回 null");
        assertNull(inst.variablesJson());
    }

    @Test
    void findInstanceByTaskUsesCurrentTaskidPointerFirst() {
        WorkflowRuntimeReadStore reader = store();
        route("FROM fe_wf_task", List.of(taskRow("T1")));
        route("taskid = :taskId", List.of(row("inst_id", "I-PTR")));
        route("inst_id = :instId", List.of(instRow("I-PTR", 1, "101", null)));

        WorkflowRuntimeReadStore.RuntimeTask task = reader.findTask(0L, "T1");
        assertNotNull(task);
        WorkflowRuntimeReadStore.RuntimeInstance inst = reader.findInstanceByTask(0L, task);

        assertNotNull(inst);
        assertEquals("I-PTR", inst.instId());
    }

    @Test
    void findTasksByInstanceDedupsBridgeAndPointer() {
        WorkflowRuntimeReadStore reader = store();
        // 桥表 JOIN 命中 T1/T2；当前指针 JOIN 再命中 T2/T3，去重后 3 条
        route("JOIN fe_wf_step_sign_user", List.of(taskRow("T1"), taskRow("T2")));
        route("JOIN fe_wf_inst_info i", List.of(taskRow("T2"), taskRow("T3")));

        List<WorkflowRuntimeReadStore.RuntimeTask> tasks = reader.findTasksByInstance(0L, "I1");
        assertEquals(3, tasks.size());
        assertEquals(List.of("T1", "T2", "T3"), tasks.stream().map(WorkflowRuntimeReadStore.RuntimeTask::taskId).toList());
    }

    @Test
    void resolveFormKeyUnresolvedReturnsChineseNoticeAndNoFakePass() {
        WorkflowRuntimeReadStore reader = store();
        // 所有定义源与动态表均空（默认路由）
        WorkflowRuntimeReadStore.FormKeyResolution r = reader.resolveFormKey(0L, "fd_2");

        assertFalse(r.resolved());
        assertNull(r.definitionKey());
        assertNotNull(r.notice());
        assertTrue(r.notice().contains("fd_2"));
        assertTrue(r.notice().contains("definition_key"));
        assertTrue(r.notice().contains("UNAVAILABLE"));
    }

    @Test
    void splitHistoryUsesRealTableFirstAndDoesNotHitCanonicalWhenRowsExist() {
        WorkflowRuntimeReadStore reader = store();
        route("FROM fe_wf_inst_info", List.of(
                row("instance_id", "I-H1", "name", "采购", "status", 3,
                        "variables", "{\"amount\":60000}", "start_time", null, "start_user_id", "101")));

        List<WorkflowRuntimeReadStore.HistoryRow> rows =
                reader.findSplitHistory(0L, "101", "model_x", 7, null, 200);

        assertEquals(1, rows.size());
        assertEquals("I-H1", rows.get(0).instanceId());
        assertEquals("COMPLETED", rows.get(0).statusToken());
        boolean hitCanonical = queries.stream().anyMatch(q -> q.sql().contains("fe_wf_process_instance"));
        assertFalse(hitCanonical, "真实表有行时不得再查 canonical 新表");
    }

    @Test
    void submitSnapshotAfterJsonIsNotMergedIntoVariables() {
        WorkflowRuntimeReadStore reader = store();
        route("FROM fe_wf_inst_info", List.of(instRow("I3", 3, "101", null)));
        route("FROM fe_wf_submit_snapshot",
                List.of(row("after_json", "{\"inst_step.count\":\"1\"}")));
        route("information_schema.columns", List.of());

        WorkflowRuntimeReadStore.RuntimeInstance inst = reader.findInstance(0L, "I3");
        assertNotNull(inst);
        assertNull(inst.variables(), "诊断计数快照不是业务变量，不得合并进 variables");
        assertEquals("{\"inst_step.count\":\"1\"}", inst.submitSnapshotJson());
    }

    // ------------------------------------------------------------------
    // 夹具
    // ------------------------------------------------------------------

    private static Map<String, Object> instRow(String id, int status, String starter, String stepFormInfo) {
        return row(
                "inst_id", id,
                "id", 9001L,
                "name", "采购申请",
                "process_name", "采购申请",
                "proc_key", "model_purchase",
                "proc_id", "model_purchase:1:1",
                "taskid", "T1",
                "status", status,
                "starter", starter,
                "business_key", "BIZ-1",
                "business_type", "purchase",
                "form_id", "",
                "step_form_info", stepFormInfo,
                "start_time", null,
                "update_time", null);
    }

    private static Map<String, Object> taskRow(String taskId) {
        return row(
                "task_id", taskId,
                "task_name", "采购审批",
                "name_col", "采购审批",
                "proc_inst_id", "110057",
                "process_instance_id", "110057",
                "assignee", "101",
                "status", 0,
                "business_type", "purchase",
                "definition_key", "model_purchase",
                "proc_def_key", "model_purchase",
                "create_time", null,
                "end_time", null,
                "remark", null,
                "tenant_id", 0);
    }

    // ------------------------------------------------------------------
    // R3：个人视角归属判定（签批桥）与 varchar 租户谓词
    // ------------------------------------------------------------------

    @Test
    void handlerAndParticipantChecksUseBridgeWithVarcharUidAndTenantForms() {
        WorkflowRuntimeReadStore reader = store();
        route("FROM fe_wf_step_sign_user s", List.of(row("?column?", 1)));

        assertTrue(reader.isTaskHandler(0L, "T-1", "2126550245974179842"));
        assertTrue(reader.isInstanceParticipant(0L, "HEX-1", "2126550245974179842"));

        CapturedQuery q = queries.get(0);
        assertTrue(q.sql().contains("FROM fe_wf_step_sign_user s WHERE s.task_id = :taskId AND s.user_id = :uidText"));
        assertTrue(q.sql().contains("s.tenant_id IN (:tenantText, :tenantPadded, '0', '000000')"), q.sql());
        assertEquals("2126550245974179842", q.params().getValue("uidText"), "user_id 列为 varchar，必须传字符串");
        assertEquals("T-1", q.params().getValue("taskId"));

        CapturedQuery q2 = queries.get(1);
        assertTrue(q2.sql().contains("WHERE s.inst_id = :inst AND s.user_id = :uidText"), q2.sql());
        assertEquals("HEX-1", q2.params().getValue("inst"));
    }

    @Test
    void handlerChecksFailClosedForBadTenantOrBlankIds() {
        forbidQueries = true;
        WorkflowRuntimeReadStore reader = store();
        assertFalse(reader.isTaskHandler(-1L, "T-1", "1"));
        assertFalse(reader.isTaskHandler(0L, " ", "1"));
        assertFalse(reader.isTaskHandler(0L, "T-1", null));
        assertFalse(reader.isInstanceParticipant(-1L, "I1", "1"));
        assertFalse(reader.isInstanceParticipant(0L, "I1", null));
        assertTrue(queries.isEmpty());
    }

    @Test
    void varcharTenantPredicateDropsDefaultTenantFormsForNonZeroTenant() {
        assertEquals("s.tenant_id IN (:tenantText, :tenantPadded, '0', '000000')",
                WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", 0L));
        assertEquals("s.tenant_id IN (:tenantText, :tenantPadded)",
                WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", 7L));
    }
}
