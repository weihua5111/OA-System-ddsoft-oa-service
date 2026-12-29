package org.flowengine.workai.infrastructure.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.Approval;
import org.flowengine.workai.domain.model.ai.AiModels.AuditLog;
import org.flowengine.workai.domain.model.ai.AiModels.Conversation;
import org.flowengine.workai.domain.model.ai.AiModels.ConversationState;
import org.flowengine.workai.domain.model.ai.AiModels.FeedbackCandidate;
import org.flowengine.workai.domain.model.ai.AiModels.HotQuestion;
import org.flowengine.workai.domain.model.ai.AiModels.Message;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.model.ai.AiModels.RunStep;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import static org.flowengine.workai.infrastructure.persistence.JdbcAiModelAgentRepository.ldt;
import static org.flowengine.workai.infrastructure.persistence.JdbcAiModelAgentRepository.lng;

/** 会话/消息/运行/审批/审计 JDBC 实现；分页接口一律带 limit 上限。 */
@Repository
public class JdbcAiChatRepository implements AiChatRepository {

    private static final String CONV_COLS = "id, user_id, agent_id, agent_version_id, title, pinned, last_message_time, create_time";
    private static final String MSG_COLS = "id, conversation_id, user_id, role, content, reasoning, tool_calls, citations, "
            + "approval_id, run_id, prompt_tokens, completion_tokens, feedback, feedback_reason, attachments, create_time";
    private static final String RUN_COLS = "id, conversation_id, message_id, agent_id, agent_version_id, workflow_id, "
            + "automation_id, user_id, trigger_type, model_name, status, error_message, prompt_tokens, completion_tokens, "
            + "total_tokens, cost, duration_ms, input_text, output_text, state_json, create_time, finished_time";
    private static final String STEP_COLS = "id, run_id, seq, step_type, name, status, input_text, output_text, "
            + "duration_ms, error_message, create_time";
    private static final String APPROVAL_COLS = "id, run_id, conversation_id, message_id, user_id, dept_id, agent_id, "
            + "tool_code, tool_name, params_json, params_digest, summary, status, approver_id, approve_time, reject_reason, "
            + "result_text, error_message, expire_time, resume_json, create_time";
    private static final String AUDIT_COLS = "id, user_id, agent_id, run_id, tool_code, params_digest, result_digest, "
            + "success, duration_ms, ip, error_message, create_time";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAiChatRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ==================== 会话 ====================

