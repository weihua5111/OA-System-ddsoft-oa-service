package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * W3 apply 处理器单测（无真实 DB）：dryRun/不具资格零写入、任务缺失 BLOCKED、
 * 幂等冲突 ALREADY_APPLIED、合格新单委派审批并更新记录。
 */
@Tag("dev")
@Tag("local")
class WorkflowAutoApproveCapabilityTest {

    private NamedParameterJdbcTemplate jdbc;
    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gateways;
    private WorkflowAutoApproveCapability handler;
    private WorkflowAutoApproveCapability.ApprovalExecutor approver;

    private final List<Map<String, Object>> taskRows = new ArrayList<>();
    private final List<Map<String, Object>> instanceRows = new ArrayList<>();
    private final List<Map<String, Object>> recordRows = new ArrayList<>();

    /**
     * approve 返回后二次核验查询 {@code SELECT status FROM fe_wf_task} 的模拟结果。
     * 默认 2=已完成（审批真实推进）；未推进用例置 0/1，查无行置 null。
     */
    private Integer postApproveStatus = 2;

    private static CapabilityContext ctx() {
        return new CapabilityContext("000000", 7L, null, false, "test", null, null, null);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        jdbc = mock(NamedParameterJdbcTemplate.class);
        gateways = mock(ObjectProvider.class);
        approver = mock(WorkflowAutoApproveCapability.ApprovalExecutor.class);
        handler = new WorkflowAutoApproveCapability(jdbc, gateways);

        taskRows.add(taskRow("T1", 0));
        instanceRows.add(instanceRow("I1"));

        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            // 审批后二次核验只读查询（仅 SELECT status）：与加载任务的宽查询区分，返回可配置状态
            if (sql.contains("SELECT status FROM fe_wf_task")) {
                return postApproveStatus == null
                        ? List.of()
                        : List.of(Map.of("status", postApproveStatus));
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
            // 策略表：无记录 → 默认策略（表存在但无行）
            return List.of();
        });
        when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            MapSqlParameterSource ps = inv.getArgument(1);
            if (sql.contains("INSERT INTO fe_wf_auto_approve_record")) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("record_id", ps.getValues().get("recordId"));
                row.put("task_id", ps.getValues().get("taskId"));
                row.put("status", WorkflowAutoApproveCapability.STATUS_PENDING);
                row.put("decision", WorkflowAutoApproveCapability.STATUS_PENDING);
                row.put("sampled", Boolean.FALSE);
                row.put("risk_level", "LOW");
                row.put("risk_score", 0d);
                row.put("policy_version", "smart-route-v1");
                recordRows.add(row);
            }
            return 1;
        });
        when(approver.approve(anyLong(), anyString(), anyString()))
                .thenReturn(Map.of("success", true));
    }

    @Test
    void dryRunWritesNothingAndReturnsDryRun() {
        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100, "dryRun", true), approver);

        assertEquals("DRY_RUN", out.get("decision"));
        assertEquals(Boolean.FALSE, out.get("applied"));
        assertEquals(Boolean.TRUE, out.get("dryRun"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
        verify(approver, never()).approve(anyLong(), anyString(), anyString());
    }

    @Test
    void ineligibleBlockedWithZeroWrite() {
        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 999999), approver);

        assertEquals("BLOCKED", out.get("decision"));
        assertEquals(Boolean.FALSE, out.get("applied"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("AMOUNT_OVER_THRESHOLD"));
        assertTrue(reasons.contains("RISK_NOT_LOW"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
        verify(approver, never()).approve(anyLong(), anyString(), anyString());
    }

    @Test
    void missingTaskBlockedWithZeroWrite() {
        taskRows.clear();
        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "GHOST", "amount", 100), approver);

        assertEquals("BLOCKED", out.get("decision"));
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("TASK_NOT_FOUND"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void completedTaskBlocked() {
        taskRows.clear();
        taskRows.add(taskRow("T1", 2));
        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100), approver);

        assertEquals("BLOCKED", out.get("decision"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("TASK_NOT_PENDING"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void existingApprovedRecordReturnsAlreadyAppliedWithoutApproval() {
        recordRows.add(recordRow("R-OLD", WorkflowAutoApproveCapability.STATUS_AUTO_APPROVED));

        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100), approver);

        assertEquals("ALREADY_APPLIED", out.get("decision"));
        assertEquals(Boolean.TRUE, out.get("applied"));
        assertEquals("R-OLD", out.get("recordId"));
        verify(approver, never()).approve(anyLong(), anyString(), anyString());
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void concurrentConflictAfterInsertReadsBackAndDoesNotReapprove() {
        // 首次查询无记录；INSERT 因 ON CONFLICT 返回 0，并发事务已提交 AUTO_APPROVED
        when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("INSERT INTO fe_wf_auto_approve_record")) {
                recordRows.add(recordRow("R-CONFLICT",
                        WorkflowAutoApproveCapability.STATUS_AUTO_APPROVED));
                return 0;
            }
            return 1;
        });

        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100), approver);

        assertEquals("ALREADY_APPLIED", out.get("decision"));
        assertEquals("R-CONFLICT", out.get("recordId"));
        verify(approver, never()).approve(anyLong(), anyString(), anyString());
    }

    @Test
    void eligibleNewRecordApprovesOnceAndMarksApproved() {
        // T-01：在 approver 被调用的瞬间，线程内必须存在绑定本次记录的系统直通令牌
        final WorkflowAutoApproveCapability.SystemBypass.BypassToken[] tokenDuringApprove = new WorkflowAutoApproveCapability.SystemBypass.BypassToken[1];
        doAnswer(inv -> {
            tokenDuringApprove[0] = WorkflowAutoApproveCapability.SystemBypass.current();
            return Map.of("success", true);
        }).when(approver).approve(anyLong(), anyString(), anyString());

        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100, "reason", "小额低风险"), approver);

        assertEquals("AUTO_APPROVED", out.get("decision"));
        assertEquals(Boolean.TRUE, out.get("applied"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        String recordId = (String) out.get("recordId");
        assertNotNull(recordId);

        ArgumentCaptor<Long> uid = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> tid = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> opinion = ArgumentCaptor.forClass(String.class);
        verify(approver).approve(uid.capture(), tid.capture(), opinion.capture());
        assertEquals(WorkflowAutoApproveCapability.SYSTEM_APPROVER_UID, uid.getValue());
        assertEquals("T1", tid.getValue());
        // T-01 规定意见格式：系统自动审批：策略 <id> / 记录 <id>
        assertTrue(opinion.getValue().contains("系统自动审批：策略"));
        assertTrue(opinion.getValue().contains(" / 记录 "));
        assertTrue(opinion.getValue().contains("smart-route-v1"));
        assertTrue(opinion.getValue().contains(recordId));
        assertTrue(opinion.getValue().contains("[自动直通]"));

        // 审批调用期间令牌存在且绑定租户/任务/记录/nonce；调用结束后必须清除（不泄漏线程）
        assertNotNull(tokenDuringApprove[0], "approve 调用链内必须设置系统直通令牌");
        assertEquals(0L, tokenDuringApprove[0].tenantId());
        assertEquals("T1", tokenDuringApprove[0].taskId());
        assertEquals(recordId, tokenDuringApprove[0].recordId());
        assertNotNull(tokenDuringApprove[0].nonce());
        assertFalse(tokenDuringApprove[0].nonce().isBlank());
        assertEquals(null, WorkflowAutoApproveCapability.SystemBypass.current(),
                "apply 结束后 ThreadLocal 令牌必须清理");

        // INSERT 台账：created_by 字面量 '0' 系统标记，confirmed_by 保留 HITL 确认人 7，bypass_nonce 落库
        ArgumentCaptor<String> sqlCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<SqlParameterSource> paramsCap = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc, org.mockito.Mockito.atLeastOnce()).update(sqlCap.capture(), paramsCap.capture());
        String insertSql = null;
        MapSqlParameterSource insertParams = null;
        for (int i = 0; i < sqlCap.getAllValues().size(); i++) {
            if (sqlCap.getAllValues().get(i).contains("INSERT INTO fe_wf_auto_approve_record")) {
                insertSql = sqlCap.getAllValues().get(i);
                insertParams = (MapSqlParameterSource) paramsCap.getAllValues().get(i);
            }
        }
        assertNotNull(insertSql, "必须存在台账 INSERT");
        assertTrue(insertSql.contains("created_by"));
        assertTrue(insertSql.contains("'0'"), "系统旁路记录 created_by 必须写 0 字面量");
        assertEquals("7", insertParams.getValues().get("confirmedBy"));
        assertEquals(tokenDuringApprove[0].nonce(), insertParams.getValues().get("bypassNonce"));

        // 审批后更新记录为 AUTO_APPROVED（UPDATE 至少一次，且 SQL 含状态更新）
        verify(jdbc, org.mockito.Mockito.atLeastOnce())
                .update(org.mockito.ArgumentMatchers.contains("UPDATE fe_wf_auto_approve_record"),
                        any(SqlParameterSource.class));
    }

    @Test
    void reusedPendingRecordReissuesNonceAndApproves() {
        // 崩溃重试：已有 PENDING 记录复用，先 UPDATE 绑定新 nonce，再审批；令牌 nonce 与 UPDATE 一致
        recordRows.add(recordRow("R-PEND", WorkflowAutoApproveCapability.STATUS_PENDING));
        final String[] attachedNonce = new String[1];
        when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            MapSqlParameterSource ps = inv.getArgument(1);
            if (sql.contains("SET bypass_nonce")) {
                attachedNonce[0] = String.valueOf(ps.getValues().get("bypassNonce"));
            }
            if (sql.contains("INSERT INTO fe_wf_auto_approve_record")) {
                throw new AssertionError("PENDING 复用路径不得再次 INSERT");
            }
            return 1;
        });
        doAnswer(inv -> {
            WorkflowAutoApproveCapability.SystemBypass.BypassToken t =
                    WorkflowAutoApproveCapability.SystemBypass.current();
            assertEquals(attachedNonce[0], t.nonce(), "令牌 nonce 必须与复用记录新绑定 nonce 一致");
            return Map.of("success", true);
        }).when(approver).approve(anyLong(), anyString(), anyString());

        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100), approver);

        assertEquals("AUTO_APPROVED", out.get("decision"));
        assertEquals("R-PEND", out.get("recordId"));
        assertNotNull(attachedNonce[0]);
        verify(approver).approve(anyLong(), anyString(), anyString());
    }

    @Test
    void newRolledBackRecordedStatusBlocksReapply() {
        // T-07：统一后的新字面量同样按已回滚幂等拦截
        recordRows.add(recordRow("R-RB2",
                WorkflowAutoApproveCapability.STATUS_ROLLED_BACK_RECORDED));
        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100), approver);

        assertEquals("BLOCKED", out.get("decision"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("ALREADY_ROLLED_BACK"));
        verify(approver, never()).approve(anyLong(), anyString(), anyString());
    }

    @Test
    void approveReturnedButTaskStillPendingThrowsAndNeverMarksApproved() {
        // 复现会签假成功：approve 网关返回 success=true，但二次核验任务仍为 status=0（仅记录会签意见）
        postApproveStatus = 0;

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> handler.apply(ctx(),
                        Map.of("taskId", "T1", "amount", 100, "reason", "小额低风险"), approver));

        assertTrue(ex.getMessage().contains("[workflow.autoapprove.apply]"), ex.getMessage());
        assertTrue(ex.getMessage().contains("审批未推进任务"), ex.getMessage());
        assertTrue(ex.getMessage().contains("会签仅记录意见"), ex.getMessage());
        assertTrue(ex.getMessage().contains("T1"), ex.getMessage());
        assertTrue(ex.getMessage().contains("recordId="), ex.getMessage());

        // 审批动作确实委派过一次（网关可能假成功）
        verify(approver).approve(anyLong(), anyString(), anyString());
        // 但严禁 markApproved：不得出现 UPDATE fe_wf_auto_approve_record ... AUTO_APPROVED
        verify(jdbc, never()).update(
                org.mockito.ArgumentMatchers.contains("UPDATE fe_wf_auto_approve_record"),
                any(SqlParameterSource.class));
    }

    @Test
    void approveReturnedButTaskStatusMissingThrowsAndNeverMarksApproved() {
        // 审批后重查查不到 status（任务被删/租户不匹配）：状态未知同样 fail-closed
        postApproveStatus = null;

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> handler.apply(ctx(),
                        Map.of("taskId", "T1", "amount", 100), approver));

        assertTrue(ex.getMessage().contains("审批未推进任务"), ex.getMessage());
        verify(approver).approve(anyLong(), anyString(), anyString());
        verify(jdbc, never()).update(
                org.mockito.ArgumentMatchers.contains("UPDATE fe_wf_auto_approve_record"),
                any(SqlParameterSource.class));
    }

    @Test
    void approveReturnedButTaskStatusOnePendingAlsoRejected() {
        // 待办态口径 status IN (0,1)：status=1 同样不得标记 AUTO_APPROVED
        postApproveStatus = 1;

        assertThrows(IllegalStateException.class,
                () -> handler.apply(ctx(), Map.of("taskId", "T1", "amount", 100), approver));

        verify(jdbc, never()).update(
                org.mockito.ArgumentMatchers.contains("UPDATE fe_wf_auto_approve_record"),
                any(SqlParameterSource.class));
    }

    @Test
    void rolledBackRecordBlocksReapply() {
        recordRows.add(recordRow("R-RB", WorkflowAutoApproveCapability.STATUS_ROLLED_BACK));
        Map<String, Object> out = handler.apply(ctx(),
                Map.of("taskId", "T1", "amount", 100), approver);

        assertEquals("BLOCKED", out.get("decision"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("ALREADY_ROLLED_BACK"));
        verify(approver, never()).approve(anyLong(), anyString(), anyString());
    }

    // ==================== 测试数据构造 ====================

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

    private static Map<String, Object> recordRow(String recordId, String status) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("record_id", recordId);
        row.put("tenant_id", 0L);
        row.put("task_id", "T1");
        row.put("instance_id", "I1");
        row.put("form_key", "leave");
        row.put("status", status);
        row.put("decision", status);
        row.put("sampled", false);
        row.put("risk_level", "LOW");
        row.put("risk_score", 0d);
        row.put("policy_version", "smart-route-v1");
        row.put("create_time", java.sql.Timestamp.valueOf(java.time.LocalDateTime.now()));
        return row;
    }
}
