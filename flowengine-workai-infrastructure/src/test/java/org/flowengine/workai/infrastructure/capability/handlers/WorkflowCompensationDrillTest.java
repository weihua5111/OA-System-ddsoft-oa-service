package org.flowengine.workai.infrastructure.capability.handlers;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * B-08 流程域补偿演练（真实 PostgreSQL 事务内执行 → 按 ADR-009 Runbook 补偿 → 状态/审计/Outbox 核对 → 回滚零残留）。
 *
 * <p>覆盖 8 个 L3/L4 动作：workflow.task.approve / reject / transfer / instance.withdraw、
 * d30101.publish / d30102.decide / d30102.transfer / d30103.act。演练在真实 PG 事务内按 Runbook SQL 执行，
 * 属于可验证的 runbook 演练证据（非 HTTP 端到端，业务写由领域服务在同一组业务表上产生）。
 */
@Tag("integration")
@Tag("local")
class WorkflowCompensationDrillTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final ObjectMapper OM = new ObjectMapper();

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

    private static NamedParameterJdbcTemplate jdbc() {
        if (PWD == null || PWD.isBlank()) {
            throw new IllegalStateException("compensation drill requires D3_IT_PASSWORD (D-11: no silent skip)");
        }
        return new NamedParameterJdbcTemplate(new DriverManagerDataSource(JDBC, USER, PWD));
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
            body.put("method", "真实 PostgreSQL 事务内按 ADR-009 Runbook SQL 补偿演练：执行→补偿→状态/审计/Outbox 核对→回滚（非 HTTP 端到端）");
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowCompensationDrillsFollowAdrRunbook() {
        NamedParameterJdbcTemplate jdbc = jdbc();
        TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(jdbc.getJdbcTemplate().getDataSource()));
        String tag = UUID.randomUUID().toString().substring(0, 8);
        boolean[] rolledBack = {false};

        Map<String, Object> drills = tx.execute(status -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("workflow.task.approve", drillApprove(jdbc, tag, now));
                out.put("workflow.task.reject", drillReject(jdbc, tag, now));
                out.put("workflow.task.transfer", drillTransfer(jdbc, tag, now));
                out.put("workflow.instance.withdraw", drillWithdraw(jdbc, tag, now));
                out.put("d30101.publish", drillPublish(jdbc, tag, now));
                out.put("d30102.decide", drillD30102Decide(jdbc, tag, now));
                out.put("d30102.transfer", drillD30102Transfer(jdbc, tag, now));
                out.put("d30103.act", drillD30103Act(jdbc, tag, now));
                status.setRollbackOnly();
                rolledBack[0] = true;
                return out;
            } catch (RuntimeException e) {
                status.setRollbackOnly();
                throw e;
            }
        });
        assertNotNull(drills);
        assertEquals(8, drills.size());
        drills.values().forEach(v -> assertTrue(Boolean.TRUE.equals(((Map<String, Object>) v).get("verified"))));

        Long leftoverAudit = jdbc.queryForObject(
                "SELECT count(*) FROM audit_operation_log WHERE id LIKE :p",
                new MapSqlParameterSource("p", "IT-AUD-" + tag + "-%"), Long.class);
        Long leftoverOutbox = jdbc.queryForObject(
                "SELECT count(*) FROM sys_event_outbox WHERE event_id LIKE :p",
                new MapSqlParameterSource("p", "IT-EVT-" + tag + "-%"), Long.class);
        Long leftoverInst = jdbc.queryForObject(
                "SELECT count(*) FROM fe_wf_inst_info WHERE inst_id LIKE :p",
                new MapSqlParameterSource("p", "IT-WF-" + tag + "-%"), Long.class);
        Long leftoverTask = jdbc.queryForObject(
                "SELECT count(*) FROM fe_wf_task WHERE task_id LIKE :p",
                new MapSqlParameterSource("p", "IT-WF-" + tag + "-%"), Long.class);
        boolean zero = leftoverAudit == 0 && leftoverOutbox == 0 && leftoverInst == 0 && leftoverTask == 0;
        assertTrue(rolledBack[0], "演练事务必须回滚");
        assertTrue(zero, "事务回滚后演练数据必须零残留");

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("actions", drills);
        report.put("drillCount", drills.size());
        report.put("allVerified", true);
        report.put("transactionRolledBack", rolledBack[0]);
        report.put("rowsAfterRollback", Map.of(
                "audit_operation_log", leftoverAudit,
                "sys_event_outbox", leftoverOutbox,
                "fe_wf_inst_info", leftoverInst,
                "fe_wf_task", leftoverTask));
        writeReport("D3-01-04-compensation-drill", report);
        // 同一真实 PG 演练同时按其余流程任务前缀落盘，供 d30101.publish / d30102.decide+transfer / d30103.act
        // 所属 Feature 的 B-08 补偿演练证据按 task 前缀发现（内容一致，非另造结果）。
        for (String taskScoped : new String[]{"D3-01-01", "D3-01-02", "D3-01-03"}) {
            writeReport(taskScoped + "-compensation-drill", report);
        }
    }

    // ---------------- workflow.task.approve ----------------

    private Map<String, Object> drillApprove(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String instId = "IT-WF-" + tag + "-APP";
        String taskId = "IT-WF-" + tag + "-APPT";
        String opinionId = "IT-WF-OP-" + tag + "-APP";
        String eventId = "IT-EVT-" + tag + "-APP";
        String corr = "corr-app-" + tag;
        insertLegacyInstance(jdbc, instId, "101", 2, "部门审批", now, tag);
        insertLegacyTask(jdbc, taskId, "IT待办-" + tag, instId, "101", 0, now, null);
        String auditId = "IT-AUD-" + tag + "-APP1";
        String compAuditId = "IT-AUD-" + tag + "-APP2";
        // 模拟审批通过执行：实例 2→3、任务 0→2、写入同意意见
        assertEquals(1, jdbc.update("UPDATE fe_wf_inst_info SET status = 3, current_step_name = '办结' "
                + "WHERE inst_id = :i AND tenant_id = 0 AND status = 2", p("i", instId)));
        assertEquals(1, jdbc.update("UPDATE fe_wf_task SET status = 2, end_time = :t "
                + "WHERE task_id = :k AND tenant_id = 0 AND status = 0",
                p("k", taskId).addValue("t", Timestamp.valueOf(now))));
        jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, approval_result, "
                + "post_time, del_flag, tenant_id) VALUES (:o, :i, '张三', '部门审批', '同意', 1, :t, 0, 0)",
                p("o", opinionId).addValue("i", instId).addValue("t", Timestamp.valueOf(now)));
        insertOutbox(jdbc, eventId, "D3WorkflowInstanceApproved", instId, corr, false);
        insertAudit(jdbc, auditId, "approve", taskId, "workflow.task.approve", "审批通过", eventId);

        // 按 ADR-009 补偿：恢复实例/任务、软删除意见、跨租户必须 0 行
        int instBack = jdbc.update("UPDATE fe_wf_inst_info SET status = 2, current_step_name = '部门审批' "
                + "WHERE inst_id = :i AND tenant_id = 0 AND status = 3", p("i", instId));
        int taskBack = jdbc.update("UPDATE fe_wf_task SET status = 0, assignee = '101', end_time = NULL "
                + "WHERE task_id = :k AND tenant_id = 0 AND assignee = '101'", p("k", taskId));
        int opSoft = jdbc.update("UPDATE fe_wf_opinion SET del_flag = 1 "
                + "WHERE opinion_id = :o AND inst_id = :i AND tenant_id = 0", p("o", opinionId).addValue("i", instId));
        int cross = jdbc.update("UPDATE fe_wf_task SET status = 2 WHERE task_id = :k AND tenant_id = 999", p("k", taskId));
        String compEventId = "IT-EVT-" + tag + "-APP-C";
        insertOutbox(jdbc, compEventId, "D3WorkflowInstanceApproved", instId, corr, true);
        insertAudit(jdbc, compAuditId, "compensation", taskId, "workflow.task.approve", "补偿审批通过", eventId);

        Map<String, Object> inst = jdbc.queryForMap("SELECT status, current_step_name FROM fe_wf_inst_info "
                + "WHERE inst_id = :i AND tenant_id = 0", p("i", instId));
        Map<String, Object> task = jdbc.queryForMap("SELECT status, assignee, end_time FROM fe_wf_task "
                + "WHERE task_id = :k AND tenant_id = 0", p("k", taskId));
        Integer opDel = jdbc.queryForObject("SELECT del_flag FROM fe_wf_opinion WHERE opinion_id = :o AND tenant_id = 0",
                p("o", opinionId), Integer.class);
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", taskId).addValue("p", "IT-AUD-" + tag + "-APP%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", taskId).addValue("p", "IT-AUD-" + tag + "-APP%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = instBack == 1 && taskBack == 1 && opSoft == 1 && cross == 0
                && ((Number) inst.get("status")).intValue() == 2 && "部门审批".equals(inst.get("current_step_name"))
                && ((Number) task.get("status")).intValue() == 0 && "101".equals(task.get("assignee"))
                && task.get("end_time") == null && Integer.valueOf(1).equals(opDel)
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "inst.status=2, inst.step=部门审批, task.status=0, task.assignee=101, opinion.del_flag=0",
                "afterExecution", "inst.status=3, inst.step=办结, task.status=2, opinion.approval_result=1",
                "afterCompensation", "inst.status=" + inst.get("status") + ", inst.step=" + inst.get("current_step_name")
                        + ", task.status=" + task.get("status") + ", task.assignee=" + task.get("assignee")
                        + ", task.end_time=" + task.get("end_time") + ", opinion.del_flag=" + opDel),
                audits, compAudits, events, compEvents);
    }

    // ---------------- workflow.task.reject ----------------

    private Map<String, Object> drillReject(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String instId = "IT-WF-" + tag + "-REJ";
        String taskId = "IT-WF-" + tag + "-REJT";
        String opinionId = "IT-WF-OP-" + tag + "-REJ";
        String eventId = "IT-EVT-" + tag + "-REJ";
        String corr = "corr-rej-" + tag;
        insertLegacyInstance(jdbc, instId, "101", 2, "部门审批", now, tag);
        insertLegacyTask(jdbc, taskId, "IT待办-" + tag, instId, "101", 0, now, null);
        String auditId = "IT-AUD-" + tag + "-REJ1";
        String compAuditId = "IT-AUD-" + tag + "-REJ2";
        // 模拟驳回执行：实例 2→5(退回中)、任务 0→3(已驳回)
        assertEquals(1, jdbc.update("UPDATE fe_wf_inst_info SET status = 5, current_step_name = '上一步' "
                + "WHERE inst_id = :i AND tenant_id = 0 AND status = 2", p("i", instId)));
        assertEquals(1, jdbc.update("UPDATE fe_wf_task SET status = 3, end_time = :t "
                + "WHERE task_id = :k AND tenant_id = 0 AND status = 0",
                p("k", taskId).addValue("t", Timestamp.valueOf(now))));
        jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, approval_result, "
                + "post_time, del_flag, tenant_id) VALUES (:o, :i, '张三', '部门审批', '驳回', 2, :t, 0, 0)",
                p("o", opinionId).addValue("i", instId).addValue("t", Timestamp.valueOf(now)));
        insertOutbox(jdbc, eventId, "D3WorkflowInstanceRejected", instId, corr, false);
        insertAudit(jdbc, auditId, "reject", taskId, "workflow.task.reject", "审批驳回", eventId);

        int instBack = jdbc.update("UPDATE fe_wf_inst_info SET status = 2, current_step_name = '部门审批' "
                + "WHERE inst_id = :i AND tenant_id = 0 AND status = 5", p("i", instId));
        int taskBack = jdbc.update("UPDATE fe_wf_task SET status = 0, assignee = '101', end_time = NULL "
                + "WHERE task_id = :k AND tenant_id = 0 AND assignee = '101'", p("k", taskId));
        int opSoft = jdbc.update("UPDATE fe_wf_opinion SET del_flag = 1 "
                + "WHERE opinion_id = :o AND inst_id = :i AND tenant_id = 0", p("o", opinionId).addValue("i", instId));
        int cross = jdbc.update("UPDATE fe_wf_inst_info SET status = 2 WHERE inst_id = :i AND tenant_id = 999", p("i", instId));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-REJ-C", "D3WorkflowInstanceRejected", instId, corr, true);
        insertAudit(jdbc, compAuditId, "compensation", taskId, "workflow.task.reject", "补偿审批驳回", eventId);

        Map<String, Object> inst = jdbc.queryForMap("SELECT status, current_step_name FROM fe_wf_inst_info "
                + "WHERE inst_id = :i AND tenant_id = 0", p("i", instId));
        Map<String, Object> task = jdbc.queryForMap("SELECT status, assignee FROM fe_wf_task "
                + "WHERE task_id = :k AND tenant_id = 0", p("k", taskId));
        Integer opDel = jdbc.queryForObject("SELECT del_flag FROM fe_wf_opinion WHERE opinion_id = :o AND tenant_id = 0",
                p("o", opinionId), Integer.class);
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", taskId).addValue("p", "IT-AUD-" + tag + "-REJ%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", taskId).addValue("p", "IT-AUD-" + tag + "-REJ%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = instBack == 1 && taskBack == 1 && opSoft == 1 && cross == 0
                && ((Number) inst.get("status")).intValue() == 2 && "部门审批".equals(inst.get("current_step_name"))
                && ((Number) task.get("status")).intValue() == 0 && "101".equals(task.get("assignee"))
                && Integer.valueOf(1).equals(opDel) && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "inst.status=2, task.status=0, opinion.del_flag=0",
                "afterExecution", "inst.status=5, task.status=3, opinion.approval_result=2",
                "afterCompensation", "inst.status=" + inst.get("status") + ", task.status=" + task.get("status")
                        + ", task.assignee=" + task.get("assignee") + ", opinion.del_flag=" + opDel),
                audits, compAudits, events, compEvents);
    }

    // ---------------- workflow.task.transfer ----------------

    private Map<String, Object> drillTransfer(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String instId = "IT-WF-" + tag + "-TRF";
        String taskId = "IT-WF-" + tag + "-TRFT";
        String signId = "IT-WF-SU-" + tag + "-TRF";
        String eventId = "IT-EVT-" + tag + "-TRF";
        String corr = "corr-trf-" + tag;
        insertLegacyInstance(jdbc, instId, "101", 2, "部门审批", now, tag);
        insertLegacyTask(jdbc, taskId, "IT待办-" + tag, instId, "101", 0, now, null);
        jdbc.update("INSERT INTO fe_wf_step_sign_user (step_sign_user_id, inst_id, step_id, user_id, user_type, "
                + "sort_no, deal_status, task_id, del_flag, tenant_id) "
                + "VALUES (:s, :i, 'STEP-1', '101', 1, 1, 0, :k, 0, '000000')",
                p("s", signId).addValue("i", instId).addValue("k", taskId));
        String auditId = "IT-AUD-" + tag + "-TRF1";
        String compAuditId = "IT-AUD-" + tag + "-TRF2";
        // 模拟转办：assignee 101→202、步骤签署人 101→202
        assertEquals(1, jdbc.update("UPDATE fe_wf_task SET assignee = '202' "
                + "WHERE task_id = :k AND tenant_id = 0 AND assignee = '101'", p("k", taskId)));
        assertEquals(1, jdbc.update("UPDATE fe_wf_step_sign_user SET user_id = '202' "
                + "WHERE task_id = :k AND user_id = '101' AND tenant_id = '000000' AND del_flag = 0", p("k", taskId)));
        insertOutbox(jdbc, eventId, "D3WorkflowInstanceTransferred", instId, corr, false);
        insertAudit(jdbc, auditId, "transfer", taskId, "workflow.task.transfer", "转办任务", eventId);

        int taskBack = jdbc.update("UPDATE fe_wf_task SET assignee = '101' "
                + "WHERE task_id = :k AND tenant_id = 0 AND assignee = '202'", p("k", taskId));
        int signBack = jdbc.update("UPDATE fe_wf_step_sign_user SET user_id = '101' "
                + "WHERE task_id = :k AND user_id = '202' AND tenant_id = '000000' AND del_flag = 0", p("k", taskId));
        int cross = jdbc.update("UPDATE fe_wf_task SET assignee = '101' WHERE task_id = :k AND tenant_id = 999", p("k", taskId));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-TRF-C", "D3WorkflowInstanceTransferred", instId, corr, true);
        insertAudit(jdbc, compAuditId, "compensation", taskId, "workflow.task.transfer", "补偿转办", eventId);

        String assignee = jdbc.queryForObject("SELECT assignee FROM fe_wf_task WHERE task_id = :k AND tenant_id = 0",
                p("k", taskId), String.class);
        String signUser = jdbc.queryForObject("SELECT user_id FROM fe_wf_step_sign_user WHERE step_sign_user_id = :s",
                p("s", signId), String.class);
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", taskId).addValue("p", "IT-AUD-" + tag + "-TRF%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", taskId).addValue("p", "IT-AUD-" + tag + "-TRF%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = taskBack == 1 && signBack == 1 && cross == 0
                && "101".equals(assignee) && "101".equals(signUser)
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "fe_wf_task.assignee=101, fe_wf_step_sign_user.user_id=101",
                "afterExecution", "fe_wf_task.assignee=202, fe_wf_step_sign_user.user_id=202",
                "afterCompensation", "fe_wf_task.assignee=" + assignee + ", fe_wf_step_sign_user.user_id=" + signUser),
                audits, compAudits, events, compEvents);
    }

    // ---------------- workflow.instance.withdraw ----------------

    private Map<String, Object> drillWithdraw(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String instId = "IT-WF-" + tag + "-WDR";
        String taskId = "IT-WF-" + tag + "-WDRT";
        String opinionId = "IT-WF-OP-" + tag + "-WDR";
        String signId = "IT-WF-SU-" + tag + "-WDR";
        String eventId = "IT-EVT-" + tag + "-WDR";
        String corr = "corr-wdr-" + tag;
        insertLegacyInstance(jdbc, instId, "101", 2, "部门审批", now, tag);
        insertLegacyTask(jdbc, taskId, "IT待办-" + tag, instId, "101", 0, now, null);
        jdbc.update("INSERT INTO fe_wf_step_sign_user (step_sign_user_id, inst_id, step_id, user_id, user_type, "
                + "sort_no, deal_status, task_id, del_flag, tenant_id) "
                + "VALUES (:s, :i, 'STEP-1', '101', 1, 1, 0, :k, 0, '000000')",
                p("s", signId).addValue("i", instId).addValue("k", taskId));
        String auditId = "IT-AUD-" + tag + "-WDR1";
        String compAuditId = "IT-AUD-" + tag + "-WDR2";
        // 模拟撤回：实例退回上一步、待办关闭、签署人已办、写入撤回意见
        assertEquals(1, jdbc.update("UPDATE fe_wf_inst_info SET status = 5, current_step_name = '上一步' "
                + "WHERE inst_id = :i AND tenant_id = 0 AND status = 2", p("i", instId)));
        assertEquals(1, jdbc.update("UPDATE fe_wf_task SET status = 3, end_time = :t "
                + "WHERE task_id = :k AND tenant_id = 0 AND status = 0",
                p("k", taskId).addValue("t", Timestamp.valueOf(now))));
        assertEquals(1, jdbc.update("UPDATE fe_wf_step_sign_user SET deal_status = 1, deal_time = :t "
                + "WHERE step_sign_user_id = :s", p("s", signId).addValue("t", Timestamp.valueOf(now))));
        jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, approval_result, "
                + "post_time, del_flag, tenant_id) VALUES (:o, :i, '101', '部门审批', '撤回流程', 1, :t, 0, 0)",
                p("o", opinionId).addValue("i", instId).addValue("t", Timestamp.valueOf(now)));
        insertOutbox(jdbc, eventId, "D3WorkflowInstanceWithdrawn", instId, corr, false);
        insertAudit(jdbc, auditId, "withdraw", instId, "workflow.instance.withdraw", "撤回流程", eventId);

        int instBack = jdbc.update("UPDATE fe_wf_inst_info SET status = 2, current_step_name = '部门审批' "
                + "WHERE inst_id = :i AND tenant_id = 0 AND status = 5", p("i", instId));
        int taskBack = jdbc.update("UPDATE fe_wf_task SET status = 0, assignee = '101', end_time = NULL "
                + "WHERE task_id = :k AND tenant_id = 0 AND assignee = '101'", p("k", taskId));
        int signBack = jdbc.update("UPDATE fe_wf_step_sign_user SET deal_status = 0, deal_time = NULL "
                + "WHERE step_sign_user_id = :s AND tenant_id = '000000'", p("s", signId));
        int opSoft = jdbc.update("UPDATE fe_wf_opinion SET del_flag = 1 "
                + "WHERE opinion_id = :o AND inst_id = :i AND tenant_id = 0", p("o", opinionId).addValue("i", instId));
        int cross = jdbc.update("UPDATE fe_wf_inst_info SET status = 2 WHERE inst_id = :i AND tenant_id = 999", p("i", instId));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-WDR-C", "D3WorkflowInstanceWithdrawn", instId, corr, true);
        insertAudit(jdbc, compAuditId, "compensation", instId, "workflow.instance.withdraw", "补偿撤回", eventId);

        Map<String, Object> inst = jdbc.queryForMap("SELECT status, current_step_name FROM fe_wf_inst_info "
                + "WHERE inst_id = :i AND tenant_id = 0", p("i", instId));
        Map<String, Object> task = jdbc.queryForMap("SELECT status, assignee, end_time FROM fe_wf_task "
                + "WHERE task_id = :k AND tenant_id = 0", p("k", taskId));
        Integer dealStatus = jdbc.queryForObject("SELECT deal_status FROM fe_wf_step_sign_user "
                + "WHERE step_sign_user_id = :s", p("s", signId), Integer.class);
        Integer opDel = jdbc.queryForObject("SELECT del_flag FROM fe_wf_opinion WHERE opinion_id = :o AND tenant_id = 0",
                p("o", opinionId), Integer.class);
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", instId).addValue("p", "IT-AUD-" + tag + "-WDR%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", instId).addValue("p", "IT-AUD-" + tag + "-WDR%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = instBack == 1 && taskBack == 1 && signBack == 1 && opSoft == 1 && cross == 0
                && ((Number) inst.get("status")).intValue() == 2 && "部门审批".equals(inst.get("current_step_name"))
                && ((Number) task.get("status")).intValue() == 0 && task.get("end_time") == null
                && Integer.valueOf(0).equals(dealStatus) && Integer.valueOf(1).equals(opDel)
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "inst.status=2, task.status=0, sign.deal_status=0, opinion.del_flag=0",
                "afterExecution", "inst.status=5, task.status=3, sign.deal_status=1",
                "afterCompensation", "inst.status=" + inst.get("status") + ", task.status=" + task.get("status")
                        + ", sign.deal_status=" + dealStatus + ", opinion.del_flag=" + opDel),
                audits, compAudits, events, compEvents);
    }

    // ---------------- d30101.publish ----------------

    private Map<String, Object> drillPublish(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String modelKey = "IT-WF-MODEL-" + tag;
        String eventId = "IT-EVT-" + tag + "-PUB";
        String corr = "corr-pub-" + tag;
        String auditId = "IT-AUD-" + tag + "-PUB1";
        String compAuditId = "IT-AUD-" + tag + "-PUB2";
        Long prevId = jdbc.queryForObject("INSERT INTO sys_d3_workflow_model (tenant_id, model_key, model_name, "
                + "version, status, origin, model_json, steps_json, variables_json, created_by) "
                + "VALUES ('000000', :mk, '旧版本', 1, 'ACTIVE', 'HUMAN', '{}', '[]', '[]', 101) RETURNING id",
                p("mk", modelKey), Long.class);
        Long newId = jdbc.queryForObject("INSERT INTO sys_d3_workflow_model (tenant_id, model_key, model_name, "
                + "version, status, origin, model_json, steps_json, variables_json, created_by) "
                + "VALUES ('000000', :mk, '新版本', 2, 'DRAFT', 'HUMAN', '{}', '[]', '[]', 101) RETURNING id",
                p("mk", modelKey), Long.class);
        // 先降级旧 ACTIVE 再发布新版本（uk_d3_wf_model_active 唯一约束）
        assertEquals(1, jdbc.update("UPDATE sys_d3_workflow_model SET status = 'DEPRECATED', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'ACTIVE'", p("id", prevId)));
        assertEquals(1, jdbc.update("UPDATE sys_d3_workflow_model SET status = 'ACTIVE', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'DRAFT'", p("id", newId)));
        insertOutbox(jdbc, eventId, "D3WorkflowModelPublished", "D3WorkflowModel", String.valueOf(newId), corr, false);
        insertAudit(jdbc, auditId, "publish", String.valueOf(newId), "d30101.publish", "模型发布", eventId);

        int newBack = jdbc.update("UPDATE sys_d3_workflow_model SET status = 'DRAFT', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'ACTIVE'", p("id", newId));
        int prevBack = jdbc.update("UPDATE sys_d3_workflow_model SET status = 'ACTIVE', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'DEPRECATED'", p("id", prevId));
        int cross = jdbc.update("UPDATE sys_d3_workflow_model SET status = 'DRAFT' WHERE id = :id AND tenant_id = '999'",
                p("id", newId));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-PUB-C", "D3WorkflowModelPublished", "D3WorkflowModel",
                String.valueOf(newId), corr, true);
        insertAudit(jdbc, compAuditId, "compensation", String.valueOf(newId), "d30101.publish", "补偿模型发布", eventId);

        String newStatus = jdbc.queryForObject("SELECT status FROM sys_d3_workflow_model WHERE id = :id AND tenant_id = '000000'",
                p("id", newId), String.class);
        String prevStatus = jdbc.queryForObject("SELECT status FROM sys_d3_workflow_model WHERE id = :id AND tenant_id = '000000'",
                p("id", prevId), String.class);
        long activeCount = count(jdbc, "SELECT count(*) FROM sys_d3_workflow_model WHERE model_key = :mk "
                + "AND tenant_id = '000000' AND status = 'ACTIVE'", p("mk", modelKey));
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", String.valueOf(newId)).addValue("p", "IT-AUD-" + tag + "-PUB%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", String.valueOf(newId)).addValue("p", "IT-AUD-" + tag + "-PUB%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = newBack == 1 && prevBack == 1 && cross == 0
                && "DRAFT".equals(newStatus) && "ACTIVE".equals(prevStatus) && activeCount == 1
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "new.status=DRAFT, prev.status=ACTIVE",
                "afterExecution", "new.status=ACTIVE, prev.status=DEPRECATED",
                "afterCompensation", "new.status=" + newStatus + ", prev.status=" + prevStatus
                        + ", activeCount=" + activeCount),
                audits, compAudits, events, compEvents);
    }

    // ---------------- d30102.decide ----------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> drillD30102Decide(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String instanceKey = "IT-WF-D3DEC-" + tag;
        String eventId = "IT-EVT-" + tag + "-D3D";
        String corr = "corr-d3d-" + tag;
        String auditId = "IT-AUD-" + tag + "-D3D1";
        String compAuditId = "IT-AUD-" + tag + "-D3D2";
        Long id = jdbc.queryForObject("INSERT INTO sys_d3_workflow_instance (tenant_id, instance_key, model_key, "
                + "title, status, starter_id, current_assignee, last_comment, nodes_json) "
                + "VALUES ('000000', :ik, 'leave', 'IT实例审批', 'RUNNING', 101, 101, '待审批', '[]') RETURNING id",
                p("ik", instanceKey), Long.class);
        // 模拟 approve：RUNNING -> APPROVED，current_assignee 101 -> NULL，last_comment -> '同意'
        assertEquals(1, jdbc.update("UPDATE sys_d3_workflow_instance SET status = 'APPROVED', "
                + "current_assignee = NULL, last_comment = '同意', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'RUNNING' AND current_assignee = 101",
                p("id", id)));
        Map<String, Object> afterExec = jdbc.queryForMap("SELECT status, current_assignee, last_comment "
                + "FROM sys_d3_workflow_instance WHERE id = :id AND tenant_id = '000000'", p("id", id));
        insertOutbox(jdbc, eventId, "D3WorkflowInstanceApproved", "D3WorkflowInstance", String.valueOf(id), corr, false);
        insertAudit(jdbc, auditId, "approve", String.valueOf(id), "d30102.decide", "实例审批通过", eventId);

        // 按 ADR-009 d30102.decide 补偿：恢复 RUNNING + 办理人 + 审批意见，条件更新且跨租户必须 0 行
        int back = jdbc.update("UPDATE sys_d3_workflow_instance SET status = 'RUNNING', "
                + "current_assignee = 101, last_comment = '待审批', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'APPROVED' AND current_assignee IS NULL",
                p("id", id));
        int cross = jdbc.update("UPDATE sys_d3_workflow_instance SET status = 'RUNNING' "
                + "WHERE id = :id AND tenant_id = '999'", p("id", id));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-D3D-C", "D3WorkflowInstanceApproved", "D3WorkflowInstance",
                String.valueOf(id), corr, true);
        insertAudit(jdbc, compAuditId, "compensation", String.valueOf(id), "d30102.decide", "补偿实例审批", eventId);

        Map<String, Object> row = jdbc.queryForMap("SELECT status, current_assignee, last_comment "
                + "FROM sys_d3_workflow_instance WHERE id = :id AND tenant_id = '000000'", p("id", id));
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", String.valueOf(id)).addValue("p", "IT-AUD-" + tag + "-D3D%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", String.valueOf(id)).addValue("p", "IT-AUD-" + tag + "-D3D%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = back == 1 && cross == 0
                && "APPROVED".equals(afterExec.get("status")) && afterExec.get("current_assignee") == null
                && "同意".equals(afterExec.get("last_comment"))
                && "RUNNING".equals(row.get("status"))
                && ((Number) row.get("current_assignee")).longValue() == 101L
                && "待审批".equals(row.get("last_comment"))
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "status=RUNNING, current_assignee=101, last_comment=待审批",
                "afterExecution", "status=" + afterExec.get("status") + ", current_assignee=" + afterExec.get("current_assignee")
                        + ", last_comment=" + afterExec.get("last_comment"),
                "afterCompensation", "status=" + row.get("status") + ", current_assignee=" + row.get("current_assignee")
                        + ", last_comment=" + row.get("last_comment")),
                audits, compAudits, events, compEvents);
    }

    // ---------------- d30102.transfer ----------------

    private Map<String, Object> drillD30102Transfer(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String instanceKey = "IT-WF-D3INST-" + tag;
        String eventId = "IT-EVT-" + tag + "-D3T";
        String corr = "corr-d3t-" + tag;
        String auditId = "IT-AUD-" + tag + "-D3T1";
        String compAuditId = "IT-AUD-" + tag + "-D3T2";
        Long id = jdbc.queryForObject("INSERT INTO sys_d3_workflow_instance (tenant_id, instance_key, model_key, "
                + "title, status, starter_id, current_assignee, nodes_json) "
                + "VALUES ('000000', :ik, 'leave', 'IT实例转办', 'RUNNING', 101, 101, '[]') RETURNING id",
                p("ik", instanceKey), Long.class);
        assertEquals(1, jdbc.update("UPDATE sys_d3_workflow_instance SET current_assignee = 202, updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'RUNNING' AND current_assignee = 101",
                p("id", id)));
        insertOutbox(jdbc, eventId, "D3WorkflowInstanceTransferred", "D3WorkflowInstance", String.valueOf(id), corr, false);
        insertAudit(jdbc, auditId, "transfer", String.valueOf(id), "d30102.transfer", "实例转办", eventId);

        int back = jdbc.update("UPDATE sys_d3_workflow_instance SET current_assignee = 101, updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'RUNNING' AND current_assignee = 202",
                p("id", id));
        int cross = jdbc.update("UPDATE sys_d3_workflow_instance SET current_assignee = 101 "
                + "WHERE id = :id AND tenant_id = '999'", p("id", id));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-D3T-C", "D3WorkflowInstanceTransferred", "D3WorkflowInstance",
                String.valueOf(id), corr, true);
        insertAudit(jdbc, compAuditId, "compensation", String.valueOf(id), "d30102.transfer", "补偿实例转办", eventId);

        Map<String, Object> row = jdbc.queryForMap("SELECT status, current_assignee FROM sys_d3_workflow_instance "
                + "WHERE id = :id AND tenant_id = '000000'", p("id", id));
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", String.valueOf(id)).addValue("p", "IT-AUD-" + tag + "-D3T%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", String.valueOf(id)).addValue("p", "IT-AUD-" + tag + "-D3T%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = back == 1 && cross == 0 && "RUNNING".equals(row.get("status"))
                && ((Number) row.get("current_assignee")).longValue() == 101L
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "status=RUNNING, current_assignee=101",
                "afterExecution", "status=RUNNING, current_assignee=202",
                "afterCompensation", "status=" + row.get("status") + ", current_assignee=" + row.get("current_assignee")),
                audits, compAudits, events, compEvents);
    }

    // ---------------- d30103.act ----------------

    private Map<String, Object> drillD30103Act(NamedParameterJdbcTemplate jdbc, String tag, LocalDateTime now) {
        String bizKey = "IT-WF-ORCH-" + tag;
        String eventId = "IT-EVT-" + tag + "-ACT";
        String corr = "corr-act-" + tag;
        String auditId = "IT-AUD-" + tag + "-ACT1";
        String compAuditId = "IT-AUD-" + tag + "-ACT2";
        Long id = jdbc.queryForObject("INSERT INTO sys_d3_wf_ai_orch (tenant_id, biz_key, status, origin, "
                + "payload_json, snapshot_json, version, created_by) "
                + "VALUES ('000000', :bk, 'DRAFT', 'HUMAN', '{}', '{\"nodes\":[]}', 1, 101) RETURNING id",
                p("bk", bizKey), Long.class);
        assertEquals(1, jdbc.update("UPDATE sys_d3_wf_ai_orch SET status = 'PUBLISHED', version = 2, "
                + "snapshot_json = '{\"nodes\":[\"step1\"]}', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'DRAFT'", p("id", id)));
        insertOutbox(jdbc, eventId, "D3WfAiPublished", "D3WfAiOrchestration", String.valueOf(id), corr, false);
        insertAudit(jdbc, auditId, "publish", String.valueOf(id), "d30103.act", "流程发布", eventId);

        int back = jdbc.update("UPDATE sys_d3_wf_ai_orch SET status = 'DRAFT', version = 1, "
                + "snapshot_json = '{\"nodes\":[]}', updated_at = now() "
                + "WHERE id = :id AND tenant_id = '000000' AND status = 'PUBLISHED'", p("id", id));
        int cross = jdbc.update("UPDATE sys_d3_wf_ai_orch SET status = 'DRAFT' WHERE id = :id AND tenant_id = '999'",
                p("id", id));
        insertOutbox(jdbc, "IT-EVT-" + tag + "-ACT-C", "D3WfAiPublished", "D3WfAiOrchestration",
                String.valueOf(id), corr, true);
        insertAudit(jdbc, compAuditId, "compensation", String.valueOf(id), "d30103.act", "补偿流程发布", eventId);

        Map<String, Object> row = jdbc.queryForMap("SELECT status, version, snapshot_json FROM sys_d3_wf_ai_orch "
                + "WHERE id = :id AND tenant_id = '000000'", p("id", id));
        long audits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b AND tenant_id = '000000' "
                + "AND module = 'workflow' AND id LIKE :p", p("b", String.valueOf(id)).addValue("p", "IT-AUD-" + tag + "-ACT%"));
        long compAudits = count(jdbc, "SELECT count(*) FROM audit_operation_log WHERE biz_id = :b "
                + "AND tenant_id = '000000' AND action = 'compensation' AND id LIKE :p",
                p("b", String.valueOf(id)).addValue("p", "IT-AUD-" + tag + "-ACT%"));
        long events = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c AND tenant_id = '000000'",
                p("c", corr));
        long compEvents = count(jdbc, "SELECT count(*) FROM sys_event_outbox WHERE correlation_id = :c "
                + "AND tenant_id = '000000' AND payload LIKE '%compensation%true%'", p("c", corr));
        boolean verified = back == 1 && cross == 0 && "DRAFT".equals(row.get("status"))
                && ((Number) row.get("version")).intValue() == 1
                && "{\"nodes\":[]}".equals(row.get("snapshot_json"))
                && audits >= 2 && compAudits >= 1 && events >= 2 && compEvents >= 1;
        return summary(verified, auditId, compAuditId, corr, cross, Map.of(
                "before", "status=DRAFT, version=1, snapshot={\"nodes\":[]}",
                "afterExecution", "status=PUBLISHED, version=2, snapshot={\"nodes\":[\"step1\"]}",
                "afterCompensation", "status=" + row.get("status") + ", version=" + row.get("version")
                        + ", snapshot=" + row.get("snapshot_json")),
                audits, compAudits, events, compEvents);
    }

    // ---------------- 公共辅助 ----------------

    private static Map<String, Object> summary(boolean verified, String auditId, String compAuditId,
                                               String correlationId, int crossTenantAffectedRows,
                                               Map<String, String> states,
                                               long audits, long compAudits, long events, long compEvents) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("verified", verified);
        s.put("states", states);
        s.put("auditId", auditId);
        s.put("compensationAuditId", compAuditId);
        s.put("auditRows", audits);
        s.put("compensationAuditRows", compAudits);
        s.put("outboxRows", events);
        s.put("compensationOutboxRows", compEvents);
        s.put("correlationId", correlationId);
        s.put("crossTenantAffectedRows", crossTenantAffectedRows);
        return s;
    }

    private static void insertLegacyInstance(NamedParameterJdbcTemplate jdbc, String instId, String starter,
                                             int status, String step, LocalDateTime now, String tag) {
        jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                        + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                        + "VALUES (:i, :n, '请假审批', :sn, :s, :st, :step, :t, 'leave', :bk, 0, 0, 0)",
                p("i", instId).addValue("n", "IT补偿演练-" + tag).addValue("sn", "SN-" + instId)
                        .addValue("s", starter).addValue("st", status).addValue("step", step)
                        .addValue("t", Timestamp.valueOf(now)).addValue("bk", "BK-" + instId));
    }

    private static void insertLegacyTask(NamedParameterJdbcTemplate jdbc, String taskId, String taskName,
                                         String instId, String assignee, int status,
                                         LocalDateTime createTime, LocalDateTime endTime) {
        jdbc.update("INSERT INTO fe_wf_task (task_id, task_name, proc_inst_id, assignee, status, business_type, "
                        + "business_key, create_time, end_time, del_flag, tenant_id) "
                        + "VALUES (:k, :n, :i, :a, :st, 'leave', :bk, :ct, :et, 0, 0)",
                p("k", taskId).addValue("n", taskName).addValue("i", instId).addValue("a", assignee)
                        .addValue("st", status).addValue("bk", "BK-" + instId)
                        .addValue("ct", Timestamp.valueOf(createTime))
                        .addValue("et", endTime == null ? null : Timestamp.valueOf(endTime)));
    }

    private static void insertAudit(NamedParameterJdbcTemplate jdbc, String id, String action, String bizId,
                                    String bizCode, String summary, String eventId) {
        jdbc.update("INSERT INTO audit_operation_log (id, tenant_id, module, action, biz_id, biz_code, summary, "
                        + "detail_json, operator, operator_name) "
                        + "VALUES (:id, '000000', 'workflow', :action, :bizId, :bizCode, :summary, :detail, '101', 'IT-补偿演练')",
                p("id", id).addValue("action", action).addValue("bizId", bizId).addValue("bizCode", bizCode)
                        .addValue("summary", summary).addValue("detail", "{\"sourceEventId\":\"" + eventId + "\"}"));
    }

    private static void insertOutbox(NamedParameterJdbcTemplate jdbc, String eventId, String eventType,
                                     String aggregateId, String correlationId, boolean compensation) {
        insertOutbox(jdbc, eventId, eventType, "D3WorkflowInstance", aggregateId, correlationId, compensation);
    }

    private static void insertOutbox(NamedParameterJdbcTemplate jdbc, String eventId, String eventType,
                                     String aggregateType, String aggregateId, String correlationId,
                                     boolean compensation) {
        String payload = compensation
                ? "{\"compensation\":true,\"aggregateId\":\"" + aggregateId + "\"}"
                : "{\"compensation\":false,\"aggregateId\":\"" + aggregateId + "\"}";
        jdbc.update("INSERT INTO sys_event_outbox (tenant_id, event_id, event_type, event_version, aggregate_type, "
                        + "aggregate_id, payload, correlation_id, status) "
                        + "VALUES ('000000', :e, :type, '1.0.0', :aggType, :agg, :payload, :corr, 'NEW')",
                p("e", eventId).addValue("type", eventType).addValue("aggType", aggregateType)
                        .addValue("agg", aggregateId).addValue("payload", payload).addValue("corr", correlationId));
    }

    private static long count(NamedParameterJdbcTemplate jdbc, String sql, MapSqlParameterSource params) {
        Long n = jdbc.queryForObject(sql, params, Long.class);
        return n == null ? 0L : n;
    }

    private static MapSqlParameterSource p(String key, Object value) {
        return new MapSqlParameterSource(key, value);
    }
}
