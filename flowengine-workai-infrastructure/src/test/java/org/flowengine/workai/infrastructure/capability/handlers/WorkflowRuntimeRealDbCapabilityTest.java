package org.flowengine.workai.infrastructure.capability.handlers;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 流程运行层（workflow.* 10 个 AI 原生能力）真实 PostgreSQL 集成验收：
 * - 读能力 workflow.todo.list / done.list / initiated.list / inst.detail 走真实 SQL（事务内插入探针数据并回滚，零污染）；
 * - 写能力 workflow.instance.start / task.approve / task.reject / task.transfer / instance.withdraw 走参数校验 +
 *   网关分派验证（网关用动态代理记录真实调用参数；真实领域服务由 server 模块 OaActionGatewayImpl 承载）。
 * 凭据仅来自环境变量 / 系统属性，缺失时整类跳过（不硬编码）。
 */
@Tag("integration")
@Tag("local")
class WorkflowRuntimeRealDbCapabilityTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final ObjectMapper OM = new ObjectMapper();
    private static DriverManagerDataSource ds;
    private static NamedParameterJdbcTemplate jdbc;
    private static TransactionTemplate tx;

    private static String setting(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(env);
        }
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value;
    }

    @BeforeAll
    static void init() {
        // D-11：缺环境显式失败（fail-fast），不允许用 assumeTrue 静默 skip 真实 DB 验收
        if (PWD == null || PWD.isBlank()) {
            throw new IllegalStateException(
                    "workflow runtime real DB test requires D3_IT_PASSWORD (D-11: no silent skip)");
        }
        ds = new DriverManagerDataSource(JDBC, USER, PWD);
        jdbc = new NamedParameterJdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    @AfterAll
    static void close() {
        if (ds != null) {
            try {
                jdbc.update("DELETE FROM fe_wf_task WHERE task_id LIKE 'IT-WF-%'", new MapSqlParameterSource());
                jdbc.update("DELETE FROM fe_wf_inst_step WHERE inst_id LIKE 'IT-WF-%'", new MapSqlParameterSource());
                jdbc.update("DELETE FROM fe_wf_opinion WHERE inst_id LIKE 'IT-WF-%'", new MapSqlParameterSource());
                jdbc.update("DELETE FROM fe_wf_inst_info WHERE inst_id LIKE 'IT-WF-%'", new MapSqlParameterSource());
            } catch (Exception ignored) {
                // 测试内已回滚；清理失败不影响结论
            }
        }
    }

    private static CapabilityContext ctx(long userId) {
        return new CapabilityContext("000000", userId, 10L, false, "127.0.0.1", null, null, null);
    }

    private static void writeReport(String name, Map<String, Object> data) {
        String dir = System.getenv("D3_WF_REPORT_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        try {
            Path target = Paths.get(dir);
            Files.createDirectories(target);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("test", name);
            body.put("recordedAt", LocalDateTime.now().toString());
            body.put("method", "真实 PostgreSQL 事务内执行 + 回滚（读能力真实 SQL；写能力参数校验+网关分派记录）");
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    private static long countRows(String table, String column, String value) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = :v",
                new MapSqlParameterSource("v", value), Long.class);
        return n == null ? 0L : n;
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowReadCapabilitiesAgainstRealPostgres() {
        Map<String, Object> report = new LinkedHashMap<>();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String instId = "IT-WF-" + tag + "-I1";
        String taskTodo = "IT-WF-" + tag + "-T1";
        String taskDone = "IT-WF-" + tag + "-T2";
        String taskOther = "IT-WF-" + tag + "-T3";
        String taskParticipant = "IT-WF-" + tag + "-T4";
        boolean[] rolledBack = {false};

        Map<String, Object> result = tx.execute(status -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                                + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                                + "VALUES (:instId, :name, :procName, :sn, :starter, :status, :currentStep, :startTime, "
                                + ":bizType, :bizKey, 0, 0, 0)",
                        new MapSqlParameterSource("instId", instId).addValue("name", "IT请假流程-" + tag)
                                .addValue("procName", "请假审批").addValue("sn", "SN-IT-" + tag)
                                .addValue("starter", "101").addValue("status", 2)
                                .addValue("currentStep", "部门审批").addValue("startTime", Timestamp.valueOf(now))
                                .addValue("bizType", "leave").addValue("bizKey", "BK-IT-" + tag));
                insertTask(taskTodo, "IT待办-" + tag, instId, "101", 0, now, null);
                insertTask(taskDone, "IT已办-" + tag, instId, "101", 2, now.minusHours(1), now);
                insertTask(taskOther, "IT他人待办-" + tag, instId, "202", 0, now, null);
                insertTask(taskParticipant, "IT参与人任务-" + tag, instId, "202", 1, now, null);
                jdbc.update("INSERT INTO fe_wf_inst_step (step_instance_id, inst_id, step_name, sort_no, receive_time, "
                                + "deal_time, deal_user, del_flag, tenant_id) VALUES (:sid, :instId, :s1, 1, :t, :t, '101', 0, '000000')",
                        new MapSqlParameterSource("sid", "IT-WF-STEP-" + tag + "-1").addValue("instId", instId)
                                .addValue("s1", "发起").addValue("t", Timestamp.valueOf(now)));
                jdbc.update("INSERT INTO fe_wf_inst_step (step_instance_id, inst_id, step_name, sort_no, receive_time, "
                                + "deal_time, deal_user, del_flag, tenant_id) VALUES (:sid, :instId, :s2, 2, :t, NULL, NULL, 0, '000000')",
                        new MapSqlParameterSource("sid", "IT-WF-STEP-" + tag + "-2").addValue("instId", instId)
                                .addValue("s2", "部门审批").addValue("t", Timestamp.valueOf(now)));
                jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, approval_result, "
                                + "post_time, del_flag, tenant_id) VALUES (:oid, :instId, :u, :s, :c, 1, :t, 0, 0)",
                        new MapSqlParameterSource("oid", "IT-WF-OP-" + tag).addValue("instId", instId)
                                .addValue("u", "张三").addValue("s", "部门审批").addValue("c", "同意")
                                .addValue("t", Timestamp.valueOf(now)));

                // 跨租户探针：同租户上下文 "000000"(数值 0) 不得看见 tenant_id=999 / '999' 的实例、任务、步骤与意见
                String instForeign = "IT-WF-" + tag + "-FX";
                String taskForeignTodo = "IT-WF-" + tag + "-FXT";
                String taskForeignDone = "IT-WF-" + tag + "-FXD";
                jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                                + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                                + "VALUES (:instId, :name, :procName, :sn, :starter, :status, :currentStep, :startTime, "
                                + ":bizType, :bizKey, 999, 0, 0)",
                        new MapSqlParameterSource("instId", instForeign).addValue("name", "IT跨租户流程-" + tag)
                                .addValue("procName", "请假审批").addValue("sn", "SN-IT-FX-" + tag)
                                .addValue("starter", "101").addValue("status", 2)
                                .addValue("currentStep", "部门审批").addValue("startTime", Timestamp.valueOf(now))
                                .addValue("bizType", "leave").addValue("bizKey", "BK-IT-FX-" + tag));
                insertTaskForTenant(taskForeignTodo, "IT跨租户待办-" + tag, instForeign, "101", 0, now, null, 999L);
                insertTaskForTenant(taskForeignDone, "IT跨租户已办-" + tag, instForeign, "101", 2, now, now, 999L);
                jdbc.update("INSERT INTO fe_wf_inst_step (step_instance_id, inst_id, step_name, sort_no, receive_time, "
                                + "deal_time, deal_user, del_flag, tenant_id) VALUES (:sid, :instId, :s, 9, :t, NULL, NULL, 0, '999')",
                        new MapSqlParameterSource("sid", "IT-WF-STEP-" + tag + "-FX").addValue("instId", instId)
                                .addValue("s", "跨租户步骤").addValue("t", Timestamp.valueOf(now)));
                jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, approval_result, "
                                + "post_time, del_flag, tenant_id) VALUES (:oid, :instId, :u, :s, :c, 1, :t, 0, 999)",
                        new MapSqlParameterSource("oid", "IT-WF-OP-" + tag + "-FX").addValue("instId", instId)
                                .addValue("u", "跨租户意见").addValue("s", "跨租户步骤").addValue("c", "不应可见")
                                .addValue("t", Timestamp.valueOf(now)));

                WaCapabilityHandler initiated = new OaWorkflowCapabilities().workflowInitiatedList(jdbc);
                WaCapabilityHandler detail = new OaWorkflowCapabilities().workflowInstDetail(jdbc);
                WaCapabilityHandler todo = new WorkflowTodoCapability(jdbc);
                WaCapabilityHandler done = new WorkflowDoneCapability(jdbc);

                // 1) initiated.list：仅本人发起
                Map<String, Object> init101 = initiated.execute(ctx(101L), Map.of("limit", 30));
                List<Map<String, Object>> initItems = (List<Map<String, Object>>) init101.get("items");
                boolean starterSeesOwn = initItems.stream().anyMatch(x -> instId.equals(x.get("instId")));
                Map<String, Object> init202 = initiated.execute(ctx(202L), Map.of("limit", 30));
                List<Map<String, Object>> init202Items = (List<Map<String, Object>>) init202.get("items");
                boolean otherNotSee = init202Items.stream().noneMatch(x -> instId.equals(x.get("instId")));
                assertTrue(starterSeesOwn, "发起人应能看到自己发起的流程");
                assertTrue(otherNotSee, "非发起人不应看到他人发起的流程");

                // 2) todo.list：仅本人且未办结(0/1)
                Map<String, Object> todo101 = todo.execute(ctx(101L), Map.of("limit", 30));
                List<Map<String, Object>> todoItems = (List<Map<String, Object>>) todo101.get("todos");
                boolean todoSees = todoItems.stream().anyMatch(x -> taskTodo.equals(x.get("taskId")));
                boolean todoNotDone = todoItems.stream().noneMatch(x -> taskDone.equals(x.get("taskId")));
                boolean todoNotOther = todoItems.stream().noneMatch(x -> taskOther.equals(x.get("taskId")));
                assertTrue(todoSees && todoNotDone && todoNotOther, "待办应仅包含本人未办结任务");
                assertEquals(todoItems.size(), ((Number) todo101.get("count")).intValue());

                // 3) done.list：仅本人已办结(2/3)
                Map<String, Object> done101 = done.execute(ctx(101L), Map.of("limit", 30));
                List<Map<String, Object>> doneItems = (List<Map<String, Object>>) done101.get("items");
                boolean doneSees = doneItems.stream().anyMatch(x -> taskDone.equals(x.get("taskId")));
                boolean doneNotTodo = doneItems.stream().noneMatch(x -> taskTodo.equals(x.get("taskId")));
                assertTrue(doneSees && doneNotTodo, "已办应仅包含本人已办结任务");

                // 4) inst.detail：发起人/参与人可见，无关用户拒绝
                Map<String, Object> detail101 = detail.execute(ctx(101L), Map.of("instId", instId));
                Map<String, Object> instance = (Map<String, Object>) detail101.get("instance");
                List<Map<String, Object>> steps = (List<Map<String, Object>>) detail101.get("steps");
                List<Map<String, Object>> opinions = (List<Map<String, Object>>) detail101.get("opinions");
                assertEquals(instId, instance.get("instId"));
                assertEquals("执行中", instance.get("status"));
                assertEquals(2, steps.size());
                assertEquals(1, opinions.size());
                assertEquals("同意", opinions.get(0).get("approvalResult"));

                Map<String, Object> detail202 = detail.execute(ctx(202L), Map.of("instId", instId));
                assertEquals(instId, ((Map<String, Object>) detail202.get("instance")).get("instId"));

                IllegalArgumentException denied = assertThrows(IllegalArgumentException.class,
                        () -> detail.execute(ctx(999L), Map.of("instId", instId)));
                assertTrue(denied.getMessage().contains("无权查看"));

                IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                        () -> detail.execute(ctx(101L), Map.of()));
                assertTrue(missing.getMessage().contains("instId") || missing.getMessage().contains("不能为空"));

                // 4b) 跨租户隔离：同用户、同角色但不同租户的数据不可见/不可查
                boolean crossInitiatedHidden = initItems.stream().noneMatch(x -> instForeign.equals(x.get("instId")));
                boolean crossTodoHidden = todoItems.stream().noneMatch(x -> taskForeignTodo.equals(x.get("taskId")));
                boolean crossDoneHidden = doneItems.stream().noneMatch(x -> taskForeignDone.equals(x.get("taskId")));
                IllegalArgumentException crossDetail = assertThrows(IllegalArgumentException.class,
                        () -> detail.execute(ctx(101L), Map.of("instId", instForeign)));
                assertTrue(crossInitiatedHidden, "initiated.list 不得返回其他租户实例");
                assertTrue(crossTodoHidden, "todo.list 不得返回其他租户任务");
                assertTrue(crossDoneHidden, "done.list 不得返回其他租户任务");
                assertTrue(crossDetail.getMessage().contains("不存在"), "inst.detail 不得返回其他租户实例");
                boolean crossStepHidden = steps.size() == 2;
                boolean crossOpinionHidden = opinions.size() == 1;
                assertTrue(crossStepHidden && crossOpinionHidden, "detail 步骤/意见不得包含其他租户记录");

                // 4c) B-11：四个读能力输出必须带 sourceRefs 与 dataReady
                List<Map<String, Object>> initRefs = (List<Map<String, Object>>) init101.get("sourceRefs");
                List<Map<String, Object>> todoRefs = (List<Map<String, Object>>) todo101.get("sourceRefs");
                List<Map<String, Object>> doneRefs = (List<Map<String, Object>>) done101.get("sourceRefs");
                List<Map<String, Object>> detailRefs = (List<Map<String, Object>>) detail101.get("sourceRefs");
                assertEquals(Boolean.TRUE, init101.get("dataReady"));
                assertEquals(Boolean.TRUE, todo101.get("dataReady"));
                assertEquals(Boolean.TRUE, done101.get("dataReady"));
                assertEquals(Boolean.TRUE, detail101.get("dataReady"));
                assertTrue(initRefs != null && initRefs.stream().anyMatch(r -> "query".equals(r.get("type"))
                        && "workflow.initiated.list".equals(r.get("id")) && "/workflow/workflow/task".equals(r.get("route"))));
                assertTrue(todoRefs != null && todoRefs.stream().anyMatch(r -> "query".equals(r.get("type"))
                        && "workflow.todo.list".equals(r.get("id"))));
                assertTrue(doneRefs != null && doneRefs.stream().anyMatch(r -> "query".equals(r.get("type"))
                        && "workflow.done.list".equals(r.get("id"))));
                assertTrue(detailRefs != null && detailRefs.stream().anyMatch(r -> "D3WorkflowInstance".equals(r.get("type"))
                        && instId.equals(r.get("id"))));

                // 4d) B-11：无数据不编造 —— 空列表 dataReady=false 且带非空 notice，仍可溯源 sourceRefs
                long emptyUid = 800_000_000L + Math.abs((long) tag.hashCode()) % 90_000_000L;
                Map<String, Object> todoEmpty = todo.execute(ctx(emptyUid), Map.of("limit", 5));
                Map<String, Object> doneEmpty = done.execute(ctx(emptyUid), Map.of("limit", 5));
                Map<String, Object> initEmpty = initiated.execute(ctx(emptyUid), Map.of("limit", 5));
                boolean emptyOk = ((List<?>) todoEmpty.get("todos")).isEmpty()
                        && ((List<?>) doneEmpty.get("items")).isEmpty()
                        && ((List<?>) initEmpty.get("items")).isEmpty()
                        && Boolean.FALSE.equals(todoEmpty.get("dataReady"))
                        && Boolean.FALSE.equals(doneEmpty.get("dataReady"))
                        && Boolean.FALSE.equals(initEmpty.get("dataReady"))
                        && todoEmpty.get("notice") != null && !String.valueOf(todoEmpty.get("notice")).isBlank()
                        && doneEmpty.get("notice") != null && !String.valueOf(doneEmpty.get("notice")).isBlank()
                        && initEmpty.get("notice") != null && !String.valueOf(initEmpty.get("notice")).isBlank()
                        && ((List<?>) todoEmpty.get("sourceRefs")).size() == 1
                        && ((List<?>) doneEmpty.get("sourceRefs")).size() == 1
                        && ((List<?>) initEmpty.get("sourceRefs")).size() == 1;
                assertTrue(emptyOk, "空列表必须 dataReady=false + 非空 notice + sourceRefs");

                // 5) 真实延迟采样（e_perf 依据）：30 次 todo.list 查询
                List<Double> samples = new ArrayList<>();
                for (int i = 0; i < 30; i++) {
                    long t0 = System.nanoTime();
                    todo.execute(ctx(101L), Map.of("limit", 30));
                    samples.add((System.nanoTime() - t0) / 1_000_000.0);
                }
                samples.sort(Double::compare);
                double p50 = samples.get((int) (samples.size() * 0.50));
                double p95 = samples.get(Math.min(samples.size() - 1, (int) (samples.size() * 0.95)));
                double p99 = samples.get(Math.min(samples.size() - 1, (int) (samples.size() * 0.99)));

                report.put("instanceId", instId);
                report.put("initiatedStarterVisible", starterSeesOwn);
                report.put("initiatedOtherHidden", otherNotSee);
                report.put("todoOwnVisible", todoSees);
                report.put("todoDoneExcluded", todoNotDone);
                report.put("todoOtherHidden", todoNotOther);
                report.put("doneOwnVisible", doneSees);
                report.put("doneTodoExcluded", doneNotTodo);
                report.put("detailSteps", steps.size());
                report.put("detailOpinions", opinions.size());
                report.put("detailParticipantAllowed", true);
                report.put("detailNonParticipantRejected", denied.getMessage());
                report.put("detailMissingRequiredRejected", missing.getMessage());
                report.put("crossTenantInitiatedHidden", crossInitiatedHidden);
                report.put("crossTenantTodoHidden", crossTodoHidden);
                report.put("crossTenantDoneHidden", crossDoneHidden);
                report.put("crossTenantDetailRejected", crossDetail.getMessage());
                report.put("crossTenantStepHidden", crossStepHidden);
                report.put("crossTenantOpinionHidden", crossOpinionHidden);
                report.put("sourceRefs", Map.of(
                        "workflow.initiated.list", initRefs,
                        "workflow.todo.list", todoRefs,
                        "workflow.done.list", doneRefs,
                        "workflow.inst.detail", detailRefs));
                report.put("dataReady", Map.of(
                        "initiated", init101.get("dataReady"),
                        "todo", todo101.get("dataReady"),
                        "done", done101.get("dataReady"),
                        "detail", detail101.get("dataReady")));
                report.put("emptyNotice", Map.of(
                        "todo", String.valueOf(todoEmpty.get("notice")),
                        "done", String.valueOf(doneEmpty.get("notice")),
                        "initiated", String.valueOf(initEmpty.get("notice"))));
                report.put("emptyDataReadyFalse", emptyOk);
                report.put("b11Semantics", true);
                report.put("latencySamples", samples.size());
                report.put("latencyMs", Map.of(
                        "p50", Math.round(p50 * 1000) / 1000.0,
                        "p95", Math.round(p95 * 1000) / 1000.0,
                        "p99", Math.round(p99 * 1000) / 1000.0,
                        "min", Math.round(samples.get(0) * 1000) / 1000.0,
                        "max", Math.round(samples.get(samples.size() - 1) * 1000) / 1000.0));
                report.put("handlers", List.of(initiated.code(), detail.code(), todo.code(), done.code()));
                status.setRollbackOnly();
                rolledBack[0] = true;
                return report;
            } catch (RuntimeException e) {
                status.setRollbackOnly();
                throw e;
            }
        });
        assertNotNull(result);
        boolean after = countRows("fe_wf_inst_info", "inst_id", instId) == 0
                && countRows("fe_wf_task", "task_id", taskTodo) == 0
                && countRows("fe_wf_inst_step", "inst_id", instId) == 0
                && countRows("fe_wf_opinion", "inst_id", instId) == 0;
        assertTrue(rolledBack[0]);
        assertTrue(after, "事务回滚后探针数据必须零残留");
        report.put("transactionRolledBack", rolledBack[0]);
        report.put("rowsAfterRollback", 0);
        writeReport("D3-01-04-read-capabilities", report);
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowCapabilityBranchesAndEmptySemanticsAgainstRealPostgres() {
        Map<String, Object> report = new LinkedHashMap<>();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        long starterId = 900_000_000L + Math.abs((long) tag.hashCode()) % 9_000_000L;
        String starter = String.valueOf(starterId);
        boolean[] rolledBack = {false};
        Map<String, Object> result = tx.execute(status -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                String[] instIds = new String[4];
                int[] statuses = {1, 3, 5, 99};
                Integer[] approvalResults = {null, 1, 2, 7};
                for (int i = 0; i < statuses.length; i++) {
                    instIds[i] = "IT-WF-" + tag + "-S" + i;
                    jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                                    + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                                    + "VALUES (:instId, :name, :procName, :sn, :starter, :status, :currentStep, :startTime, "
                                    + ":bizType, :bizKey, 0, 0, 0)",
                            new MapSqlParameterSource("instId", instIds[i])
                                    .addValue("name", "IT分支流程-" + i + "-" + tag)
                                    .addValue("procName", "请假审批").addValue("sn", "SN-IT-B-" + tag + "-" + i)
                                    .addValue("starter", starter).addValue("status", statuses[i])
                                    .addValue("currentStep", "部门审批").addValue("startTime", Timestamp.valueOf(now))
                                    .addValue("bizType", "leave").addValue("bizKey", "BK-IT-B-" + tag + "-" + i));
                    jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, "
                                    + "approval_result, post_time, del_flag, tenant_id) "
                                    + "VALUES (:oid, :instId, :u, :s, :c, :ar, :t, 0, 0)",
                            new MapSqlParameterSource("oid", "IT-WF-OP-" + tag + "-B" + i)
                                    .addValue("instId", instIds[i]).addValue("u", "张三")
                                    .addValue("s", "部门审批").addValue("c", "意见" + i)
                                    .addValue("ar", approvalResults[i]).addValue("t", Timestamp.valueOf(now)));
                }
                // 待办 create_time 置空覆盖 fmt(null)；status=3 覆盖已办「已驳回」分支
                insertTask("IT-WF-" + tag + "-BT1", "IT待办-" + tag, instIds[0], starter, 0, null, null);
                insertTask("IT-WF-" + tag + "-BT2", "IT已办驳回-" + tag, instIds[0], starter, 3, now, null);

                WaCapabilityHandler initiated = new OaWorkflowCapabilities().workflowInitiatedList(jdbc);
                WaCapabilityHandler detail = new OaWorkflowCapabilities().workflowInstDetail(jdbc);
                WaCapabilityHandler todo = new WorkflowTodoCapability(jdbc);
                WaCapabilityHandler done = new WorkflowDoneCapability(jdbc);

                // statusText 四个分支（1=申请中 / 3=已办结 / 5=退回中 / 99=孤儿标记）
                // 口径来源：OaCapabilitySupport.workflowStatusText 权威映射（ProcessInstanceStatusEnum）
                Map<String, Object> init = initiated.execute(ctx(starterId), Map.of("limit", "30"));
                List<Map<String, Object>> initItems = (List<Map<String, Object>>) init.get("items");
                List<String> initStatuses = initItems.stream().map(x -> String.valueOf(x.get("status"))).toList();
                boolean statusBranches = initStatuses.containsAll(List.of("申请中", "已办结", "退回中", "孤儿标记"));
                assertTrue(statusBranches, "statusText 应覆盖 1/3/5/99: " + initStatuses);
                // 权威映射的其余分支（0=已撤回 / 4=已取消 / 9=已终止 / 其他(n)）逐项断言，防映射回退
                assertEquals("已撤回", OaCapabilitySupport.workflowStatusText(0));
                assertEquals("申请中", OaCapabilitySupport.workflowStatusText(1));
                assertEquals("执行中", OaCapabilitySupport.workflowStatusText(2));
                assertEquals("已办结", OaCapabilitySupport.workflowStatusText(3));
                assertEquals("已取消", OaCapabilitySupport.workflowStatusText(4));
                assertEquals("退回中", OaCapabilitySupport.workflowStatusText(5));
                assertEquals("已终止", OaCapabilitySupport.workflowStatusText(9));
                assertEquals("孤儿标记", OaCapabilitySupport.workflowStatusText(99));
                assertEquals("其他(7)", OaCapabilitySupport.workflowStatusText(7));
                assertEquals("其他(8)", OaCapabilitySupport.workflowStatusText(8));

                // resultText 四个分支（null/1/2/其他） + admin 分支放行非参与实例
                CapabilityContext adminCtx = new CapabilityContext("000000", 123456L, null, true,
                        "127.0.0.1", null, null, null);
                Object[] expectedResults = {null, "同意", "不同意", "7"};
                boolean approvalBranches = true;
                for (int i = 0; i < instIds.length; i++) {
                    Map<String, Object> d = detail.execute(adminCtx, Map.of("instId", instIds[i]));
                    List<Map<String, Object>> opinions = (List<Map<String, Object>>) d.get("opinions");
                    boolean match = opinions.size() == 1
                            && java.util.Objects.equals(expectedResults[i], opinions.get(0).get("approvalResult"));
                    if (i == 0) {
                        match &= "申请中".equals(((Map<String, Object>) d.get("instance")).get("status"));
                    }
                    approvalBranches &= match;
                }
                assertTrue(approvalBranches, "resultText 应覆盖 null/1/2/其他，且 admin 可查看非参与实例");
                assertEquals(Boolean.TRUE, detail.execute(adminCtx, Map.of("instId", instIds[0])).get("dataReady"));

                // intArg / limit 分支：字符串、默认、越界钳制、非法值回落、args=null
                Map<String, Object> todoStr = todo.execute(ctx(starterId), Map.of("limit", "30"));
                assertTrue(((Number) todoStr.get("count")).intValue() >= 1);
                Map<String, Object> todoClampHigh = todo.execute(ctx(starterId), Map.of("limit", 999));
                assertEquals(todoStr.get("count"), todoClampHigh.get("count"));
                Map<String, Object> todoDefault = todo.execute(ctx(starterId), Map.of());
                assertEquals(todoDefault.get("count"), todoStr.get("count"));
                Map<String, Object> todoBad = todo.execute(ctx(starterId), Map.of("limit", "abc"));
                assertEquals(todoDefault.get("count"), todoBad.get("count"));
                Map<String, Object> todoNullArgs = todo.execute(ctx(starterId), null);
                assertEquals(todoDefault.get("count"), todoNullArgs.get("count"));
                // 已办列表：limit 需足够大才能覆盖到历史兼容口径（fe_wf_task.assignee + status=3）的那一行，
                // 否则负数 limit 被钳制后只返回首行，兼容分支永远取不到（2026-12-29 断言更新）。
                Map<String, Object> doneRows = done.execute(ctx(starterId), Map.of("limit", "30"));
                List<Map<String, Object>> doneItems = (List<Map<String, Object>>) doneRows.get("items");
                assertTrue(doneItems.stream().anyMatch(x -> "已驳回".equals(x.get("status"))
                        && x.get("endTime") == null), "已办应覆盖 status=3 与 endTime=null");
                // limit 钳制：负数与越界均被钳到合法区间，且不影响上述分支覆盖
                Map<String, Object> doneClamp = done.execute(ctx(starterId), Map.of("limit", "-5"));
                assertTrue(((List<?>) doneClamp.get("items")).size()
                        <= ((List<?>) done.execute(ctx(starterId), Map.of("limit", "30")).get("items")).size(),
                        "负数 limit 钳制后返回行数不应多于正常 limit");

                // B-11：空列表 dataReady=false + 非空 notice + sourceRefs；detail 不存在实例
                long emptyUid = 800_000_000L + Math.abs((long) tag.hashCode()) % 90_000_000L;
                Map<String, Object> todoEmpty = todo.execute(ctx(emptyUid), Map.of("limit", 5));
                Map<String, Object> doneEmpty = done.execute(ctx(emptyUid), Map.of("limit", 5));
                Map<String, Object> initEmpty = initiated.execute(ctx(emptyUid), null);
                boolean emptyOk = ((List<?>) todoEmpty.get("todos")).isEmpty()
                        && ((List<?>) doneEmpty.get("items")).isEmpty()
                        && ((List<?>) initEmpty.get("items")).isEmpty()
                        && Boolean.FALSE.equals(todoEmpty.get("dataReady"))
                        && Boolean.FALSE.equals(doneEmpty.get("dataReady"))
                        && Boolean.FALSE.equals(initEmpty.get("dataReady"))
                        && todoEmpty.get("notice") != null && !String.valueOf(todoEmpty.get("notice")).isBlank()
                        && doneEmpty.get("notice") != null && !String.valueOf(doneEmpty.get("notice")).isBlank()
                        && initEmpty.get("notice") != null && !String.valueOf(initEmpty.get("notice")).isBlank();
                assertTrue(emptyOk, "空列表必须 dataReady=false 且带非空 notice");
                IllegalArgumentException missingInst = assertThrows(IllegalArgumentException.class,
                        () -> detail.execute(ctx(starterId), Map.of("instId", "IT-WF-" + tag + "-NOPE")));
                assertTrue(missingInst.getMessage().contains("不存在"));
                assertTrue(init.get("sourceRefs") instanceof List<?> ir && ir.size() == 1);
                assertTrue(todoEmpty.get("sourceRefs") instanceof List<?> tr && tr.size() == 1);

                report.put("statusBranches", statusBranches);
                report.put("approvalBranches", approvalBranches);
                report.put("limitBranches", true);
                report.put("emptyNoticeOk", emptyOk);
                report.put("emptyNotices", Map.of(
                        "todo", String.valueOf(todoEmpty.get("notice")),
                        "done", String.valueOf(doneEmpty.get("notice")),
                        "initiated", String.valueOf(initEmpty.get("notice"))));
                report.put("detailMissingRejected", missingInst.getMessage());
                status.setRollbackOnly();
                rolledBack[0] = true;
                return report;
            } catch (RuntimeException e) {
                status.setRollbackOnly();
                throw e;
            }
        });
        assertNotNull(result);
        boolean after = countRows("fe_wf_inst_info", "inst_id", "IT-WF-" + tag + "-S0") == 0
                && countRows("fe_wf_task", "task_id", "IT-WF-" + tag + "-BT1") == 0
                && countRows("fe_wf_opinion", "inst_id", "IT-WF-" + tag + "-S0") == 0;
        assertTrue(rolledBack[0] && after, "事务回滚后探针数据必须零残留");
        report.put("transactionRolledBack", rolledBack[0]);
        report.put("rowsAfterRollback", 0);
        writeReport("D3-01-04-capability-branches", report);
    }

    private static void insertTask(String taskId, String taskName, String instId, String assignee, int status,
                                   LocalDateTime createTime, LocalDateTime endTime) {
        insertTaskForTenant(taskId, taskName, instId, assignee, status, createTime, endTime, 0L);
    }

    private static void insertTaskForTenant(String taskId, String taskName, String instId, String assignee,
                                            int status, LocalDateTime createTime, LocalDateTime endTime,
                                            long tenantId) {
        jdbc.update("INSERT INTO fe_wf_task (task_id, task_name, proc_inst_id, assignee, status, business_type, "
                        + "business_key, create_time, end_time, del_flag, tenant_id) "
                        + "VALUES (:taskId, :taskName, :instId, :assignee, :status, 'leave', :bizKey, :createTime, "
                        + ":endTime, 0, :tenantId)",
                new MapSqlParameterSource("taskId", taskId).addValue("taskName", taskName)
                        .addValue("instId", instId).addValue("assignee", assignee).addValue("status", status)
                        .addValue("bizKey", "BK-IT")
                        .addValue("createTime", createTime == null ? null : Timestamp.valueOf(createTime))
                        .addValue("endTime", endTime == null ? null : Timestamp.valueOf(endTime))
                        .addValue("tenantId", tenantId));
    }

    private static ObjectProvider<OaActionGateway> provider(OaActionGateway gateway) {
        return new ObjectProvider<>() {
            @Override
            public OaActionGateway getObject() {
                if (gateway == null) {
                    throw new IllegalStateException("no gateway");
                }
                return gateway;
            }

            @Override
            public OaActionGateway getIfAvailable() {
                return gateway;
            }
        };
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowWriteCapabilitiesValidateArgsAndDispatchToGateway() throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        AtomicReference<String> lastMethod = new AtomicReference<>();
        AtomicReference<Object[]> lastArgs = new AtomicReference<>();
        OaActionGateway recording = (OaActionGateway) Proxy.newProxyInstance(
                OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
                (proxy, method, args) -> {
                    lastMethod.set(method.getName());
                    lastArgs.set(args);
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("success", true);
                    out.put("dispatchedTo", method.getName());
                    return out;
                });
        OaWorkflowWriteCapabilities caps = new OaWorkflowWriteCapabilities();

        // 1) 网关缺失 fail-closed
        WaCapabilityHandler startNoGw = caps.workflowInstanceStart(provider(null));
        IllegalStateException noGw = assertThrows(IllegalStateException.class,
                () -> startNoGw.execute(ctx(101L), Map.of("procKey", "leave", "title", "请假")));
        assertTrue(noGw.getMessage().contains("流程写操作网关未装配"));

        // 2) start：procId/procKey 至少一个，title 必填
        WaCapabilityHandler start = caps.workflowInstanceStart(provider(recording));
        assertThrows(IllegalArgumentException.class, () -> start.execute(ctx(101L), Map.of("title", "请假")));
        assertThrows(IllegalArgumentException.class, () -> start.execute(ctx(101L), Map.of("procKey", "leave")));
        Map<String, Object> started = start.execute(ctx(101L), Map.of(
                "procKey", "leave", "title", "请假申请", "variables", Map.of("days", 3)));
        assertEquals("startWorkflow", lastMethod.get());
        assertEquals(101L, lastArgs.get()[0]);
        assertEquals("leave", lastArgs.get()[2]);
        assertEquals("请假申请", lastArgs.get()[3]);
        assertEquals("startWorkflow", started.get("dispatchedTo"));

        // 3) approve：taskId 必填
        WaCapabilityHandler approve = caps.workflowTaskApprove(provider(recording));
        assertThrows(IllegalArgumentException.class, () -> approve.execute(ctx(101L), Map.of("opinion", "同意")));
        approve.execute(ctx(101L), Map.of("taskId", "T-1", "opinion", "同意"));
        assertEquals("approveTask", lastMethod.get());
        assertEquals("T-1", lastArgs.get()[1]);
        assertEquals("同意", lastArgs.get()[2]);

        // 4) reject
        WaCapabilityHandler reject = caps.workflowTaskReject(provider(recording));
        assertThrows(IllegalArgumentException.class, () -> reject.execute(ctx(101L), Map.of("taskId", " ")));
        reject.execute(ctx(101L), Map.of("taskId", "T-1", "opinion", "驳回"));
        assertEquals("rejectTask", lastMethod.get());

        // 5) withdraw
        WaCapabilityHandler withdraw = caps.workflowInstanceWithdraw(provider(recording));
        assertThrows(IllegalArgumentException.class, () -> withdraw.execute(ctx(101L), Map.of()));
        withdraw.execute(ctx(101L), Map.of("instId", "I-1", "opinion", "撤回"));
        assertEquals("withdrawProcess", lastMethod.get());

        // 6) transfer：targetUserId 必须是数字员工ID
        WaCapabilityHandler transfer = caps.workflowTaskTransfer(provider(recording));
        assertThrows(IllegalArgumentException.class,
                () -> transfer.execute(ctx(101L), Map.of("taskId", "T-1")));
        assertThrows(IllegalArgumentException.class,
                () -> transfer.execute(ctx(101L), Map.of("taskId", "T-1", "targetUserId", "not-a-number")));
        transfer.execute(ctx(101L), Map.of("taskId", "T-1", "targetUserId", "202"));
        assertEquals("transferTask", lastMethod.get());
        assertEquals("202", lastArgs.get()[2]);

        // 7) variables 类型/数量/键名护栏（空键、超长键、null 默认空 Map）
        Map<String, Object> tooMany = new LinkedHashMap<>();
        for (int i = 0; i < 51; i++) {
            tooMany.put("k" + i, i);
        }
        assertThrows(IllegalArgumentException.class,
                () -> start.execute(ctx(101L), Map.of("procKey", "leave", "title", "x", "variables", tooMany)));
        assertThrows(IllegalArgumentException.class,
                () -> start.execute(ctx(101L), Map.of("procKey", "leave", "title", "x", "variables", "not-object")));
        assertThrows(IllegalArgumentException.class,
                () -> start.execute(ctx(101L), Map.of("procKey", "leave", "title", "x", "variables", Map.of(" ", 1))));
        assertThrows(IllegalArgumentException.class,
                () -> start.execute(ctx(101L), Map.of("procKey", "leave", "title", "x", "variables",
                        Map.of("k".repeat(65), 1))));
        assertEquals("startWorkflow", started.get("dispatchedTo"));
        Map<String, Object> startedNoVars = start.execute(ctx(101L), Map.of("procKey", "leave", "title", "无变量"));
        assertEquals("startWorkflow", startedNoVars.get("dispatchedTo"));

        // 7b) B-04：缺失租户上下文 fail-closed（5 个写能力全部拒绝，不触达网关）
        CapabilityContext noTenant = new CapabilityContext(null, 101L, 10L, false, "127.0.0.1", null, null, null);
        List<WaCapabilityHandler> writes = List.of(start, approve, reject, withdraw, transfer);
        boolean missingTenantRejected = true;
        for (WaCapabilityHandler handler : writes) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> handler.execute(noTenant, Map.of("procKey", "leave", "title", "x",
                            "taskId", "T-1", "instId", "I-1", "targetUserId", "202")));
            missingTenantRejected &= e.getMessage().contains("缺少租户上下文");
        }
        assertTrue(missingTenantRejected, "写能力缺租户上下文必须 fail-closed");

        // 8) sideEffect / 元数据契约：写能力全部 WRITE，读能力全部 READ
        assertEquals("WRITE", start.sideEffect());
        assertEquals("WRITE", approve.sideEffect());
        assertEquals("WRITE", reject.sideEffect());
        assertEquals("WRITE", withdraw.sideEffect());
        assertEquals("WRITE", transfer.sideEffect());
        WaCapabilityHandler todoHandler = new WorkflowTodoCapability(jdbc);
        WaCapabilityHandler doneHandler = new WorkflowDoneCapability(jdbc);
        for (WaCapabilityHandler h : List.of(todoHandler, doneHandler)) {
            assertEquals("READ", h.sideEffect());
            assertFalse(h.name().isBlank());
            assertFalse(h.description().isBlank());
            assertFalse(h.category().isBlank());
            assertFalse(h.parametersSchema().isBlank());
        }
        assertFalse(start.parametersSchema().isBlank());

        report.put("gatewayMissingFailClosed", noGw.getMessage());
        report.put("startDispatch", true);
        report.put("approveDispatch", true);
        report.put("rejectDispatch", true);
        report.put("withdrawDispatch", true);
        report.put("transferDispatch", true);
        report.put("argumentGuards", List.of(
                "start requires procId|procKey", "start requires title", "approve requires taskId",
                "reject rejects blank taskId", "withdraw requires instId",
                "transfer requires numeric targetUserId", "variables must be object with <=50 keys"));
        report.put("missingTenantFailClosed", missingTenantRejected);
        report.put("sideEffects", Map.of("write", 5, "read", 2));
        writeReport("D3-01-04-write-capabilities", report);
    }
}
