package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * {@link WorkflowTaskBriefCapability} 测试：任务不存在空壳、无权访问拒绝、
 * 办理人/发起人/管理员放行、摘要输出契约字段与证据链、低风险 APPROVE 建议。
 * 使用匿名 JDBC 子类按 SQL 片段返回构造行，不依赖数据库与 Mockito。
 */
@Tag("local")
@Tag("dev")
class WorkflowTaskBriefCapabilityTest {

    private final List<Map<String, Object>> taskRows = new ArrayList<>();
    private final List<Map<String, Object>> instanceRows = new ArrayList<>();
    private final List<Map<String, Object>> statusRows = new ArrayList<>();
    private final List<Map<String, Object>> sampleRows = new ArrayList<>();
    private final List<Map<String, Object>> splitRows = new ArrayList<>();
    private final List<Map<String, Object>> duplicateRows = new ArrayList<>();
    /** R3：签批桥 fe_wf_step_sign_user 探针行（isTaskHandler 查询命中）。 */
    private final List<Map<String, Object>> signRows = new ArrayList<>();
    private int similarCount;

    private NamedParameterJdbcTemplate jdbc() {
        return new NamedParameterJdbcTemplate(new DriverManagerDataSource()) {
            @Override
            public List<Map<String, Object>> queryForList(String sql, SqlParameterSource p) {
                // R3：办理人鉴权先查签批桥 fe_wf_step_sign_user(task_id, user_id varchar, tenant varchar)
                if (sql.contains("FROM fe_wf_step_sign_user s WHERE s.task_id = :taskId")) {
                    return signRows;
                }
                // T-02：reader 先查真实表 fe_wf_task / fe_wf_inst_info，空则回退 canonical。
                if (sql.contains("FROM fe_wf_task")) {
                    return taskRows;
                }
                if (sql.contains("information_schema.columns")) {
                    return List.of();
                }
                if (sql.contains("FROM fe_wf_inst_info")) {
                    if (sql.contains("proc_key = :definitionKey")) {
                        return splitRows;
                    }
                    if (sql.contains("name = :title")) {
                        return duplicateRows;
                    }
                    if (sql.contains("GROUP BY status")) {
                        return statusRows;
                    }
                    if (sql.contains("count(*) AS cnt")) {
                        return List.of(map("cnt", similarCount));
                    }
                    if (sql.contains("step_form_info AS variables")) {
                        return sampleRows;
                    }
                    return List.of();
                }
                if (sql.contains("FROM fe_wf_process_instance")) {
                    if (sql.contains("instance_id = :instId")) {
                        return instanceRows;
                    }
                    if (sql.contains("GROUP BY status")) {
                        return statusRows;
                    }
                    if (sql.contains("count(*) AS cnt")) {
                        return List.of(map("cnt", similarCount));
                    }
                    if (sql.contains("LIMIT :lim")) {
                        return sampleRows;
                    }
                    if (sql.contains("definition_key = :definitionKey")) {
                        return splitRows;
                    }
                    if (sql.contains("name = :title")) {
                        return duplicateRows;
                    }
                    return List.of();
                }
                // T-04：formKey 归一命中真实定义表
                if (sql.contains("FROM fe_wf_proc_info")) {
                    return List.of(map("key", "proc_purchase"));
                }
                return List.of();
            }
        };
    }

    private CapabilityContext ctx(long uid, boolean admin) {
        return new CapabilityContext("000000", uid, null, admin, "test", null, null, null);
    }

