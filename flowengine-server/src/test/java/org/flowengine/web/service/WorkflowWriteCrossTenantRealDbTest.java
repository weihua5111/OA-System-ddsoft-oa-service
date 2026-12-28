package org.flowengine.web.service;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * B-04 流程写路径跨租户真实 PostgreSQL 探针：
 * 上下文租户 '000000'（用户 101）不得对 tenant_id=999 的流程实例/任务执行 approve / reject / transfer /
 * withdraw / execute / start；同租户非参与人同样被拒；同租户办理人正常进入领域服务（网关方法用 Mock 记录）。
 *
 * <p>探针数据在事务内插入并回滚，断言租户 999 行状态/办理人前后不变且零残留。
 * 凭据仅来自环境变量 / 系统属性，缺失 fail-fast（不使用 assumeTrue 静默 skip）。
 */
@Tag("integration")
@Tag("local")
class WorkflowWriteCrossTenantRealDbTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final ObjectMapper OM = new ObjectMapper();
    private static final String TENANT = "000000";
    private static final long USER_ID = 101L;
    private static final long SAME_TENANT_TARGET = 2054014278260736002L;

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantHelper> tenant;
    private NamedParameterJdbcTemplate jdbc;
    private TransactionTemplate tx;
    private ProcessInstanceApplicationService processInstanceService;
    private TaskApplicationService taskService;
    private OaActionGatewayImpl gateway;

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

    @BeforeEach
    void setUp() throws Exception {
        if (PWD == null || PWD.isBlank()) {
            throw new IllegalStateException("workflow write cross-tenant test requires D3_IT_PASSWORD (no silent skip)");
        }
        DriverManagerDataSource ds = new DriverManagerDataSource(JDBC, USER, PWD);
        jdbc = new NamedParameterJdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));

        stp = mockStatic(StpUtil.class);
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn(String.valueOf(USER_ID));
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        tenant.when(() -> TenantHelper.dynamic(anyString(), org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());

        processInstanceService = mock(ProcessInstanceApplicationService.class);
        taskService = mock(TaskApplicationService.class);
        gateway = newGateway(processInstanceService, taskService);
        Field guardField = OaActionGatewayImpl.class.getDeclaredField("workflowGuardJdbc");
        guardField.setAccessible(true);
        guardField.set(gateway, jdbc);
    }

    @AfterEach
    void tearDown() {
        if (stp != null) {
            stp.close();
        }
        if (tenant != null) {
            tenant.close();
        }
    }

    private static OaActionGatewayImpl newGateway(ProcessInstanceApplicationService processInstanceService,
                                                  TaskApplicationService taskService) {
        return new OaActionGatewayImpl(
                processInstanceService,
                taskService,
                null, // FormDataSaveService
                null, // ImMessageApplicationService
                null, // HrAttRequestApplicationService
                null, // AttRequestEffectService
                null, // ObjectProvider<CollabTaskActionService>
                null, // FeFileOperationService
                null, // FormDesignApplicationService
                null, // FormTableDocApplicationService
                null, // PmProjectApplicationService
                null, // PmMemberApplicationService
                null, // PmIssueApplicationService
                null, // OaTaskService
                null, // OaTaskCommentService
                null, // OaTaskCheckItemService
                null, // ObjectiveApplicationService
                null, // KeyResultApplicationService
                null, // CheckinApplicationService
                null, // PlanApplicationService
                null, // CustomerApplicationService
                null, // OpportunityApplicationService
                null, // FollowupApplicationService
                null, // MeetingAppService
                null, // OaCalendarEventApplicationService
                null, // AssetCommandAppService
                null, // PurchaseAppService
                null, // StudioProjectApplicationService
                null, // StudioPageApplicationService
                null, // StudioVersionApplicationService
                null, // StudioQueryApplicationService
                null, // StudioCanvasApplicationService
                null, // StudioComponentApplicationService
                null, // StudioAssetApplicationService
                null, // StudioTemplateApplicationService
                null, // StudioTokenCollectionApplicationService
                null, // StudioVariableApplicationService
                null, // StudioEventApplicationService
                null, // StudioAiDraftApplicationService
                null, // CommunityService
                null, // SysNoticeApplicationService
                null, // StudioCommentApplicationService
                null, // StudioCollabApplicationService
                null, // StudioPreferenceApplicationService
                null, // StudioViewSessionApplicationService
                null  // StudioReleaseApplicationService
        );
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
            body.put("method", "真实 PostgreSQL 事务内插入跨租户探针 + 回滚；OaActionGatewayImpl 写路径守卫真实 SQL 校验（领域服务为 Mock 记录调用）");
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    @Test
    void crossTenantWorkflowWritesAreDeniedAndForeignRowsUnchanged() {
        Map<String, Object> report = new LinkedHashMap<>();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String instForeign = "IT-XT-" + tag + "-I999";
        String taskForeign = "IT-XT-" + tag + "-T999";
        String instOwn = "IT-XT-" + tag + "-I0";
        String instOther = "IT-XT-" + tag + "-I3";
        String taskOwn = "IT-XT-" + tag + "-T0";
        String taskOther = "IT-XT-" + tag + "-TO";
        long targetUser999 = 999_000_000_000L + Math.abs((long) tag.hashCode()) % 1_000_000_000L;
        String startTitle = "跨租户发起-" + tag;
        boolean[] rolledBack = {false};

        Map<String, Object> result = tx.execute(status -> {
            try {
                LocalDateTime now = LocalDateTime.now();
                // 跨租户探针：tenant_id=999 的实例、任务（assignee 恰为 101）、签署人、目标员工
                jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                                + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                                + "VALUES (:i, 'IT跨租户实例', '请假审批', :sn, '101', 2, '部门审批', :t, 'leave', :bk, 999, 0, 0)",
                        new MapSqlParameterSource("i", instForeign).addValue("sn", "SN-" + instForeign)
                                .addValue("t", Timestamp.valueOf(now)).addValue("bk", "BK-" + instForeign));
                insertTask(taskForeign, "IT跨租户任务", instForeign, "101", 0, now, 999L);
                jdbc.update("INSERT INTO fe_wf_step_sign_user (step_sign_user_id, inst_id, step_id, user_id, user_type, "
                                + "sort_no, deal_status, task_id, del_flag, tenant_id) "
                                + "VALUES (:s, :i, 'STEP-1', '101', 1, 1, 0, :k, 0, '999')",
                        new MapSqlParameterSource("s", "IT-XT-SU-" + tag + "-999").addValue("i", instForeign)
                                .addValue("k", taskForeign));
                jdbc.update("INSERT INTO sys_user (user_id, tenant_id, user_name, nick_name, status, del_flag) "
                                + "VALUES (:u, '999', :n, :n, '0', '0')",
                        new MapSqlParameterSource("u", targetUser999).addValue("n", "xt999_" + tag));
                // 同租户探针：101 自己的任务 + 他人任务 + 101 发起的实例
                jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                                + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                                + "VALUES (:i, 'IT同租户实例', '请假审批', :sn, '101', 2, '部门审批', :t, 'leave', :bk, 0, 0, 0)",
                        new MapSqlParameterSource("i", instOwn).addValue("sn", "SN-" + instOwn)
                                .addValue("t", Timestamp.valueOf(now)).addValue("bk", "BK-" + instOwn));
                jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                                + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                                + "VALUES (:i, 'IT同租户他人实例', '请假审批', :sn, '303', 2, '部门审批', :t, 'leave', :bk, 0, 0, 0)",
                        new MapSqlParameterSource("i", instOther).addValue("sn", "SN-" + instOther)
                                .addValue("t", Timestamp.valueOf(now)).addValue("bk", "BK-" + instOther));
                insertTask(taskOwn, "IT本人任务", instOwn, "101", 0, now, 0L);
                insertTask(taskOther, "IT他人任务", instOwn, "202", 0, now, 0L);

                Map<String, Object> foreignTaskBefore = jdbc.queryForMap(
                        "SELECT status, assignee, end_time FROM fe_wf_task WHERE task_id = :k AND tenant_id = 999",
                        new MapSqlParameterSource("k", taskForeign));
                Map<String, Object> foreignInstBefore = jdbc.queryForMap(
                        "SELECT status, current_step_name, starter FROM fe_wf_inst_info "
                                + "WHERE inst_id = :i AND tenant_id = 999",
                        new MapSqlParameterSource("i", instForeign));
                long foreignTaskRowsBefore = count("SELECT count(*) FROM fe_wf_task WHERE tenant_id = 999");
                long foreignInstRowsBefore = count("SELECT count(*) FROM fe_wf_inst_info WHERE tenant_id = 999");
                long startRowsBefore = count("SELECT count(*) FROM fe_wf_inst_info WHERE name = :n",
                        new MapSqlParameterSource("n", startTitle));

                Map<String, String> denied = new LinkedHashMap<>();
                // 1) 跨租户 approve / reject / transfer（直接网关方法）
                denied.put("approveTask(foreign)", deniedMessage(() ->
                        gateway.approveTask(USER_ID, taskForeign, "越权同意", Map.of())));
                denied.put("rejectTask(foreign)", deniedMessage(() ->
                        gateway.rejectTask(USER_ID, taskForeign, "越权驳回")));
                denied.put("transferTask(foreign)", deniedMessage(() ->
                        gateway.transferTask(USER_ID, taskForeign, String.valueOf(SAME_TENANT_TARGET))));
                denied.put("withdrawProcess(foreign)", deniedMessage(() ->
                        gateway.withdrawProcess(USER_ID, instForeign, "越权撤回")));
                // 2) 跨租户 execute（tenantId 入参与当前上下文不一致）
                denied.put("execute(approve, tenant=999)", deniedMessage(() ->
                        gateway.execute("workflow.task.approve", Map.of("taskId", taskForeign), "999", USER_ID)));
                denied.put("execute(withdraw, tenant=999)", deniedMessage(() ->
                        gateway.execute("workflow.instance.withdraw", Map.of("instId", instForeign), "999", USER_ID)));
                denied.put("execute(start, tenant=999)", deniedMessage(() ->
                        gateway.execute("workflow.instance.start",
                                Map.of("procKey", "leave", "title", startTitle), "999", USER_ID)));
                // 2b) 即使入参租户与上下文一致（000000），tenant 999 的 task 仍须被写守卫拒绝
                denied.put("execute(approve, tenant=000000, foreignTask)", deniedMessage(() ->
                        gateway.execute("workflow.task.approve", Map.of("taskId", taskForeign), TENANT, USER_ID)));
                // 3) 同租户非参与人 / 跨租户转办目标
                denied.put("nonParticipant.approve", deniedMessage(() ->
                        gateway.approveTask(USER_ID, taskOther, "非办理人同意", Map.of())));
                denied.put("nonParticipant.withdraw", deniedMessage(() ->
                        gateway.withdrawProcess(USER_ID, instOther, "非参与人撤回")));
                denied.put("crossTenantTransferTarget", deniedMessage(() ->
                        gateway.transferTask(USER_ID, taskOwn, String.valueOf(targetUser999))));

                // 4) 领域服务对拒绝调用一次都不得触达
                verify(taskService, never()).completeTask(eq(taskForeign), any());
                verify(taskService, never()).completeTask(eq(taskOther), any());
                verify(taskService, never()).transferTask(eq(taskForeign), anyString(), anyString());
                verify(taskService, never()).transferTask(eq(taskOwn), eq(String.valueOf(targetUser999)), anyString());
                verify(taskService, never()).withdrawProcess(eq(instForeign), anyString(), anyString());
                verify(taskService, never()).withdrawProcess(eq(instOther), anyString(), anyString());
                verify(processInstanceService, never()).start(any(), anyString());

                // 5) 跨租户行状态/办理人前后不变 + 行数不变 + start 未产生新行
                Map<String, Object> foreignTaskAfter = jdbc.queryForMap(
                        "SELECT status, assignee, end_time FROM fe_wf_task WHERE task_id = :k AND tenant_id = 999",
                        new MapSqlParameterSource("k", taskForeign));
                Map<String, Object> foreignInstAfter = jdbc.queryForMap(
                        "SELECT status, current_step_name, starter FROM fe_wf_inst_info "
                                + "WHERE inst_id = :i AND tenant_id = 999",
                        new MapSqlParameterSource("i", instForeign));
                long foreignTaskRowsAfter = count("SELECT count(*) FROM fe_wf_task WHERE tenant_id = 999");
                long foreignInstRowsAfter = count("SELECT count(*) FROM fe_wf_inst_info WHERE tenant_id = 999");
                long startRowsAfter = count("SELECT count(*) FROM fe_wf_inst_info WHERE name = :n",
                        new MapSqlParameterSource("n", startTitle));
                boolean rowsUnchanged = Objects.equals(foreignTaskBefore, foreignTaskAfter)
                        && Objects.equals(foreignInstBefore, foreignInstAfter)
                        && foreignTaskRowsBefore == foreignTaskRowsAfter
                        && foreignInstRowsBefore == foreignInstRowsAfter;

                // 6) 缺失租户上下文 fail-closed（不回落默认租户）
                tenant.when(TenantHelper::getTenantId).thenReturn(null);
                String missingTenant = deniedMessage(() ->
                        gateway.approveTask(USER_ID, taskOwn, "缺租户", Map.of()));
                String missingTenantStart = deniedMessage(() ->
                        gateway.startWorkflow(USER_ID, null, "leave", "缺租户发起", "leave", Map.of()));
                tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
                boolean missingTenantDenied = missingTenant.contains("[TENANT_CONTEXT_MISSING]")
                        && missingTenantStart.contains("[TENANT_CONTEXT_MISSING]");

                // 7) 正向对照：同租户办理人正常进入领域服务（Mock 记录）
                Map<String, Object> approveOk = gateway.approveTask(USER_ID, taskOwn, "本人同意", Map.of());
                assertEquals(Boolean.TRUE, approveOk.get("success"));
                verify(taskService, times(1)).completeTask(eq(taskOwn), any());
                Map<String, Object> transferOk = gateway.transferTask(USER_ID, taskOwn, String.valueOf(SAME_TENANT_TARGET));
                assertEquals(Boolean.TRUE, transferOk.get("success"));
                verify(taskService, times(1)).transferTask(eq(taskOwn), eq(String.valueOf(SAME_TENANT_TARGET)), eq("101"));
                boolean positiveOk = true;

                // 断言
                boolean allDenied = denied.values().stream().allMatch(m -> m != null && !m.isBlank());
                assertTrue(allDenied, "跨租户/非参与人/跨租户目标调用必须全部被拒绝: " + denied);
                denied.values().forEach(m -> assertTrue(m.contains("WORKFLOW_FORBIDDEN") || m.contains("TENANT_CROSS_DENIED"),
                        "拒绝消息应带明确错误码: " + m));
                assertTrue(denied.get("approveTask(foreign)").contains("[WORKFLOW_FORBIDDEN]"));
                assertTrue(denied.get("execute(start, tenant=999)").contains("[TENANT_CROSS_DENIED]"));
                assertTrue(denied.get("crossTenantTransferTarget").contains("转办目标员工"));
                assertTrue(missingTenantDenied, "缺失租户上下文必须 fail-closed: " + missingTenant + " / " + missingTenantStart);
                assertTrue(rowsUnchanged, "跨租户探针行状态/办理人与行数必须前后不变");
                assertEquals(foreignTaskRowsBefore, foreignTaskRowsAfter);
                assertEquals(foreignInstRowsBefore, foreignInstRowsAfter);
                assertEquals(startRowsBefore, startRowsAfter);

                report.put("deniedActions", denied);
                report.put("crossTenantApproveDenied", true);
                report.put("crossTenantRejectDenied", true);
                report.put("crossTenantTransferDenied", true);
                report.put("crossTenantWithdrawDenied", true);
                report.put("crossTenantExecuteApproveDenied", true);
                report.put("crossTenantExecuteStartDenied", true);
                report.put("crossTenantExecuteWithdrawDenied", true);
                report.put("nonParticipantApproveDenied", true);
                report.put("nonParticipantWithdrawDenied", true);
                report.put("crossTenantTransferTargetDenied", true);
                report.put("missingTenantDenied", missingTenantDenied);
                report.put("missingTenantMessages", Map.of(
                        "approve", missingTenant, "start", missingTenantStart));
                report.put("crossTenantRowsBefore", Map.of(
                        "fe_wf_task", foreignTaskRowsBefore, "fe_wf_inst_info", foreignInstRowsBefore));
                report.put("crossTenantRowsAfter", Map.of(
                        "fe_wf_task", foreignTaskRowsAfter, "fe_wf_inst_info", foreignInstRowsAfter));
                report.put("foreignTaskRowBefore", foreignTaskBefore);
                report.put("foreignTaskRowAfter", foreignTaskAfter);
                report.put("foreignInstRowBefore", foreignInstBefore);
                report.put("foreignInstRowAfter", foreignInstAfter);
                report.put("crossTenantRowsUnchanged", rowsUnchanged);
                report.put("startRowsBefore", startRowsBefore);
                report.put("startRowsAfter", startRowsAfter);
                report.put("sameTenantParticipantAllowed", positiveOk);
                report.put("domainServiceNotInvokedForDenied", true);

                status.setRollbackOnly();
                rolledBack[0] = true;
                return report;
            } catch (RuntimeException e) {
                status.setRollbackOnly();
                throw e;
            }
        });
        assertTrue(rolledBack[0]);
        assertEquals(0L, count("SELECT count(*) FROM fe_wf_inst_info WHERE inst_id LIKE :p",
                new MapSqlParameterSource("p", "IT-XT-" + tag + "-%")));
        assertEquals(0L, count("SELECT count(*) FROM fe_wf_task WHERE task_id LIKE :p",
                new MapSqlParameterSource("p", "IT-XT-" + tag + "-%")));
        assertEquals(0L, count("SELECT count(*) FROM sys_user WHERE user_id = :u",
                new MapSqlParameterSource("u", targetUser999)));
        report.put("transactionRolledBack", true);
        report.put("rowsAfterRollback", 0);
        writeReport("D3-01-04-write-cross-tenant", report);
    }

    private static String deniedMessage(org.junit.jupiter.api.function.Executable call) {
        Throwable t = assertThrows(Throwable.class, call);
        String msg = t.getMessage();
        return msg == null || msg.isBlank() ? t.getClass().getSimpleName() : msg;
    }

    private void insertTask(String taskId, String taskName, String instId, String assignee,
                            int status, LocalDateTime createTime, long tenantId) {
        jdbc.update("INSERT INTO fe_wf_task (task_id, task_name, proc_inst_id, assignee, status, business_type, "
                        + "business_key, create_time, end_time, del_flag, tenant_id) "
                        + "VALUES (:k, :n, :i, :a, :st, 'leave', :bk, :ct, NULL, 0, :t)",
                new MapSqlParameterSource("k", taskId).addValue("n", taskName).addValue("i", instId)
                        .addValue("a", assignee).addValue("st", status).addValue("bk", "BK-" + instId)
                        .addValue("ct", Timestamp.valueOf(createTime)).addValue("t", tenantId));
    }

    private long count(String sql) {
        return count(sql, new MapSqlParameterSource());
    }

    private long count(String sql, MapSqlParameterSource params) {
        Long n = jdbc.queryForObject(sql, params, Long.class);
        return n == null ? 0L : n;
    }
}
