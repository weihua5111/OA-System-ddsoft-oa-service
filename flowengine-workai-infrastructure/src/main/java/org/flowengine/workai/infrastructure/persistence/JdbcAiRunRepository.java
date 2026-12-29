package org.flowengine.workai.infrastructure.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.flowengine.workai.domain.model.ai.AiRunModels.AgentRun;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunApproval;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunEvent;
import org.flowengine.workai.domain.port.AiRunRepository;
import org.flowengine.workai.domain.port.WaRunConfirmationPort;
import org.flowengine.workai.domain.service.AiIds;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.flowengine.workai.infrastructure.persistence.JdbcAiModelAgentRepository.lng;

/**
 * Agent Runtime 持久化 JDBC 实现：运行主记录（fe_ai_run 扩展列）、事件日志（fe_ai_run_event）、
 * Run 确认/审批（fe_ai_approval 扩展列，run_code 非空）以及服务端确认校验端口（{@link WaRunConfirmationPort}）。
 *
 * <p>所有 SQL 显式携带 tenant_id；审批状态迁移均用条件 UPDATE 做 CAS，返回受影响行数由调用方判定是否抢到。
 */
@Repository
public class JdbcAiRunRepository implements AiRunRepository, WaRunConfirmationPort {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    private static final String RUN_COLS = "id, run_code, conversation_id, message_id, agent_id, agent_version_id, "
            + "workflow_id, automation_id, user_id, trigger_type, model_name, status, error_message, error_code, "
            + "error_retryable, prompt_tokens, completion_tokens, total_tokens, cost, duration_ms, input_text, "
            + "output_text, state_json, run_mode, agent_code, client, client_request_id, context_json, plan_json, "
            + "pending_proposal_json, meta_json, summary, next_seq, create_time, finished_time";

    private static final String APPROVAL_COLS = "id, run_id, run_code, conversation_id, message_id, user_id, dept_id, "
            + "agent_id, tool_code, tool_name, params_json, params_digest, summary, status, step_id, proposal_id, "
            + "idempotency_key, risk, required_approvals, review_round, approver_ids, confirmed_by, confirmed_at, "
            + "approver_id, approve_time, reject_reason, result_text, error_message, expire_time, resume_json, "
            + "result_action_trace_id, create_time";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAiRunRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ==================== 运行主记录 ====================

    @Override
    public void insertRun(String tenantId, AgentRun run) {
        long id = run.getId() == null ? AiIds.next() : run.getId();
        run.setId(id);
        LocalDateTime created = run.getCreateTime() == null ? LocalDateTime.now() : run.getCreateTime();
        jdbc.update("INSERT INTO fe_ai_run (id, run_code, conversation_id, message_id, agent_id, agent_version_id, "
                        + "workflow_id, automation_id, user_id, trigger_type, model_name, status, error_message, error_code, "
                        + "error_retryable, prompt_tokens, completion_tokens, total_tokens, cost, duration_ms, input_text, "
                        + "output_text, state_json, run_mode, agent_code, client, client_request_id, context_json, plan_json, "
                        + "pending_proposal_json, meta_json, summary, next_seq, tenant_id, create_time, finished_time) "
                        + "VALUES (:id, :rc, :cid, :mid, :aid, :vid, :wid, :autoId, :uid, :trigger, :model, :status, "
                        + ":err, :errCode, :retryable, :pt, :ct, :tt, :cost, :dur, :in, :out, :state, :mode, :acode, "
                        + ":client, :crid, :ctx, :plan, :pending, :meta, :summary, :nextSeq, :t, :created, :finished)",
                new MapSqlParameterSource("id", id).addValue("rc", run.getRunCode())
                        .addValue("cid", run.getConversationId()).addValue("mid", run.getMessageId())
                        .addValue("aid", run.getAgentId()).addValue("vid", run.getAgentVersionId())
                        .addValue("wid", run.getWorkflowId()).addValue("autoId", run.getAutomationId())
                        .addValue("uid", run.getUserId()).addValue("trigger", nvl(run.getTriggerType(), "RUN"))
                        .addValue("model", run.getModelName()).addValue("status", nvl(run.getStatus(), "RUNNING"))
                        .addValue("err", run.getErrorMessage()).addValue("errCode", run.getErrorCode())
                        .addValue("retryable", run.isErrorRetryable() ? "1" : "0")
                        .addValue("pt", run.getPromptTokens()).addValue("ct", run.getCompletionTokens())
                        .addValue("tt", run.getTotalTokens()).addValue("cost", nvl(run.getCost()))
                        .addValue("dur", run.getDurationMs()).addValue("in", run.getInputText())
                        .addValue("out", run.getOutputText()).addValue("state", run.getStateJson())
                        .addValue("mode", run.getRunMode()).addValue("acode", run.getAgentCode())
                        .addValue("client", run.getClient()).addValue("crid", run.getClientRequestId())
                        .addValue("ctx", run.getContextJson()).addValue("plan", run.getPlanJson())
                        .addValue("pending", run.getPendingProposalJson()).addValue("meta", run.getMetaJson())
                        .addValue("summary", run.getSummary()).addValue("nextSeq", run.getNextSeq())
                        .addValue("t", tenantId).addValue("created", created).addValue("finished", run.getFinishedTime()));
    }