    private Map<String, Object> taskRow(String assignee, String procInstId) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("task_id", "TASK-1");
        r.put("task_name", "采购审批任务");
        r.put("name_col", "采购审批任务");
        r.put("proc_inst_id", procInstId);
        r.put("process_instance_id", procInstId);
        r.put("assignee", assignee);
        r.put("status", 1);
        r.put("business_type", "purchase");
        r.put("definition_key", "proc_purchase");
        r.put("proc_def_key", "proc_purchase");
        r.put("create_time", null);
        return r;
    }

    private Map<String, Object> instanceRow(String starter, String variables) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("instance_id", "INST-1");
        r.put("definition_key", "proc_purchase");
        r.put("name", "采购电脑");
        r.put("start_user_id", starter);
        r.put("status", "RUNNING");
        r.put("variables", variables);
        r.put("start_time", null);
        return r;
    }

    @Test
    void taskNotFoundReturnsShellWithoutThrowing() {
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());
        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "MISSING"));

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNull(out.get("brief"));
        assertNotNull(out.get("notice"));
        assertTrue(String.valueOf(out.get("notice")).contains("MISSING"));
        assertTrue(out.get("sourceRefs") instanceof List<?> list && !list.isEmpty());
        @SuppressWarnings("unchecked")
        Map<String, Object> task = (Map<String, Object>) out.get("task");
        assertEquals("MISSING", task.get("taskId"));
        assertNull(task.get("processInstanceId"));
    }

    @Test
    void unauthorizedUserIsRejectedWithExactMessage() {
        taskRows.add(taskRow("9999", "INST-1"));
        instanceRows.add(instanceRow("8888", null));
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1")));
        assertEquals("[workflow.task.brief] 无权查看该任务", ex.getMessage());
    }

    @Test
    void assigneeGetsFullBriefWithEvidenceAndRecommendation() {
        taskRows.add(taskRow("1001", "INST-1"));
        instanceRows.add(instanceRow("2002", "{\"amount\":12000,\"budgetLimit\":50000}"));
        similarCount = 2;
        statusRows.add(map("status", "RUNNING", "cnt", 2));
        sampleRows.add(instanceRow("2002", "{\"amount\":11000}"));
        sampleRows.get(0).put("instance_id", "INST-S1");

        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());
        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));

        assertEquals(Boolean.TRUE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        Map<String, Object> task = (Map<String, Object>) out.get("task");
        assertEquals("TASK-1", task.get("taskId"));
        assertEquals("INST-1", task.get("processInstanceId"));
        assertEquals("2002", task.get("applicant"));

        @SuppressWarnings("unchecked")
        Map<String, Object> brief = (Map<String, Object>) out.get("brief");
        assertNotNull(brief.get("oneLine"));
        assertNotNull(brief.get("what"));
        assertEquals(12000.0d, ((Number) brief.get("amount")).doubleValue(), 0.001);

        @SuppressWarnings("unchecked")
        Map<String, Object> precheck = (Map<String, Object>) brief.get("precheck");
        assertEquals("WARN", precheck.get("verdict"));
        assertEquals(20, precheck.get("riskScore"));
        assertFalse(String.valueOf(precheck.get("summary")).isBlank());
        // 契约 precheck 摘要仅四字段，不含 checks
        assertEquals(4, precheck.size());

        @SuppressWarnings("unchecked")
        Map<String, Object> history = (Map<String, Object>) brief.get("historySimilar");
        assertEquals(2, history.get("count"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> samples = (List<Map<String, Object>>) history.get("samples");
        assertEquals(1, samples.size());
        assertNotNull(samples.get(0).get("result"));

        @SuppressWarnings("unchecked")
        Map<String, Object> rec = (Map<String, Object>) brief.get("recommendation");
        assertEquals("REVIEW", rec.get("suggest"));
        assertTrue(String.valueOf(rec.get("reason")).contains("WARN")
                || String.valueOf(rec.get("reason")).contains("风险"));
        double confidence = ((Number) rec.get("confidence")).doubleValue();
        assertTrue(confidence >= 0 && confidence <= 1);

        assertTrue(brief.get("riskPoints") instanceof List<?> rp && !rp.isEmpty());
        assertTrue(brief.get("evidenceRefs") instanceof List<?> er && er.size() >= 5);
        assertTrue(out.get("sourceRefs") instanceof List<?> sr && sr.size() >= 2);
    }

    @Test
    void starterAndAdminAreAllowed() {
        // 发起人放行
        taskRows.add(taskRow("9999", "INST-1"));
        instanceRows.add(instanceRow("1001", "{\"amount\":1000}"));
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());
        Map<String, Object> starterOut = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));
        assertEquals(Boolean.TRUE, starterOut.get("dataReady"));

        // 管理员放行（办理人/发起人均非当前用户）
        taskRows.clear();
        instanceRows.clear();
        taskRows.add(taskRow("9999", "INST-1"));
        instanceRows.add(instanceRow("8888", "{\"amount\":1000}"));
        Map<String, Object> adminOut = cap.execute(ctx(1001L, true), Map.of("taskId", "TASK-1"));
        assertEquals(Boolean.TRUE, adminOut.get("dataReady"));
    }

    @Test
    void bridgeHandlerIsAllowedWhenAssigneeNull() {
        // R3 真实库形态：fe_wf_task.assignee 全 NULL，办理人只在签批桥 fe_wf_step_sign_user 里；
        // 非管理员办理人（uid=1001）此前会被误拒「无权查看该任务」。
        taskRows.add(taskRow(null, "INST-1"));
        instanceRows.add(instanceRow("8888", "{\"amount\":1000}"));
        signRows.add(Map.of("?column?", 1));
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());

        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));
        assertEquals(Boolean.TRUE, out.get("dataReady"), "签批桥上有当前用户行（assignee 为 NULL）应放行");
    }

    @Test
    void nonHandlerIsStillRejectedWhenBridgeEmpty() {
        taskRows.add(taskRow(null, "INST-1"));
        instanceRows.add(instanceRow("8888", "{\"amount\":1000}"));
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1")));
        assertEquals("[workflow.task.brief] 无权查看该任务", ex.getMessage());
    }

    @Test
    void lowRiskPassWithoutHistoryAnomalyRecommendsApprove() {
        taskRows.add(taskRow("1001", "INST-1"));
        instanceRows.add(instanceRow("2002", "{\"amount\":1000,\"budgetLimit\":100000}"));
        similarCount = 0;
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());

        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));
        @SuppressWarnings("unchecked")
        Map<String, Object> brief = (Map<String, Object>) out.get("brief");
        @SuppressWarnings("unchecked")
        Map<String, Object> precheck = (Map<String, Object>) brief.get("precheck");
        assertEquals("PASS", precheck.get("verdict"));
        @SuppressWarnings("unchecked")
        Map<String, Object> rec = (Map<String, Object>) brief.get("recommendation");
        assertEquals("APPROVE", rec.get("suggest"));
        assertTrue(((Number) rec.get("confidence")).doubleValue() >= 0.8d);

        // historySimilar 无条件带近似标注
        @SuppressWarnings("unchecked")
        Map<String, Object> history = (Map<String, Object>) brief.get("historySimilar");
        assertEquals(Boolean.TRUE, history.get("approximate"));
        assertTrue(String.valueOf(history.get("notice")).contains("近似"));
        assertTrue(String.valueOf(history.get("notice")).contains("非审批通过率/驳回率结论"));
    }

    @Test
    void taskExistsButInstanceMissingIsNotReadyAndNeverApproves() {
        taskRows.add(taskRow("1001", "INST-1"));
        // 不添加 instanceRows：任务存在但关联流程实例查不到

        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());
        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertTrue(String.valueOf(out.get("notice")).contains("关联到流程实例"));

        @SuppressWarnings("unchecked")
        Map<String, Object> brief = (Map<String, Object>) out.get("brief");
        assertNotNull(brief, "任务存在时仍应返回 brief 主体");
        @SuppressWarnings("unchecked")
        Map<String, Object> precheck = (Map<String, Object>) brief.get("precheck");
        assertEquals("INCOMPLETE", precheck.get("verdict"));
        assertEquals("UNKNOWN", precheck.get("riskLevel"));

        @SuppressWarnings("unchecked")
        Map<String, Object> rec = (Map<String, Object>) brief.get("recommendation");
        assertNotEquals("APPROVE", rec.get("suggest"));
        assertEquals("REVIEW", rec.get("suggest"));
        assertTrue(String.valueOf(rec.get("reason")).contains("APPROVE"));
        assertTrue(String.valueOf(rec.get("reason")).contains("经典流程页"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> riskPoints = (List<Map<String, Object>>) brief.get("riskPoints");
        assertTrue(riskPoints.stream().anyMatch(rp ->
                        "MEDIUM".equals(rp.get("level"))
                                && String.valueOf(rp.get("title")).contains("预审未完成")),
                "INCOMPLETE 时至少一条 MEDIUM 预审未完成风险点");

        @SuppressWarnings("unchecked")
        Map<String, Object> history = (Map<String, Object>) brief.get("historySimilar");
        assertEquals(Boolean.TRUE, history.get("approximate"));
        assertNotNull(history.get("notice"));
    }

    @Test
    void instancePresentButVariablesEmptyIsNotReadyAndNeverApproves() {
        taskRows.add(taskRow("1001", "INST-1"));
        instanceRows.add(instanceRow("2002", "{}"));

        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());
        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));

        // T-02 收紧：实例存在但 variables 为空对象 => dataReady=false（不得视为数据就绪）
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertTrue(String.valueOf(out.get("notice")).contains("variables"));
        @SuppressWarnings("unchecked")
        Map<String, Object> brief = (Map<String, Object>) out.get("brief");
        @SuppressWarnings("unchecked")
        Map<String, Object> precheck = (Map<String, Object>) brief.get("precheck");
        assertEquals("INCOMPLETE", precheck.get("verdict"));
        @SuppressWarnings("unchecked")
        Map<String, Object> rec = (Map<String, Object>) brief.get("recommendation");
        assertNotEquals("APPROVE", rec.get("suggest"));
        assertEquals("REVIEW", rec.get("suggest"));
        assertTrue(brief.get("riskPoints") instanceof List<?> rp && !rp.isEmpty());
    }

    @Test
    void brokenVariablesJsonIsToleratedAndReportedInNotice() {
        taskRows.add(taskRow("1001", "INST-1"));
        instanceRows.add(instanceRow("2002", "not-a-json"));
        WorkflowTaskBriefCapability cap = new WorkflowTaskBriefCapability(jdbc());

        Map<String, Object> out = cap.execute(ctx(1001L, false), Map.of("taskId", "TASK-1"));
        // 非法 JSON 等同无可用变量：dataReady=false，但不抛异常且 notice 可读
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertTrue(String.valueOf(out.get("notice")).contains("variables"));
        @SuppressWarnings("unchecked")
        Map<String, Object> brief = (Map<String, Object>) out.get("brief");
        assertNull(brief.get("amount"));
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }
}