    @Override
    public long insertConversation(String tenantId, Long userId, Long agentId, Long agentVersionId, String title) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_conversation (id, user_id, agent_id, agent_version_id, title, pinned, "
                        + "last_message_time, tenant_id, create_by) VALUES (:id, :uid, :aid, :vid, :title, '0', NOW(), :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("uid", userId).addValue("aid", agentId)
                        .addValue("vid", agentVersionId).addValue("title", nvl(title, "新对话")).addValue("t", tenantId));
        return id;
    }

    @Override
    public List<Conversation> listConversations(String tenantId, Long userId, int limit) {
        return jdbc.query("SELECT " + CONV_COLS + " FROM fe_ai_conversation WHERE tenant_id = :t AND user_id = :uid "
                        + "AND del_flag = '0' ORDER BY pinned DESC, last_message_time DESC LIMIT :lim",
                new MapSqlParameterSource("t", tenantId).addValue("uid", userId).addValue("lim", clamp(limit, 100)),
                this::mapConv);
    }

    @Override
    public Conversation findConversation(String tenantId, Long id) {
        List<Conversation> list = jdbc.query("SELECT " + CONV_COLS + " FROM fe_ai_conversation WHERE tenant_id = :t "
                + "AND id = :id AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapConv);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int renameConversation(String tenantId, Long id, Long userId, String title) {
        return jdbc.update("UPDATE fe_ai_conversation SET title = :title, update_by = :uid, update_time = NOW() "
                        + "WHERE tenant_id = :t AND id = :id AND user_id = :uid AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId).addValue("title", title));
    }

    @Override
    public int pinConversation(String tenantId, Long id, Long userId, boolean pinned) {
        return jdbc.update("UPDATE fe_ai_conversation SET pinned = :p, update_by = :uid, update_time = NOW() "
                        + "WHERE tenant_id = :t AND id = :id AND user_id = :uid AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId)
                        .addValue("p", pinned ? "1" : "0"));
    }

    @Override
    public int updateConversationAgent(String tenantId, Long id, Long userId, Long agentId, Long agentVersionId) {
        return jdbc.update("UPDATE fe_ai_conversation SET agent_id = :aid, agent_version_id = :vid, update_by = :uid, "
                        + "update_time = NOW() WHERE tenant_id = :t AND id = :id AND user_id = :uid AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId)
                        .addValue("aid", agentId).addValue("vid", agentVersionId));
    }

    @Override
    public int touchConversation(String tenantId, Long id, Long userId, String titleIfBlank) {
        String title = truncate(titleIfBlank, 60);
        StringBuilder sql = new StringBuilder("UPDATE fe_ai_conversation SET last_message_time = NOW() ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId);
        if (title != null) {
            sql.append(", title = CASE WHEN (title IS NULL OR title = '' OR title = '新对话') THEN :title ELSE title END ");
            params.addValue("title", title);
        }
        sql.append(", update_by = :uid, update_time = NOW() ")
                .append("WHERE tenant_id = :t AND id = :id AND user_id = :uid AND del_flag = '0'");
        return jdbc.update(sql.toString(), params);
    }

    @Override
    public int deleteConversation(String tenantId, Long id, Long userId, Long operatorId) {
        return jdbc.update("UPDATE fe_ai_conversation SET del_flag = '1', update_by = :op, update_time = NOW() "
                        + "WHERE tenant_id = :t AND id = :id AND user_id = :uid AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId).addValue("op", operatorId));
    }

    // ==================== 消息 ====================

    @Override
    public void insertMessage(String tenantId, Message m) {
        long id = m.id() == null ? AiIds.next() : m.id();
        jdbc.update("INSERT INTO fe_ai_message (id, conversation_id, user_id, role, content, reasoning, tool_calls, citations, "
                        + "approval_id, run_id, prompt_tokens, completion_tokens, attachments, tenant_id) VALUES (:id, :cid, "
                        + ":uid, :role, :content, :reasoning, :tools, :citations, :approvalId, :runId, :pt, :ct, :att, :t)",
                new MapSqlParameterSource("id", id).addValue("cid", m.conversationId()).addValue("uid", m.userId())
                        .addValue("role", m.role()).addValue("content", nvl(m.content(), ""))
                        .addValue("reasoning", m.reasoning()).addValue("tools", m.toolCalls())
                        .addValue("citations", m.citations())
                        .addValue("approvalId", m.approvalId()).addValue("runId", m.runId())
                        .addValue("pt", m.promptTokens()).addValue("ct", m.completionTokens())
                        .addValue("att", m.attachments()).addValue("t", tenantId));
    }

    @Override
    public int updateAssistantMessage(String tenantId, Long id, String content, String reasoning, String toolCalls,
                                      String citations, Long approvalId, int promptTokens, int completionTokens,
                                      Long runId) {
        return jdbc.update("UPDATE fe_ai_message SET content = :content, reasoning = :reasoning, tool_calls = :tools, "
                        + "citations = :citations, approval_id = :approvalId, run_id = :runId, prompt_tokens = :pt, "
                        + "completion_tokens = :ct WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("content", nvl(content, ""))
                        .addValue("reasoning", reasoning).addValue("tools", toolCalls).addValue("citations", citations)
                        .addValue("approvalId", approvalId).addValue("runId", runId).addValue("pt", promptTokens)
                        .addValue("ct", completionTokens));
    }

    @Override
    public int updateMessageFeedback(String tenantId, Long id, Long userId, String feedback, String reason) {
        return jdbc.update("UPDATE fe_ai_message SET feedback = :fb, feedback_reason = :reason WHERE tenant_id = :t "
                        + "AND id = :id AND user_id = :uid AND role = 'assistant'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId)
                        .addValue("fb", feedback).addValue("reason", reason));
    }

    @Override
    public Message findMessage(String tenantId, Long id) {
        List<Message> list = jdbc.query("SELECT " + MSG_COLS + " FROM fe_ai_message WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapMessage);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Message> listMessages(String tenantId, Long conversationId, int limit) {
        int lim = clamp(limit, 200);
        List<Message> list = jdbc.query("SELECT " + MSG_COLS + " FROM (SELECT " + MSG_COLS + " FROM fe_ai_message "
                        + "WHERE tenant_id = :t AND conversation_id = :cid ORDER BY id DESC LIMIT :lim) x ORDER BY id ASC",
                new MapSqlParameterSource("t", tenantId).addValue("cid", conversationId).addValue("lim", lim),
                this::mapMessage);
        return list;
    }

    @Override
    public ConversationState findConversationState(String tenantId, Long conversationId) {
        List<ConversationState> list = jdbc.query("SELECT conversation_id, variables_json, revision "
                        + "FROM fe_ai_conversation_state WHERE tenant_id = :t AND conversation_id = :cid",
                new MapSqlParameterSource("t", tenantId).addValue("cid", conversationId),
                (rs, i) -> new ConversationState(lng(rs, "conversation_id"), rs.getString("variables_json"),
                        rs.getInt("revision")));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int saveConversationState(String tenantId, Long conversationId, int expectedRevision, String variablesJson) {
        if (expectedRevision <= 0) {
            return jdbc.update("INSERT INTO fe_ai_conversation_state (conversation_id, tenant_id, variables_json, revision, "
                            + "update_time) VALUES (:cid, :t, :json, 1, NOW()) ON CONFLICT (conversation_id) DO NOTHING",
                    new MapSqlParameterSource("cid", conversationId).addValue("t", tenantId)
                            .addValue("json", nvl(variablesJson, "{}")));
        }
        return jdbc.update("UPDATE fe_ai_conversation_state SET variables_json = :json, revision = revision + 1, "
                        + "update_time = NOW() WHERE tenant_id = :t AND conversation_id = :cid AND revision = :rev",
                new MapSqlParameterSource("cid", conversationId).addValue("t", tenantId)
                        .addValue("json", nvl(variablesJson, "{}")).addValue("rev", expectedRevision));
    }

    @Override
    public Message findPreviousUserMessage(String tenantId, Long conversationId, Long beforeMessageId) {
        List<Message> list = jdbc.query("SELECT " + MSG_COLS + " FROM fe_ai_message WHERE tenant_id = :t "
                        + "AND conversation_id = :cid AND LOWER(role) = 'user' AND id < :mid ORDER BY id DESC LIMIT 1",
                new MapSqlParameterSource("t", tenantId).addValue("cid", conversationId).addValue("mid", beforeMessageId),
                this::mapMessage);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<FeedbackCandidate> listDownFeedbackCandidates(String tenantId, Long agentId, int limit) {
        int lim = clamp(limit, 200);
        StringBuilder sql = new StringBuilder("SELECT m.id AS message_id, m.conversation_id, c.agent_id, m.content AS answer, "
                + "m.feedback_reason, m.create_time, (SELECT q.content FROM fe_ai_message q WHERE q.tenant_id = m.tenant_id "
                + "AND q.conversation_id = m.conversation_id AND LOWER(q.role) = 'user' AND q.id < m.id "
                + "ORDER BY q.id DESC LIMIT 1) AS question FROM fe_ai_message m JOIN fe_ai_conversation c "
                + "ON c.id = m.conversation_id AND c.tenant_id = m.tenant_id AND c.del_flag = '0' "
                + "WHERE m.tenant_id = :t AND LOWER(m.role) = 'assistant' AND m.feedback = 'DOWN' ");
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId).addValue("lim", lim);
        if (agentId != null) {
            sql.append("AND c.agent_id = :aid ");
            p.addValue("aid", agentId);
        }
        sql.append("ORDER BY m.id DESC LIMIT :lim");
        return jdbc.query(sql.toString(), p, (rs, i) -> new FeedbackCandidate(lng(rs, "message_id"),
                lng(rs, "conversation_id"), lng(rs, "agent_id"), rs.getString("question"), rs.getString("answer"),
                rs.getString("feedback_reason"), ldt(rs, "create_time")));
    }

    // ==================== 运行 / 步骤 / 审计 ====================

    @Override
    public void insertRun(String tenantId, Run r) {
        long id = r.id() == null ? AiIds.next() : r.id();
        jdbc.update("INSERT INTO fe_ai_run (id, conversation_id, message_id, agent_id, agent_version_id, workflow_id, "
                        + "automation_id, user_id, trigger_type, model_name, status, error_message, prompt_tokens, "
                        + "completion_tokens, total_tokens, cost, duration_ms, input_text, output_text, state_json, "
                        + "tenant_id, create_time, finished_time) VALUES (:id, :cid, :mid, :aid, :vid, :wid, :autoId, :uid, "
                        + ":trigger, :model, :status, :err, :pt, :ct, :tt, :cost, :dur, :in, :out, :state, :t, :created, :finished)",
                new MapSqlParameterSource("id", id).addValue("cid", r.conversationId()).addValue("mid", r.messageId())
                        .addValue("aid", r.agentId()).addValue("vid", r.agentVersionId()).addValue("wid", r.workflowId())
                        .addValue("autoId", r.automationId()).addValue("uid", r.userId()).addValue("trigger", r.triggerType())
                        .addValue("model", r.modelName()).addValue("status", nvl(r.status(), "RUNNING"))
                        .addValue("err", r.errorMessage()).addValue("pt", r.promptTokens()).addValue("ct", r.completionTokens())
                        .addValue("tt", r.totalTokens()).addValue("cost", nvl(r.cost())).addValue("dur", r.durationMs())
                        .addValue("in", r.inputText()).addValue("out", r.outputText()).addValue("state", r.stateJson())
                        .addValue("t", tenantId).addValue("created", r.createTime() == null ? LocalDateTime.now() : r.createTime())
                        .addValue("finished", r.finishedTime()));
    }

    @Override
    public int updateRun(String tenantId, Run r) {
        return jdbc.update("UPDATE fe_ai_run SET message_id = :mid, model_name = :model, status = :status, "
                        + "error_message = :err, prompt_tokens = :pt, completion_tokens = :ct, total_tokens = :tt, "
                        + "cost = :cost, duration_ms = :dur, output_text = :out, state_json = :state, "
                        + "finished_time = :finished WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", r.id()).addValue("mid", r.messageId())
                        .addValue("model", r.modelName()).addValue("status", r.status()).addValue("err", r.errorMessage())
                        .addValue("pt", r.promptTokens()).addValue("ct", r.completionTokens()).addValue("tt", r.totalTokens())
                        .addValue("cost", nvl(r.cost())).addValue("dur", r.durationMs()).addValue("out", r.outputText())
                        .addValue("state", r.stateJson()).addValue("finished", r.finishedTime()));
    }

    @Override
    public Run findRun(String tenantId, Long id) {
        List<Run> list = jdbc.query("SELECT " + RUN_COLS + " FROM fe_ai_run WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapRun);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Run> listRuns(String tenantId, Long userId, Long agentId, Long workflowId, Long automationId,
                              String status, String triggerType, LocalDateTime from, LocalDateTime to, int offset,
                              int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId)
                .addValue("off", Math.max(0, offset)).addValue("lim", clamp(limit, 100));
        String where = runWhere(userId, agentId, workflowId, automationId, status, triggerType, from, to, params);
        return jdbc.query("SELECT " + RUN_COLS + " FROM fe_ai_run r WHERE " + where
                + " ORDER BY create_time DESC, id DESC OFFSET :off LIMIT :lim", params, this::mapRun);
    }

    @Override
    public long countRuns(String tenantId, Long userId, Long agentId, Long workflowId, Long automationId,
                          String status, String triggerType, LocalDateTime from, LocalDateTime to) {
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId);
        String where = runWhere(userId, agentId, workflowId, automationId, status, triggerType, from, to, params);
        Long n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_run r WHERE " + where, params, Long.class);
        return n == null ? 0 : n;
    }

    private String runWhere(Long userId, Long agentId, Long workflowId, Long automationId, String status,
                            String triggerType, LocalDateTime from, LocalDateTime to, MapSqlParameterSource p) {
        StringBuilder sb = new StringBuilder("r.tenant_id = :t");
        if (userId != null) {
            sb.append(" AND r.user_id = :f_uid");
            p.addValue("f_uid", userId);
        }
        if (agentId != null) {
            sb.append(" AND r.agent_id = :f_aid");
            p.addValue("f_aid", agentId);
        }
        // 20261230-chenweihua：工作流 / 自动化任务使用明细日志过滤
        if (workflowId != null) {
            sb.append(" AND r.workflow_id = :f_wfid");
            p.addValue("f_wfid", workflowId);
        }
        if (automationId != null) {
            sb.append(" AND r.automation_id = :f_auid");
            p.addValue("f_auid", automationId);
        }
        if (status != null && !status.isBlank()) {
            sb.append(" AND r.status = :f_status");
            p.addValue("f_status", status);
        }
        if (triggerType != null && !triggerType.isBlank()) {
            sb.append(" AND r.trigger_type = :f_trigger");
            p.addValue("f_trigger", triggerType);
        } else {
            // 评测执行复用 fe_ai_run 落轨迹，但属于离线质量任务，不得混入用户运行历史与活跃统计
            sb.append(" AND (r.trigger_type IS NULL OR r.trigger_type <> 'EVAL')");
        }
        if (from != null) {
            sb.append(" AND r.create_time >= :f_from");
            p.addValue("f_from", from);
        }
        if (to != null) {
            sb.append(" AND r.create_time <= :f_to");
            p.addValue("f_to", to);
        }
        return sb.toString();
    }

    @Override
    public void insertRunStep(String tenantId, RunStep s) {
        long id = s.id() == null ? AiIds.next() : s.id();
        jdbc.update("INSERT INTO fe_ai_run_step (id, run_id, seq, step_type, name, status, input_text, output_text, "
                        + "duration_ms, error_message, tenant_id) VALUES (:id, :rid, :seq, :type, :name, :status, :in, :out, "
                        + ":dur, :err, :t)",
                new MapSqlParameterSource("id", id).addValue("rid", s.runId()).addValue("seq", s.seq())
                        .addValue("type", s.stepType()).addValue("name", s.name()).addValue("status", s.status())
                        .addValue("in", truncate(s.inputText(), 8000)).addValue("out", truncate(s.outputText(), 16000))
                        .addValue("dur", s.durationMs()).addValue("err", truncate(s.errorMessage(), 900))
                        .addValue("t", tenantId));
    }

    @Override
    public List<RunStep> listRunSteps(String tenantId, Long runId) {
        return jdbc.query("SELECT " + STEP_COLS + " FROM fe_ai_run_step WHERE tenant_id = :t AND run_id = :rid "
                        + "ORDER BY seq ASC, id ASC",
                new MapSqlParameterSource("t", tenantId).addValue("rid", runId), this::mapStep);
    }

    @Override
    public int purgeRunsBefore(LocalDateTime cutoff) {
        MapSqlParameterSource p = new MapSqlParameterSource("cutoff", cutoff);
        jdbc.update("DELETE FROM fe_ai_run_step WHERE run_id IN (SELECT id FROM fe_ai_run WHERE create_time < :cutoff)", p);
        return jdbc.update("DELETE FROM fe_ai_run WHERE create_time < :cutoff", p);
    }

    @Override
    public void insertAudit(String tenantId, AuditLog a) {
        long id = a.id() == null ? AiIds.next() : a.id();
        jdbc.update("INSERT INTO fe_ai_audit_log (id, user_id, agent_id, run_id, tool_code, params_digest, result_digest, "
                        + "success, duration_ms, ip, error_message, tenant_id) VALUES (:id, :uid, :aid, :rid, :tool, :pd, :rd, "
                        + ":ok, :dur, :ip, :err, :t)",
                new MapSqlParameterSource("id", id).addValue("uid", a.userId()).addValue("aid", a.agentId())
                        .addValue("rid", a.runId()).addValue("tool", a.toolCode()).addValue("pd", a.paramsDigest())
                        .addValue("rd", a.resultDigest()).addValue("ok", a.success() ? "1" : "0")
                        .addValue("dur", a.durationMs()).addValue("ip", a.ip())
                        .addValue("err", truncate(a.errorMessage(), 450)).addValue("t", tenantId));
    }

    @Override
    public List<AuditLog> listAudits(String tenantId, Long userId, String toolCode, Boolean success,
                                     LocalDateTime from, LocalDateTime to, int offset, int limit) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId)
                .addValue("off", Math.max(0, offset)).addValue("lim", clamp(limit, 100));
        String where = auditWhere(userId, toolCode, success, from, to, p);
        return jdbc.query("SELECT " + AUDIT_COLS + " FROM fe_ai_audit_log WHERE " + where
                + " ORDER BY create_time DESC, id DESC OFFSET :off LIMIT :lim", p, this::mapAudit);
    }

    @Override
    public long countAudits(String tenantId, Long userId, String toolCode, Boolean success,
                            LocalDateTime from, LocalDateTime to) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId);
        String where = auditWhere(userId, toolCode, success, from, to, p);
        Long n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_audit_log WHERE " + where, p, Long.class);
        return n == null ? 0 : n;
    }

    private String auditWhere(Long userId, String toolCode, Boolean success, LocalDateTime from, LocalDateTime to,
                              MapSqlParameterSource p) {
        StringBuilder sb = new StringBuilder("tenant_id = :t");
        if (userId != null) {
            sb.append(" AND user_id = :f_uid");
            p.addValue("f_uid", userId);
        }
        if (toolCode != null && !toolCode.isBlank()) {
            sb.append(" AND tool_code = :f_tool");
            p.addValue("f_tool", toolCode);
        }
        if (success != null) {
            sb.append(" AND success = :f_ok");
            p.addValue("f_ok", success ? "1" : "0");
        }
        if (from != null) {
            sb.append(" AND create_time >= :f_from");
            p.addValue("f_from", from);
        }
        if (to != null) {
            sb.append(" AND create_time <= :f_to");
            p.addValue("f_to", to);
        }
        return sb.toString();
    }

    // ==================== 审批 ====================

    @Override
    public void insertApproval(String tenantId, Approval a) {
        long id = a.id() == null ? AiIds.next() : a.id();
        jdbc.update("INSERT INTO fe_ai_approval (id, run_id, conversation_id, message_id, user_id, dept_id, agent_id, "
                        + "tool_code, tool_name, params_json, params_digest, summary, status, expire_time, resume_json, "
                        + "tenant_id, create_by, create_time) VALUES (:id, :rid, :cid, :mid, :uid, :did, :aid, :tool, "
                        + ":tname, :params, :digest, :summary, 'PENDING', :expire, :resume, :t, :uid, NOW())",
                new MapSqlParameterSource("id", id).addValue("rid", a.runId()).addValue("cid", a.conversationId())
                        .addValue("mid", a.messageId()).addValue("uid", a.userId()).addValue("did", a.deptId())
                        .addValue("aid", a.agentId()).addValue("tool", a.toolCode()).addValue("tname", a.toolName())
                        .addValue("params", a.paramsJson()).addValue("digest", a.paramsDigest())
                        .addValue("summary", truncate(a.summary(), 900)).addValue("expire", a.expireTime())
                        .addValue("resume", a.resumeJson()).addValue("t", tenantId));
    }

    @Override
    public Approval findApproval(String tenantId, Long id) {
        List<Approval> list = jdbc.query("SELECT " + APPROVAL_COLS + " FROM fe_ai_approval WHERE tenant_id = :t "
                + "AND id = :id AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapApproval);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Approval> listApprovals(String tenantId, Long userId, String status, String toolCode, int offset, int limit) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId)
                .addValue("off", Math.max(0, offset)).addValue("lim", clamp(limit, 100));
        String where = approvalWhere(userId, status, toolCode, p);
        return jdbc.query("SELECT " + APPROVAL_COLS + " FROM fe_ai_approval WHERE " + where
                + " ORDER BY create_time DESC, id DESC OFFSET :off LIMIT :lim", p, this::mapApproval);
    }

    @Override
    public long countApprovals(String tenantId, Long userId, String status, String toolCode) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId);
        String where = approvalWhere(userId, status, toolCode, p);
        Long n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_approval WHERE " + where, p, Long.class);
        return n == null ? 0 : n;
    }

    private String approvalWhere(Long userId, String status, String toolCode, MapSqlParameterSource p) {
        StringBuilder sb = new StringBuilder("tenant_id = :t AND del_flag = '0'");
        if (userId != null) {
            sb.append(" AND user_id = :f_uid");
            p.addValue("f_uid", userId);
        }
        if (status != null && !status.isBlank()) {
            sb.append(" AND status = :f_status");
            p.addValue("f_status", status);
        }
        if (toolCode != null && !toolCode.isBlank()) {
            sb.append(" AND tool_code = :f_tool");
            p.addValue("f_tool", toolCode);
        }
        return sb.toString();
    }

    @Override
    public int countPendingByUser(String tenantId, Long userId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_approval WHERE tenant_id = :t AND user_id = :uid "
                + "AND del_flag = '0' AND status = 'PENDING'",
                new MapSqlParameterSource("t", tenantId).addValue("uid", userId), Integer.class);
        return n == null ? 0 : n;
    }

    /** 提交人是我，或审批人等于我，或我属于审批人列表（工作流按角色/岗位解析后的用户列表） */
    private String handlerWhere(Long userId, String status, MapSqlParameterSource p) {
        StringBuilder sb = new StringBuilder("tenant_id = :t AND del_flag = '0' AND (user_id = :h_uid "
                + "OR approver_id = :h_uid OR (params_json LIKE '{%' AND ("
                + "EXISTS (SELECT 1 FROM jsonb_array_elements_text(CASE WHEN jsonb_typeof(params_json::jsonb -> 'approverUserIds') = 'array' "
                + "THEN params_json::jsonb -> 'approverUserIds' ELSE '[]'::jsonb END) e WHERE e = :h_uid_str) OR "
                + "EXISTS (SELECT 1 FROM jsonb_array_elements_text(CASE WHEN jsonb_typeof(params_json::jsonb -> 'approverUsers') = 'array' "
                + "THEN params_json::jsonb -> 'approverUsers' ELSE '[]'::jsonb END) e WHERE e = :h_uid_str))))");
        p.addValue("h_uid", userId);
        p.addValue("h_uid_str", String.valueOf(userId));
        if (status != null && !status.isBlank()) {
            sb.append(" AND status = :h_status");
            p.addValue("h_status", status);
        }
        return sb.toString();
    }

    @Override
    public List<Approval> listApprovalsForHandler(String tenantId, Long userId, String status, int offset, int limit) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId).addValue("off", Math.max(0, offset))
                .addValue("lim", clamp(limit, 100));
        String where = handlerWhere(userId, status, p);
        return jdbc.query("SELECT " + APPROVAL_COLS + " FROM fe_ai_approval WHERE " + where
                + " ORDER BY create_time DESC, id DESC OFFSET :off LIMIT :lim", p, this::mapApproval);
    }

    @Override
    public long countApprovalsForHandler(String tenantId, Long userId, String status) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId);
        String where = handlerWhere(userId, status, p);
        Long n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_approval WHERE " + where, p, Long.class);
        return n == null ? 0 : n;
    }

    @Override
    public int countPendingForHandler(String tenantId, Long userId) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId);
        String where = handlerWhere(userId, "PENDING", p);
        Integer n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_approval WHERE " + where, p, Integer.class);
        return n == null ? 0 : n;
    }

    @Override
    public long countPending(String tenantId) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_approval WHERE tenant_id = :t AND del_flag = '0' "
                + "AND status = 'PENDING'", new MapSqlParameterSource("t", tenantId), Long.class);
        return n == null ? 0 : n;
    }

    @Override
    public int markApprovalExecuting(String tenantId, Long id, Long approverId) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'EXECUTING', approver_id = :aid, approve_time = NOW(), "
                        + "update_by = :aid, update_time = NOW(), revision = revision + 1 WHERE tenant_id = :t AND id = :id "
                        + "AND del_flag = '0' AND status = 'PENDING' AND expire_time > NOW()",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("aid", approverId));
    }

    @Override
    public int finishApproval(String tenantId, Long id, String status, String resultText, String errorMessage) {
        return jdbc.update("UPDATE fe_ai_approval SET status = :status, result_text = :result, error_message = :err, "
                        + "update_time = NOW(), revision = revision + 1 WHERE tenant_id = :t AND id = :id AND status = 'EXECUTING'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("status", status)
                        .addValue("result", truncate(resultText, 16000)).addValue("err", truncate(errorMessage, 500)));
    }

    @Override
    public int rejectApproval(String tenantId, Long id, Long approverId, String reason) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'REJECTED', approver_id = :aid, approve_time = NOW(), "
                        + "reject_reason = :reason, update_by = :aid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0' AND status = 'PENDING'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("aid", approverId)
                        .addValue("reason", truncate(reason, 500)));
    }

    @Override
    public int cancelApproval(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'CANCELLED', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND user_id = :uid AND del_flag = '0' "
                        + "AND status = 'PENDING'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public int cancelApprovalByAdmin(String tenantId, Long id, Long operatorId) {
        return jdbc.update("UPDATE fe_ai_approval SET status = 'CANCELLED', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0' "
                        + "AND status = 'PENDING'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", operatorId));
    }

    @Override
    public int expireApprovals(String tenantId) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId);
        return jdbc.update("UPDATE fe_ai_approval SET status = 'EXPIRED', update_time = NOW(), revision = revision + 1 "
                + "WHERE tenant_id = :t AND del_flag = '0' AND status = 'PENDING' AND expire_time <= NOW()"
                + (tenantId == null ? "" : ""), p);
    }

    // ==================== 统计 ====================

    @Override
    public Map<String, Object> dashboardSummary(String tenantId, LocalDateTime todayStart) {
        MapSqlParameterSource p = new MapSqlParameterSource("t", tenantId).addValue("today", todayStart);
        return jdbc.queryForMap("SELECT "
                + "(SELECT count(*) FROM fe_ai_agent WHERE tenant_id = :t AND del_flag = '0') AS agent_total, "
                + "(SELECT count(*) FROM fe_ai_agent WHERE tenant_id = :t AND del_flag = '0' AND status = 'PUBLISHED') AS agent_published, "
                + "(SELECT count(*) FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :today AND (trigger_type IS NULL OR trigger_type <> 'EVAL')) AS today_runs, "
                + "(SELECT count(DISTINCT user_id) FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :today AND (trigger_type IS NULL OR trigger_type <> 'EVAL')) AS today_users, "
                + "(SELECT count(*) FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :today AND status = 'FAILED' AND (trigger_type IS NULL OR trigger_type <> 'EVAL')) AS today_failed, "
                + "(SELECT COALESCE(sum(total_tokens), 0) FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :today AND (trigger_type IS NULL OR trigger_type <> 'EVAL')) AS today_tokens, "
                + "(SELECT COALESCE(sum(cost), 0) FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :today AND (trigger_type IS NULL OR trigger_type <> 'EVAL')) AS today_cost, "
                + "(SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = :t AND create_time >= :today) AS today_tools, "
                + "(SELECT count(*) FROM fe_ai_approval WHERE tenant_id = :t AND del_flag = '0' AND status = 'PENDING') AS pending_approvals, "
                + "(SELECT count(*) FROM fe_ai_knowledge WHERE tenant_id = :t AND del_flag = '0') AS knowledge_total", p);
    }

    @Override
    public List<Map<String, Object>> runTrend(String tenantId, LocalDateTime from) {
        return jdbc.queryForList("SELECT to_char(create_time::date, 'MM-DD') AS day, count(*) AS runs, "
                + "count(DISTINCT user_id) AS users, COALESCE(sum(total_tokens), 0) AS tokens, "
                + "COALESCE(sum(cost), 0) AS cost, sum(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failed "
                + "FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :from AND (trigger_type IS NULL OR trigger_type <> 'EVAL') GROUP BY create_time::date "
                + "ORDER BY create_time::date", new MapSqlParameterSource("t", tenantId).addValue("from", from));
    }

    @Override
    public List<Map<String, Object>> usageByModel(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForList("SELECT COALESCE(model_name, '-') AS name, count(*) AS calls, "
                + "COALESCE(sum(total_tokens), 0) AS tokens, COALESCE(sum(cost), 0) AS cost, "
                + "sum(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failed FROM fe_ai_run "
                + "WHERE tenant_id = :t AND create_time >= :from AND create_time <= :to "
                + "AND (trigger_type IS NULL OR trigger_type <> 'EVAL') GROUP BY model_name "
                + "ORDER BY tokens DESC LIMIT 50", rangeParams(tenantId, from, to));
    }

    @Override
    public List<Map<String, Object>> usageByAgent(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForList("SELECT COALESCE(a.name, '已删除智能体') AS name, count(*) AS calls, "
                + "COALESCE(sum(r.total_tokens), 0) AS tokens, COALESCE(sum(r.cost), 0) AS cost, "
                + "sum(CASE WHEN r.status = 'FAILED' THEN 1 ELSE 0 END) AS failed FROM fe_ai_run r "
                + "LEFT JOIN fe_ai_agent a ON a.id = r.agent_id AND a.tenant_id = r.tenant_id "
                + "WHERE r.tenant_id = :t AND r.create_time >= :from AND r.create_time <= :to "
                + "AND (r.trigger_type IS NULL OR r.trigger_type <> 'EVAL') "
                + "GROUP BY a.name ORDER BY tokens DESC LIMIT 50", rangeParams(tenantId, from, to));
    }

    @Override
    public List<Map<String, Object>> usageByUser(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForList("SELECT COALESCE(u.nick_name, r.user_id::text, '-') AS name, r.user_id AS user_id, "
                + "count(*) AS calls, COALESCE(sum(r.total_tokens), 0) AS tokens, COALESCE(sum(r.cost), 0) AS cost "
                + "FROM fe_ai_run r LEFT JOIN sys_user u ON u.user_id = r.user_id "
                + "WHERE r.tenant_id = :t AND r.create_time >= :from AND r.create_time <= :to "
                + "AND (r.trigger_type IS NULL OR r.trigger_type <> 'EVAL') "
                + "GROUP BY u.nick_name, r.user_id ORDER BY tokens DESC LIMIT 50", rangeParams(tenantId, from, to));
    }

    @Override
    public List<Map<String, Object>> usageByDate(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForList("SELECT to_char(create_time::date, 'YYYY-MM-DD') AS date, count(*) AS calls, "
                + "COALESCE(sum(total_tokens), 0) AS tokens, COALESCE(sum(cost), 0) AS cost, "
                + "sum(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failed, "
                + "COALESCE(round(avg(duration_ms)), 0) AS avg_duration_ms FROM fe_ai_run "
                + "WHERE tenant_id = :t AND create_time >= :from AND create_time <= :to "
                + "AND (trigger_type IS NULL OR trigger_type <> 'EVAL') "
                + "GROUP BY create_time::date ORDER BY create_time::date", rangeParams(tenantId, from, to));
    }

    @Override
    public List<Map<String, Object>> usageByDept(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForList("SELECT COALESCE(d.dept_name, '未分配部门') AS name, count(*) AS calls, "
                + "COALESCE(sum(r.total_tokens), 0) AS tokens, COALESCE(sum(r.cost), 0) AS cost, "
                + "sum(CASE WHEN r.status = 'FAILED' THEN 1 ELSE 0 END) AS failed "
                + "FROM fe_ai_run r LEFT JOIN sys_user u ON u.user_id = r.user_id "
                + "LEFT JOIN sys_dept d ON d.dept_id = u.dept_id "
                + "WHERE r.tenant_id = :t AND r.create_time >= :from AND r.create_time <= :to "
                + "AND (r.trigger_type IS NULL OR r.trigger_type <> 'EVAL') "
                + "GROUP BY d.dept_name ORDER BY tokens DESC LIMIT 100", rangeParams(tenantId, from, to));
    }

    @Override
    public Map<String, Object> usageSummary(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForMap("SELECT count(*) AS calls, "
                + "COALESCE(sum(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failed_runs, "
                + "COALESCE(sum(total_tokens), 0) AS tokens, COALESCE(sum(cost), 0) AS cost, "
                + "COALESCE(round(avg(duration_ms)), 0) AS avg_duration_ms, "
                + "count(DISTINCT user_id) AS active_users, count(DISTINCT agent_id) AS active_agents "
                + "FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :from AND create_time <= :to "
                + "AND (trigger_type IS NULL OR trigger_type <> 'EVAL')",
                rangeParams(tenantId, from, to));
    }

    @Override
    public Map<String, Object> userUsageSummary(String tenantId, Long userId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForMap("SELECT count(*) AS runs, "
                + "COALESCE(sum(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failed_runs, "
                + "COALESCE(sum(total_tokens), 0) AS tokens FROM fe_ai_run "
                + "WHERE tenant_id = :t AND user_id = :uid AND create_time >= :from AND create_time <= :to "
                + "AND (trigger_type IS NULL OR trigger_type <> 'EVAL')",
                rangeParams(tenantId, from, to).addValue("uid", userId));
    }

    @Override
    public List<Map<String, Object>> usageFailureCategories(String tenantId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForList("SELECT CASE "
                + "WHEN error_message ILIKE '%timeout%' OR error_message ILIKE '%超时%' THEN '超时' "
                + "WHEN error_message ILIKE '%approval%' OR error_message ILIKE '%审批%' THEN '审批未通过' "
                + "WHEN error_message ILIKE '%rate%' OR error_message ILIKE '%限流%' OR error_message ILIKE '%429%' THEN '限流' "
                + "WHEN error_message ILIKE '%connect%' OR error_message ILIKE '%网络%' OR error_message ILIKE '%unknown host%' THEN '网络连接' "
                + "WHEN error_message ILIKE '%model%' OR error_message ILIKE '%模型%' OR error_message ILIKE '%api key%' OR error_message ILIKE '%401%' THEN '模型配置' "
                + "ELSE '其他' END AS category, count(*) AS calls, MAX(error_message) AS sample_error "
                + "FROM fe_ai_run WHERE tenant_id = :t AND create_time >= :from AND create_time <= :to "
                + "AND (trigger_type IS NULL OR trigger_type <> 'EVAL') "
                + "AND status = 'FAILED' GROUP BY 1 ORDER BY calls DESC", rangeParams(tenantId, from, to));
    }

    private MapSqlParameterSource rangeParams(String tenantId, LocalDateTime from, LocalDateTime to) {
        return new MapSqlParameterSource("t", tenantId).addValue("from", from).addValue("to", to);
    }

    @Override
    public List<HotQuestion> hotQuestions(String tenantId, LocalDateTime from, int limit) {
        return jdbc.query("SELECT input_text AS question, count(*) AS cnt, "
                        + "(array_agg(total_tokens ORDER BY create_time DESC))[1] AS tokens, "
                        + "(array_agg(duration_ms ORDER BY create_time DESC))[1] AS dur FROM fe_ai_run "
                        + "WHERE tenant_id = :t AND trigger_type = 'CHAT' AND input_text IS NOT NULL AND input_text <> '' "
                        + "AND create_time >= :from GROUP BY input_text ORDER BY cnt DESC, max(create_time) DESC LIMIT :lim",
                new MapSqlParameterSource("t", tenantId).addValue("from", from).addValue("lim", clamp(limit, 50)),
                (rs, i) -> new HotQuestion(rs.getString("question"), rs.getLong("cnt"), rs.getInt("tokens"), rs.getInt("dur")));
    }

    @Override
    public List<Map<String, Object>> evolutionRuns(String tenantId, LocalDateTime from, int limit) {
        return jdbc.query("SELECT input_text, status, total_tokens, duration_ms, error_message, agent_id "
                        + "FROM fe_ai_run WHERE tenant_id = :t AND trigger_type = 'CHAT' "
                        + "AND input_text IS NOT NULL AND input_text <> '' AND create_time >= :from "
                        + "ORDER BY create_time DESC LIMIT :lim",
                new MapSqlParameterSource("t", tenantId).addValue("from", from).addValue("lim", clamp(limit, 5000)),
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("question", rs.getString("input_text"));
                    m.put("status", rs.getString("status"));
                    m.put("tokens", rs.getInt("total_tokens"));
                    m.put("duration", rs.getInt("duration_ms"));
                    m.put("error", rs.getString("error_message"));
                    long agentId = rs.getLong("agent_id");
                    m.put("agentId", rs.wasNull() ? null : String.valueOf(agentId));
                    return m;
                });
    }

    // ==================== 行映射 ====================

    private Conversation mapConv(ResultSet rs, int i) throws SQLException {
        return new Conversation(lng(rs, "id"), lng(rs, "user_id"), lng(rs, "agent_id"), lng(rs, "agent_version_id"),
                rs.getString("title"), "1".equals(rs.getString("pinned")), ldt(rs, "last_message_time"),
                ldt(rs, "create_time"));
    }

    private Message mapMessage(ResultSet rs, int i) throws SQLException {
        return new Message(lng(rs, "id"), lng(rs, "conversation_id"), lng(rs, "user_id"), rs.getString("role"),
                rs.getString("content"), rs.getString("reasoning"), rs.getString("tool_calls"),
                rs.getString("citations"), lng(rs, "approval_id"), lng(rs, "run_id"), rs.getInt("prompt_tokens"),
                rs.getInt("completion_tokens"), rs.getString("feedback"), rs.getString("feedback_reason"),
                rs.getString("attachments"), ldt(rs, "create_time"));
    }

    private Run mapRun(ResultSet rs, int i) throws SQLException {
        return new Run(lng(rs, "id"), lng(rs, "conversation_id"), lng(rs, "message_id"), lng(rs, "agent_id"),
                lng(rs, "agent_version_id"), lng(rs, "workflow_id"), lng(rs, "automation_id"), lng(rs, "user_id"),
                rs.getString("trigger_type"), rs.getString("model_name"), rs.getString("status"),
                rs.getString("error_message"), rs.getInt("prompt_tokens"), rs.getInt("completion_tokens"),
                rs.getInt("total_tokens"), rs.getBigDecimal("cost"), rs.getInt("duration_ms"),
                rs.getString("input_text"), rs.getString("output_text"), rs.getString("state_json"),
                ldt(rs, "create_time"), ldt(rs, "finished_time"));
    }

    private RunStep mapStep(ResultSet rs, int i) throws SQLException {
        return new RunStep(lng(rs, "id"), lng(rs, "run_id"), rs.getInt("seq"), rs.getString("step_type"),
                rs.getString("name"), rs.getString("status"), rs.getString("input_text"), rs.getString("output_text"),
                rs.getInt("duration_ms"), rs.getString("error_message"), ldt(rs, "create_time"));
    }

    private Approval mapApproval(ResultSet rs, int i) throws SQLException {
        return new Approval(lng(rs, "id"), lng(rs, "run_id"), lng(rs, "conversation_id"), lng(rs, "message_id"),
                lng(rs, "user_id"), lng(rs, "dept_id"), lng(rs, "agent_id"), rs.getString("tool_code"),
                rs.getString("tool_name"), rs.getString("params_json"), rs.getString("params_digest"),
                rs.getString("summary"), rs.getString("status"), lng(rs, "approver_id"), ldt(rs, "approve_time"),
                rs.getString("reject_reason"), rs.getString("result_text"), rs.getString("error_message"),
                ldt(rs, "expire_time"), rs.getString("resume_json"), ldt(rs, "create_time"));
    }

    private AuditLog mapAudit(ResultSet rs, int i) throws SQLException {
        return new AuditLog(lng(rs, "id"), lng(rs, "user_id"), lng(rs, "agent_id"), lng(rs, "run_id"),
                rs.getString("tool_code"), rs.getString("params_digest"), rs.getString("result_digest"),
                "1".equals(rs.getString("success")), rs.getInt("duration_ms"), rs.getString("ip"),
                rs.getString("error_message"), ldt(rs, "create_time"));
    }

    private static int clamp(int limit, int max) {
        if (limit <= 0) {
            return 20;
        }
        return Math.min(limit, max);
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

    /** 供应用层把 queryForMap 的下划线列名转成 camelCase（保持稳定顺序） */
    public static Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        row.forEach((k, v) -> {
            StringBuilder sb = new StringBuilder();
            boolean upper = false;
            for (char c : k.toLowerCase().toCharArray()) {
                if (c == '_') {
                    upper = true;
                } else {
                    sb.append(upper ? Character.toUpperCase(c) : c);
                    upper = false;
                }
            }
            out.put(sb.toString(), v);
        });
        return out;
    }
}