    @Override
    public AgentRun findRun(String tenantId, Long id) {
        List<AgentRun> list = jdbc.query("SELECT " + RUN_COLS + " FROM fe_ai_run WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapRun);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public AgentRun findRunByCode(String tenantId, String runCode) {
        if (runCode == null || runCode.isBlank()) {
            return null;
        }
        List<AgentRun> list = jdbc.query("SELECT " + RUN_COLS + " FROM fe_ai_run WHERE tenant_id = :t AND run_code = :rc",
                new MapSqlParameterSource("t", tenantId).addValue("rc", runCode), this::mapRun);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public AgentRun findRunByClientRequest(String tenantId, Long userId, String clientRequestId) {
        if (clientRequestId == null || clientRequestId.isBlank()) {
            return null;
        }
        List<AgentRun> list = jdbc.query("SELECT " + RUN_COLS + " FROM fe_ai_run WHERE tenant_id = :t "
                        + "AND user_id = :uid AND client_request_id = :crid ORDER BY id DESC LIMIT 1",
                new MapSqlParameterSource("t", tenantId).addValue("uid", userId).addValue("crid", clientRequestId),
                this::mapRun);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int updateRun(String tenantId, AgentRun run) {
        return jdbc.update("UPDATE fe_ai_run SET status = :status, error_message = :err, error_code = :errCode, "
                        + "error_retryable = :retryable, summary = :summary, output_text = :out, plan_json = :plan, "
                        + "pending_proposal_json = :pending, meta_json = :meta, next_seq = GREATEST(next_seq, :nextSeq), "
                        + "duration_ms = :dur, model_name = :model, agent_id = :aid, agent_code = :acode, "
                        + "conversation_id = :cid, finished_time = :finished, prompt_tokens = :pt, "
                        + "completion_tokens = :ct, total_tokens = :tt, cost = :cost, state_json = :state "
                        + "WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", run.getId())
                        .addValue("status", run.getStatus()).addValue("err", run.getErrorMessage())
                        .addValue("errCode", run.getErrorCode())
                        .addValue("retryable", run.isErrorRetryable() ? "1" : "0")
                        .addValue("summary", run.getSummary()).addValue("out", run.getOutputText())
                        .addValue("plan", run.getPlanJson()).addValue("pending", run.getPendingProposalJson())
                        .addValue("meta", run.getMetaJson()).addValue("nextSeq", run.getNextSeq())
                        .addValue("dur", run.getDurationMs()).addValue("model", run.getModelName())
                        .addValue("aid", run.getAgentId()).addValue("acode", run.getAgentCode())
                        .addValue("cid", run.getConversationId()).addValue("finished", run.getFinishedTime())
                        .addValue("pt", run.getPromptTokens()).addValue("ct", run.getCompletionTokens())
                        .addValue("tt", run.getTotalTokens()).addValue("cost", nvl(run.getCost()))
                        .addValue("state", run.getStateJson()));
    }

    @Override
    public BigDecimal costSince(String tenantId, String agentCode, LocalDateTime since) {
        StringBuilder sql = new StringBuilder("SELECT COALESCE(sum(cost), 0) FROM fe_ai_run "
                + "WHERE tenant_id = :t AND create_time >= :since");
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId).addValue("since", since);
        if (agentCode != null && !agentCode.isBlank()) {
            sql.append(" AND agent_code = :agent");
            p.addValue("agent", agentCode);
        }
        BigDecimal sum = jdbc.queryForObject(sql.toString(), p, BigDecimal.class);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    // ==================== 事件日志 ====================

    @Override
    public int appendEvent(String tenantId, Long runId, String eventType, String payloadJson) {
        DataIntegrityViolationException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            long id = AiIds.next();
            try {
                Integer seq = jdbc.queryForObject("INSERT INTO fe_ai_run_event (id, run_id, seq, event_type, "
                                + "payload_json, tenant_id, create_time) VALUES (:id, :rid, "
                                + "(SELECT COALESCE(MAX(seq), 0) + 1 FROM fe_ai_run_event WHERE run_id = :rid), "
                                + ":type, :payload, :t, NOW()) RETURNING seq",
                        new MapSqlParameterSource("id", id).addValue("rid", runId).addValue("type", eventType)
                                .addValue("payload", payloadJson).addValue("t", tenantId),
                        Integer.class);
                int assigned = seq == null ? 0 : seq;
                jdbc.update("UPDATE fe_ai_run SET next_seq = GREATEST(next_seq, :seq) WHERE tenant_id = :t AND id = :rid",
                        new MapSqlParameterSource("seq", assigned).addValue("t", tenantId).addValue("rid", runId));
                return assigned;
            } catch (DataIntegrityViolationException e) {
                // 唯一索引 (run_id, seq) 冲突：并发追加事件，换新 id 重试 MAX(seq)+1
                last = e;
            }
        }
        throw last;
    }

    @Override
    public List<RunEvent> listEvents(String tenantId, Long runId, int afterSeq, int limit) {
        int lim = Math.max(1, Math.min(limit, 500));
        return jdbc.query("SELECT id, run_id, seq, event_type, payload_json, create_time FROM fe_ai_run_event "
                        + "WHERE tenant_id = :t AND run_id = :rid AND seq > :after ORDER BY seq ASC LIMIT :lim",
                new MapSqlParameterSource("t", tenantId).addValue("rid", runId).addValue("after", afterSeq)
                        .addValue("lim", lim),
                (rs, i) -> new RunEvent(lng(rs, "id"), lng(rs, "run_id"), rs.getInt("seq"),
                        rs.getString("event_type"), rs.getString("payload_json"), ts(rs, "create_time")));
    }

    // ==================== Run 确认 / 审批 ====================

    @Override
    public void insertRunApproval(String tenantId, RunApproval a) {
        long id = a.getId() == null ? AiIds.next() : a.getId();
        a.setId(id);
        LocalDateTime expire = a.getExpireTime() == null ? LocalDateTime.now().plusHours(24) : a.getExpireTime();
        int required = a.getRequiredApprovals() <= 0 ? 1 : a.getRequiredApprovals();
        jdbc.update("INSERT INTO fe_ai_approval (id, run_id, run_code, conversation_id, message_id, user_id, dept_id, "
                        + "agent_id, tool_code, tool_name, params_json, params_digest, summary, status, step_id, "
                        + "proposal_id, idempotency_key, risk, required_approvals, review_round, approver_ids, "
                        + "confirmed_by, confirmed_at, expire_time, resume_json, tenant_id, create_by, create_time) "
                        + "VALUES (:id, :rid, :rc, :cid, :mid, :uid, :did, :aid, :tool, :tname, :params, :digest, "
                        + ":summary, :status, :sid, :pid, :ik, :risk, :req, :round, :aids, :cby, :cat, :exp, :resume, "
                        + ":t, :cby, NOW())",
                new MapSqlParameterSource("id", id).addValue("rid", a.getRunId())
                        .addValue("rc", a.getRunCode()).addValue("cid", a.getConversationId())
                        .addValue("mid", a.getMessageId()).addValue("uid", a.getUserId())
                        .addValue("did", a.getDeptId()).addValue("aid", a.getAgentId())
                        .addValue("tool", a.getToolCode()).addValue("tname", nvl(a.getToolName(), ""))
                        .addValue("params", nvl(a.getParamsJson(), "{}"))
                        .addValue("digest", nvl(a.getParamsDigest(), ""))
                        .addValue("summary", truncate(nvl(a.getSummary(), ""), 900))
                        .addValue("status", nvl(a.getStatus(), "PENDING"))
                        .addValue("sid", a.getStepId()).addValue("pid", a.getProposalId())
                        .addValue("ik", a.getIdempotencyKey()).addValue("risk", a.getRisk())
                        .addValue("req", required).addValue("round", a.getReviewRound())
                        .addValue("aids", truncate(a.getApproverIds(), 255))
                        .addValue("cby", a.getConfirmedBy()).addValue("cat", a.getConfirmedAt())
                        .addValue("exp", expire).addValue("resume", a.getResumeJson())
                        .addValue("t", tenantId));
    }

    @Override
    public RunApproval findRunApproval(String tenantId, Long id) {
        List<RunApproval> list = jdbc.query("SELECT " + APPROVAL_COLS + " FROM fe_ai_approval WHERE tenant_id = :t "
                        + "AND id = :id AND del_flag = '0' AND run_code IS NOT NULL",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), (rs, i) -> mapRunApproval(rs));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<RunApproval> listRunApprovalsByRun(String tenantId, String runCode) {
        if (runCode == null || runCode.isBlank()) {
            return Collections.emptyList();
        }
        return jdbc.query("SELECT " + APPROVAL_COLS + " FROM fe_ai_approval WHERE tenant_id = :t "
                        + "AND run_code = :rc AND del_flag = '0' ORDER BY id ASC",
                new MapSqlParameterSource("t", tenantId).addValue("rc", runCode), (rs, i) -> mapRunApproval(rs));
    }

    @Override
    public int markRunApprovalPending(String tenantId, Long id, LocalDateTime expireTime, int requiredApprovals,
                                      String approverIds) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'PENDING', expire_time = :exp, "
                        + "required_approvals = :req, approver_ids = :aids, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0' "
                        + "AND status = 'CONFIRMED'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("exp", expireTime)
                        .addValue("req", requiredApprovals <= 0 ? 1 : requiredApprovals)
                        .addValue("aids", truncate(approverIds, 255)));
    }

    @Override
    public int claimRunApprovalExecution(String tenantId, Long id, Long executorId) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'APPROVED', approver_id = :uid, approve_time = NOW(), "
                        + "update_by = :uid, update_time = NOW(), revision = revision + 1 WHERE tenant_id = :t "
                        + "AND id = :id AND del_flag = '0' AND status = 'CONFIRMED' AND expire_time > NOW()",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", executorId));
    }

    @Override
    public int recordRunApprovalVote(String tenantId, Long id, Long approverId, int expectedRound,
                                     boolean finalApprove, String approverIdsCsv) {
        String sql = "UPDATE fe_ai_approval SET " + (finalApprove ? "status = 'APPROVED', " : "")
                + "review_round = review_round + 1, approver_ids = :csv, approver_id = :uid, approve_time = NOW(), "
                + "update_by = :uid, update_time = NOW(), revision = revision + 1 WHERE tenant_id = :t AND id = :id "
                + "AND del_flag = '0' AND status = 'PENDING' AND review_round = :round AND expire_time > NOW()";
        return jdbc.update(sql, new MapSqlParameterSource("t", tenantId).addValue("id", id)
                .addValue("uid", approverId).addValue("round", expectedRound)
                .addValue("csv", truncate(approverIdsCsv, 255)));
    }

    @Override
    public int finishRunApproval(String tenantId, Long id, String status, String resultText, String errorMessage,
                                 String traceId) {
        return jdbc.update("UPDATE fe_ai_approval SET status = :status, result_text = :res, error_message = :err, "
                        + "result_action_trace_id = :trace, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0' AND status = 'APPROVED'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("status", status)
                        .addValue("res", truncate(resultText, 16000))
                        .addValue("err", truncate(errorMessage, 500))
                        .addValue("trace", truncate(traceId, 128)));
    }

    @Override
    public int rejectRunApproval(String tenantId, Long id, Long approverId, String reason) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'REJECTED', approver_id = :uid, approve_time = NOW(), "
                        + "reject_reason = :reason, update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0' AND status = 'PENDING'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", approverId)
                        .addValue("reason", truncate(reason, 500)));
    }

    @Override
    public int cancelRunApproval(String tenantId, Long id, Long operatorId) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'CANCELLED', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0' "
                        + "AND status IN ('PENDING', 'CONFIRMED')",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", operatorId));
    }

    @Override
    public int cancelRunApprovalsByRun(String tenantId, String runCode, Long operatorId) {
        if (runCode == null || runCode.isBlank()) {
            return 0;
        }
        return jdbc.update("UPDATE fe_ai_approval SET status = 'CANCELLED', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND run_code = :rc AND del_flag = '0' "
                        + "AND status IN ('PENDING', 'CONFIRMED')",
                new MapSqlParameterSource("t", tenantId).addValue("rc", runCode).addValue("uid", operatorId));
    }

    // ==================== 服务端确认校验（WaRunConfirmationPort） ====================

    @Override
    public boolean isConfirmed(String tenantId, String runCode, String stepId, String proposalId,
                               String idempotencyKey, String actionCode, Map<String, Object> args) {
        if (isBlank(tenantId) || isBlank(runCode) || isBlank(stepId) || isBlank(proposalId)
                || isBlank(idempotencyKey) || isBlank(actionCode)) {
            return false;
        }
        // 查询异常不吞掉：让上层网关 fail-closed；仅解析失败/参数不匹配返回 false
        List<String> rows = jdbc.query("SELECT params_json FROM fe_ai_approval WHERE tenant_id = :t AND del_flag = '0' "
                        + "AND run_code = :rc AND step_id = :sid AND proposal_id = :pid AND idempotency_key = :ik "
                        + "AND tool_code = :code AND status IN ('CONFIRMED', 'APPROVED', 'EXECUTED') "
                        + "AND (status <> 'CONFIRMED' OR expire_time > NOW()) ORDER BY id DESC LIMIT 1",
                new MapSqlParameterSource("t", tenantId).addValue("rc", runCode).addValue("sid", stepId)
                        .addValue("pid", proposalId).addValue("ik", idempotencyKey).addValue("code", actionCode),
                (rs, i) -> rs.getString("params_json"));
        if (rows.isEmpty()) {
            return false;
        }
        String storedParams = rows.get(0);
        if (storedParams == null || storedParams.isBlank()) {
            return false;
        }
        try {
            Map<String, Object> stored = MAPPER.readValue(storedParams, new TypeReference<Map<String, Object>>() {
            });
            Map<String, Object> actual = args == null ? Collections.emptyMap() : args;
            return canonicalJson(stored).equals(canonicalJson(actual));
        } catch (Exception e) {
            // 参数固化内容解析失败：fail-closed
            return false;
        }
    }

    // ==================== 行映射 ====================

    private AgentRun mapRun(ResultSet rs, int i) throws SQLException {
        AgentRun r = new AgentRun();
        r.setId(lng(rs, "id"));
        r.setRunCode(rs.getString("run_code"));
        r.setConversationId(lng(rs, "conversation_id"));
        r.setMessageId(lng(rs, "message_id"));
        r.setAgentId(lng(rs, "agent_id"));
        r.setAgentVersionId(lng(rs, "agent_version_id"));
        r.setWorkflowId(lng(rs, "workflow_id"));
        r.setAutomationId(lng(rs, "automation_id"));
        r.setUserId(lng(rs, "user_id"));
        r.setTriggerType(rs.getString("trigger_type"));
        r.setModelName(rs.getString("model_name"));
        r.setStatus(rs.getString("status"));
        r.setErrorMessage(rs.getString("error_message"));
        r.setErrorCode(rs.getString("error_code"));
        r.setErrorRetryable("1".equals(rs.getString("error_retryable")));
        r.setPromptTokens(rs.getInt("prompt_tokens"));
        r.setCompletionTokens(rs.getInt("completion_tokens"));
        r.setTotalTokens(rs.getInt("total_tokens"));
        BigDecimal cost = rs.getBigDecimal("cost");
        r.setCost(cost == null ? BigDecimal.ZERO : cost);
        r.setDurationMs(rs.getInt("duration_ms"));
        r.setInputText(rs.getString("input_text"));
        r.setOutputText(rs.getString("output_text"));
        r.setStateJson(rs.getString("state_json"));
        r.setRunMode(rs.getString("run_mode"));
        r.setAgentCode(rs.getString("agent_code"));
        r.setClient(rs.getString("client"));
        r.setClientRequestId(rs.getString("client_request_id"));
        r.setContextJson(rs.getString("context_json"));
        r.setPlanJson(rs.getString("plan_json"));
        r.setPendingProposalJson(rs.getString("pending_proposal_json"));
        r.setMetaJson(rs.getString("meta_json"));
        r.setSummary(rs.getString("summary"));
        r.setNextSeq(rs.getInt("next_seq"));
        r.setCreateTime(ts(rs, "create_time"));
        r.setFinishedTime(ts(rs, "finished_time"));
        return r;
    }

    private RunApproval mapRunApproval(ResultSet rs) throws SQLException {
        RunApproval a = new RunApproval();
        a.setId(lng(rs, "id"));
        a.setRunId(lng(rs, "run_id"));
        a.setRunCode(rs.getString("run_code"));
        a.setConversationId(lng(rs, "conversation_id"));
        a.setMessageId(lng(rs, "message_id"));
        a.setUserId(lng(rs, "user_id"));
        a.setDeptId(lng(rs, "dept_id"));
        a.setAgentId(lng(rs, "agent_id"));
        a.setToolCode(rs.getString("tool_code"));
        a.setToolName(rs.getString("tool_name"));
        a.setParamsJson(rs.getString("params_json"));
        a.setParamsDigest(rs.getString("params_digest"));
        a.setSummary(rs.getString("summary"));
        a.setStatus(rs.getString("status"));
        a.setStepId(rs.getString("step_id"));
        a.setProposalId(rs.getString("proposal_id"));
        a.setIdempotencyKey(rs.getString("idempotency_key"));
        a.setRisk(rs.getString("risk"));
        a.setRequiredApprovals(rs.getInt("required_approvals"));
        a.setReviewRound(rs.getInt("review_round"));
        a.setApproverIds(rs.getString("approver_ids"));
        a.setConfirmedBy(lng(rs, "confirmed_by"));
        a.setConfirmedAt(ts(rs, "confirmed_at"));
        a.setApproverId(lng(rs, "approver_id"));
        a.setApproveTime(ts(rs, "approve_time"));
        a.setRejectReason(rs.getString("reject_reason"));
        a.setResultText(rs.getString("result_text"));
        a.setErrorMessage(rs.getString("error_message"));
        a.setExpireTime(ts(rs, "expire_time"));
        a.setResumeJson(rs.getString("resume_json"));
        a.setResultActionTraceId(rs.getString("result_action_trace_id"));
        a.setCreateTime(ts(rs, "create_time"));
        return a;
    }

    // ==================== 规范化 JSON 比较 ====================

    /** 规范化 JSON：对象 key 字典序、数组保序、数字统一 BigDecimal 去尾零（1 与 1.0 等价），输出紧凑串。 */
    private static String canonicalJson(Object value) {
        StringBuilder sb = new StringBuilder();
        writeCanonical(sb, value);
        return sb.toString();
    }

    private static void writeCanonical(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof Map<?, ?> m) {
            TreeMap<String, Object> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                sorted.put(String.valueOf(e.getKey()), e.getValue());
            }
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : sorted.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeJsonString(sb, e.getKey());
                sb.append(':');
                writeCanonical(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof List<?> list) {
            sb.append('[');
            boolean first = true;
            for (Object item : list) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeCanonical(sb, item);
            }
            sb.append(']');
        } else if (v instanceof Boolean b) {
            sb.append(b ? "true" : "false");
        } else if (v instanceof Number n) {
            BigDecimal bd;
            try {
                if (n instanceof BigDecimal d) {
                    bd = d;
                } else if (n instanceof Float || n instanceof Double) {
                    double dbl = n.doubleValue();
                    if (Double.isNaN(dbl) || Double.isInfinite(dbl)) {
                        writeJsonString(sb, String.valueOf(dbl));
                        return;
                    }
                    bd = BigDecimal.valueOf(dbl);
                } else {
                    bd = new BigDecimal(n.toString());
                }
            } catch (NumberFormatException e) {
                writeJsonString(sb, n.toString());
                return;
            }
            sb.append(bd.stripTrailingZeros().toPlainString());
        } else if (v instanceof CharSequence cs) {
            writeJsonString(sb, cs.toString());
        } else {
            writeJsonString(sb, String.valueOf(v));
        }
    }

    private static void writeJsonString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    // ==================== 辅助 ====================

    private static LocalDateTime ts(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toLocalDateTime();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String nvl(String s, String fallback) {
        return s == null ? fallback : s;
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
