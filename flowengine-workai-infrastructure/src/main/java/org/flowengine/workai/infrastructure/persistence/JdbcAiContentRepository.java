package org.flowengine.workai.infrastructure.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.Automation;
import org.flowengine.workai.domain.model.ai.AiModels.AutomationClaim;
import org.flowengine.workai.domain.model.ai.AiModels.EvalCase;
import org.flowengine.workai.domain.model.ai.AiModels.EvalRun;
import org.flowengine.workai.domain.model.ai.AiModels.Knowledge;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeChunk;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeDoc;
import org.flowengine.workai.domain.model.ai.AiModels.Memory;
import org.flowengine.workai.domain.model.ai.AiModels.Prompt;
import org.flowengine.workai.domain.model.ai.AiModels.PromptVersion;
import org.flowengine.workai.domain.model.ai.AiModels.Skill;
import org.flowengine.workai.domain.model.ai.AiModels.Workflow;
import org.flowengine.workai.domain.model.ai.AiModels.WorkflowVersion;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.flowengine.workai.infrastructure.persistence.JdbcAiModelAgentRepository.ldt;
import static org.flowengine.workai.infrastructure.persistence.JdbcAiModelAgentRepository.lng;

/** 知识库/提示词/工作流/自动化/技能/记忆/评测 JDBC 实现。 */
@Repository
public class JdbcAiContentRepository implements AiContentRepository {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> STR_LIST = new TypeReference<>() { };

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAiContentRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ==================== 知识库 ====================

    @Override
    public List<Knowledge> listKnowledge(String tenantId) {
        return jdbc.query("SELECT id, name, description, embedding_model_id, chunk_size, chunk_overlap, top_k, "
                        + "scope_type, scope_ids, create_time FROM fe_ai_knowledge WHERE tenant_id = :t AND del_flag = '0' "
                        + "ORDER BY id DESC", new MapSqlParameterSource("t", tenantId), this::mapKb);
    }

    @Override
    public Knowledge findKnowledge(String tenantId, Long id) {
        List<Knowledge> list = jdbc.query("SELECT id, name, description, embedding_model_id, chunk_size, chunk_overlap, "
                        + "top_k, scope_type, scope_ids, create_time FROM fe_ai_knowledge WHERE tenant_id = :t AND id = :id "
                        + "AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapKb);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Knowledge insertKnowledge(String tenantId, Long userId, Knowledge k) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_knowledge (id, name, description, embedding_model_id, chunk_size, chunk_overlap, "
                        + "top_k, scope_type, scope_ids, tenant_id, create_by) VALUES (:id, :name, :desc, :emb, :cs, :co, "
                        + ":tk, :st, :sid, :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("name", k.name()).addValue("desc", nvl(k.description(), ""))
                        .addValue("emb", k.embeddingModelId()).addValue("cs", k.chunkSize() <= 0 ? 500 : k.chunkSize())
                        .addValue("co", Math.max(0, k.chunkOverlap())).addValue("tk", k.topK() <= 0 ? 4 : k.topK())
                        .addValue("st", nvl(k.scopeType(), "ALL")).addValue("sid", k.scopeIds())
                        .addValue("t", tenantId).addValue("uid", userId));
        return new Knowledge(id, k.name(), k.description(), k.embeddingModelId(), k.chunkSize(), k.chunkOverlap(),
                k.topK(), k.scopeType(), k.scopeIds(), LocalDateTime.now());
    }

    @Override
    public int updateKnowledge(String tenantId, Long userId, Knowledge k) {
        return jdbc.update("UPDATE fe_ai_knowledge SET name = :name, description = :desc, embedding_model_id = :emb, "
                        + "chunk_size = :cs, chunk_overlap = :co, top_k = :tk, scope_type = :st, scope_ids = :sid, "
                        + "update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("name", k.name()).addValue("desc", nvl(k.description(), ""))
                        .addValue("emb", k.embeddingModelId()).addValue("cs", k.chunkSize() <= 0 ? 500 : k.chunkSize())
                        .addValue("co", Math.max(0, k.chunkOverlap())).addValue("tk", k.topK() <= 0 ? 4 : k.topK())
                        .addValue("st", nvl(k.scopeType(), "ALL")).addValue("sid", k.scopeIds())
                        .addValue("uid", userId).addValue("t", tenantId).addValue("id", k.id()));
    }

    @Override
    @Transactional
    public int deleteKnowledge(String tenantId, Long id, Long userId) {
        jdbc.update("DELETE FROM fe_ai_knowledge_chunk WHERE tenant_id = :t AND kb_id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id));
        jdbc.update("UPDATE fe_ai_knowledge_doc SET del_flag = '1', update_by = :uid, update_time = NOW() "
                + "WHERE tenant_id = :t AND kb_id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
        return jdbc.update("UPDATE fe_ai_knowledge SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public KnowledgeDoc insertDoc(String tenantId, Long userId, KnowledgeDoc d) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_knowledge_doc (id, kb_id, name, source_type, source_ref, file_name, content, "
                        + "char_count, chunk_count, status, error_message, tenant_id, create_by) VALUES (:id, :kb, :name, "
                        + ":st, :ref, :fn, :content, :cc, 0, 'PENDING', NULL, :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("kb", d.kbId()).addValue("name", d.name())
                        .addValue("st", nvl(d.sourceType(), "TEXT")).addValue("ref", d.sourceRef())
                        .addValue("fn", d.fileName()).addValue("content", d.content())
                        .addValue("cc", d.charCount()).addValue("t", tenantId).addValue("uid", userId));
        return new KnowledgeDoc(id, d.kbId(), d.name(), d.sourceType(), d.sourceRef(), d.fileName(), d.content(),
                d.charCount(), 0, "PENDING", null, LocalDateTime.now());
    }

    @Override
    public int finishDocIngest(String tenantId, Long docId, int charCount, int chunkCount, String status,
                               String errorMessage) {
        return jdbc.update("UPDATE fe_ai_knowledge_doc SET char_count = :cc, chunk_count = :cnt, status = :status, "
                        + "error_message = :err, update_time = NOW() WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", docId).addValue("cc", charCount)
                        .addValue("cnt", chunkCount).addValue("status", status)
                        .addValue("err", AiRules.truncate(errorMessage, 500)));
    }

    @Override
    @Transactional
    public int deleteDoc(String tenantId, Long docId, Long userId) {
        jdbc.update("DELETE FROM fe_ai_knowledge_chunk WHERE tenant_id = :t AND doc_id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", docId));
        return jdbc.update("UPDATE fe_ai_knowledge_doc SET del_flag = '1', update_by = :uid, update_time = NOW() "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", docId).addValue("uid", userId));
    }

    @Override
    public List<KnowledgeDoc> listDocs(String tenantId, Long kbId) {
        return jdbc.query("SELECT id, kb_id, name, source_type, source_ref, file_name, char_count, chunk_count, status, "
                        + "error_message, create_time FROM fe_ai_knowledge_doc WHERE tenant_id = :t AND kb_id = :kb "
                        + "AND del_flag = '0' ORDER BY id DESC",
                new MapSqlParameterSource("t", tenantId).addValue("kb", kbId), this::mapDoc);
    }

    @Override
    public KnowledgeDoc findDoc(String tenantId, Long id) {
        List<KnowledgeDoc> list = jdbc.query("SELECT id, kb_id, name, source_type, source_ref, file_name, content, "
                        + "char_count, chunk_count, status, error_message, create_time FROM fe_ai_knowledge_doc "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapDocWithContent);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    @Transactional
    public void insertChunks(String tenantId, List<KnowledgeChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return;
        }
        List<SqlParameterSource> batch = new ArrayList<>(chunks.size());
        for (KnowledgeChunk c : chunks) {
            batch.add(new MapSqlParameterSource("id", c.id() == null ? AiIds.next() : c.id()).addValue("kb", c.kbId())
                    .addValue("doc", c.docId()).addValue("seq", c.seq()).addValue("content", c.content())
                    .addValue("tc", c.tokenCount()).addValue("emb", c.embedding()).addValue("t", tenantId));
        }
        jdbc.batchUpdate("INSERT INTO fe_ai_knowledge_chunk (id, kb_id, doc_id, seq, content, token_count, embedding, "
                + "tenant_id) VALUES (:id, :kb, :doc, :seq, :content, :tc, :emb, :t)", batch.toArray(new SqlParameterSource[0]));
    }

    @Override
    public int deleteChunksByDoc(String tenantId, Long docId) {
        return jdbc.update("DELETE FROM fe_ai_knowledge_chunk WHERE tenant_id = :t AND doc_id = :doc",
                new MapSqlParameterSource("t", tenantId).addValue("doc", docId));
    }

    @Override
    public void updateChunkEmbeddings(String tenantId, List<KnowledgeChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return;
        }
        List<SqlParameterSource> batch = new ArrayList<>(chunks.size());
        for (KnowledgeChunk c : chunks) {
            batch.add(new MapSqlParameterSource("emb", c.embedding()).addValue("t", tenantId).addValue("id", c.id()));
        }
        jdbc.batchUpdate("UPDATE fe_ai_knowledge_chunk SET embedding = :emb WHERE tenant_id = :t AND id = :id",
                batch.toArray(new SqlParameterSource[0]));
    }

    @Override
    public List<KnowledgeChunk> listChunks(String tenantId, Long kbId, int limit) {
        return jdbc.query("SELECT id, kb_id, doc_id, seq, content, token_count, embedding FROM fe_ai_knowledge_chunk "
                        + "WHERE tenant_id = :t AND kb_id = :kb ORDER BY doc_id DESC, seq ASC LIMIT :lim",
                new MapSqlParameterSource("t", tenantId).addValue("kb", kbId).addValue("lim", Math.min(Math.max(limit, 1), 5000)),
                (rs, i) -> new KnowledgeChunk(lng(rs, "id"), lng(rs, "kb_id"), lng(rs, "doc_id"), rs.getInt("seq"),
                        rs.getString("content"), rs.getInt("token_count"), rs.getString("embedding")));
    }

    // ==================== 提示词 ====================

    @Override
    public List<Prompt> listPrompts(String tenantId) {
        return jdbc.query("SELECT id, name, category, description, content, variables, tags, current_version, update_time "
                        + "FROM fe_ai_prompt WHERE tenant_id = :t AND del_flag = '0' ORDER BY update_time DESC, id DESC",
                new MapSqlParameterSource("t", tenantId), this::mapPrompt);
    }

    @Override
    public Prompt findPrompt(String tenantId, Long id) {
        List<Prompt> list = jdbc.query("SELECT id, name, category, description, content, variables, tags, "
                        + "current_version, update_time FROM fe_ai_prompt WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapPrompt);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Prompt insertPrompt(String tenantId, Long userId, Prompt p) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_prompt (id, name, category, description, content, variables, tags, current_version, "
                        + "tenant_id, create_by) VALUES (:id, :name, :cat, :desc, :content, :vars, :tags, 0, :t, :uid)",
                promptParams(p).addValue("id", id).addValue("t", tenantId).addValue("uid", userId));
        return new Prompt(id, p.name(), p.category(), p.description(), p.content(), p.variables(), p.tags(), 0,
                LocalDateTime.now());
    }

    @Override
    public int updatePrompt(String tenantId, Long userId, Prompt p) {
        return jdbc.update("UPDATE fe_ai_prompt SET name = :name, category = :cat, description = :desc, content = :content, "
                        + "variables = :vars, tags = :tags, update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                promptParams(p).addValue("uid", userId).addValue("t", tenantId).addValue("id", p.id()));
    }

    @Override
    public int deletePrompt(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_prompt SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public List<PromptVersion> listPromptVersions(String tenantId, Long promptId) {
        return jdbc.query("SELECT id, prompt_id, version_no, content, variables, tags, change_note, create_time "
                        + "FROM fe_ai_prompt_version WHERE tenant_id = :t AND prompt_id = :pid ORDER BY version_no DESC",
                new MapSqlParameterSource("t", tenantId).addValue("pid", promptId), this::mapPromptVersion);
    }

    @Override
    public PromptVersion findPromptVersion(String tenantId, Long promptId, int versionNo) {
        List<PromptVersion> list = jdbc.query("SELECT id, prompt_id, version_no, content, variables, tags, change_note, "
                        + "create_time FROM fe_ai_prompt_version WHERE tenant_id = :t AND prompt_id = :pid AND version_no = :vno",
                new MapSqlParameterSource("t", tenantId).addValue("pid", promptId).addValue("vno", versionNo),
                this::mapPromptVersion);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int nextPromptVersionNo(String tenantId, Long promptId) {
        Integer n = jdbc.queryForObject("SELECT COALESCE(MAX(version_no), 0) + 1 FROM fe_ai_prompt_version "
                        + "WHERE tenant_id = :t AND prompt_id = :pid",
                new MapSqlParameterSource("t", tenantId).addValue("pid", promptId), Integer.class);
        return n == null ? 1 : n;
    }

    @Override
    public void insertPromptVersion(String tenantId, Long userId, PromptVersion v) {
        long id = v.id() == null ? AiIds.next() : v.id();
        jdbc.update("INSERT INTO fe_ai_prompt_version (id, prompt_id, version_no, content, variables, tags, change_note, "
                        + "tenant_id, create_by) VALUES (:id, :pid, :vno, :content, :vars, :tags, :note, :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("pid", v.promptId()).addValue("vno", v.versionNo())
                        .addValue("content", v.content()).addValue("vars", writeJson(v.variables()))
                        .addValue("tags", nvl(v.tags(), "")).addValue("note", nvl(v.changeNote(), ""))
                        .addValue("t", tenantId).addValue("uid", userId));
    }

    @Override
    public int updatePromptCurrentVersion(String tenantId, Long userId, Long promptId, int versionNo) {
        return jdbc.update("UPDATE fe_ai_prompt SET current_version = :vno, update_by = :uid, update_time = NOW() "
                        + "WHERE tenant_id = :t AND id = :pid AND del_flag = '0'",
                new MapSqlParameterSource("vno", versionNo).addValue("uid", userId).addValue("t", tenantId)
                        .addValue("pid", promptId));
    }

    private MapSqlParameterSource promptParams(Prompt p) {
        return new MapSqlParameterSource().addValue("name", p.name()).addValue("cat", nvl(p.category(), "通用"))
                .addValue("desc", nvl(p.description(), "")).addValue("content", p.content())
                .addValue("vars", writeJson(p.variables())).addValue("tags", nvl(p.tags(), ""));
    }

    // ==================== 工作流 ====================

    @Override
    public List<Workflow> listWorkflows(String tenantId) {
        return jdbc.query("SELECT id, name, description, model_id, graph_json, status, version, published_version_id, "
                        + "update_time FROM fe_ai_workflow WHERE tenant_id = :t AND del_flag = '0' ORDER BY id DESC",
                new MapSqlParameterSource("t", tenantId), this::mapWorkflow);
    }

    @Override
    public Workflow findWorkflow(String tenantId, Long id) {
        List<Workflow> list = jdbc.query("SELECT id, name, description, model_id, graph_json, status, version, "
                        + "published_version_id, update_time FROM fe_ai_workflow WHERE tenant_id = :t AND id = :id "
                        + "AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapWorkflow);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Workflow insertWorkflow(String tenantId, Long userId, Workflow w) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_workflow (id, name, description, model_id, graph_json, status, version, tenant_id, "
                        + "create_by) VALUES (:id, :name, :desc, :mid, :graph, 'DRAFT', 0, :t, :uid)",
                workflowParams(w).addValue("id", id).addValue("t", tenantId).addValue("uid", userId));
        return new Workflow(id, w.name(), w.description(), w.modelId(), w.graphJson(), "DRAFT", 0, null, LocalDateTime.now());
    }

    @Override
    public int updateWorkflow(String tenantId, Long userId, Workflow w) {
        return jdbc.update("UPDATE fe_ai_workflow SET name = :name, description = :desc, model_id = :mid, "
                        + "graph_json = :graph, update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                workflowParams(w).addValue("uid", userId).addValue("t", tenantId).addValue("id", w.id()));
    }

    @Override
    public int updateWorkflowPublished(String tenantId, Long userId, Long id, int versionNo, Long versionId) {
        return jdbc.update("UPDATE fe_ai_workflow SET status = 'PUBLISHED', version = :vno, published_version_id = :vid, "
                        + "update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("vno", versionNo)
                        .addValue("vid", versionId).addValue("uid", userId));
    }

    @Override
    public int deleteWorkflow(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_workflow SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public WorkflowVersion insertWorkflowVersion(String tenantId, Long userId, Long workflowId, int versionNo,
                                                 String graphJson, Long modelId, String publishNote) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_workflow_version (id, workflow_id, version_no, graph_json, model_id, publish_note, "
                        + "tenant_id, create_by) VALUES (:id, :wid, :vno, :graph, :mid, :note, :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("wid", workflowId).addValue("vno", versionNo)
                        .addValue("graph", graphJson).addValue("mid", modelId).addValue("note", publishNote)
                        .addValue("t", tenantId).addValue("uid", userId));
        return new WorkflowVersion(id, workflowId, versionNo, graphJson, modelId, publishNote, LocalDateTime.now());
    }

    @Override
    public List<WorkflowVersion> listWorkflowVersions(String tenantId, Long workflowId) {
        return jdbc.query("SELECT id, workflow_id, version_no, graph_json, model_id, publish_note, create_time "
                        + "FROM fe_ai_workflow_version WHERE tenant_id = :t AND workflow_id = :wid ORDER BY version_no DESC",
                new MapSqlParameterSource("t", tenantId).addValue("wid", workflowId),
                (rs, i) -> new WorkflowVersion(lng(rs, "id"), lng(rs, "workflow_id"), rs.getInt("version_no"),
                        rs.getString("graph_json"), lng(rs, "model_id"), rs.getString("publish_note"),
                        ldt(rs, "create_time")));
    }

    @Override
    public WorkflowVersion findWorkflowVersion(String tenantId, Long id) {
        List<WorkflowVersion> list = jdbc.query("SELECT id, workflow_id, version_no, graph_json, model_id, publish_note, "
                        + "create_time FROM fe_ai_workflow_version WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id),
                (rs, i) -> new WorkflowVersion(lng(rs, "id"), lng(rs, "workflow_id"), rs.getInt("version_no"),
                        rs.getString("graph_json"), lng(rs, "model_id"), rs.getString("publish_note"),
                        ldt(rs, "create_time")));
        return list.isEmpty() ? null : list.get(0);
    }

    private MapSqlParameterSource workflowParams(Workflow w) {
        return new MapSqlParameterSource().addValue("name", w.name()).addValue("desc", nvl(w.description(), ""))
                .addValue("mid", w.modelId()).addValue("graph", nvl(w.graphJson(), "{}"));
    }

    // ==================== 自动化 ====================

    @Override
    public List<Automation> listAutomations(String tenantId) {
        return jdbc.query("SELECT " + autoCols() + " FROM fe_ai_automation WHERE tenant_id = :t AND del_flag = '0' "
                + "AND archived = '0' ORDER BY id DESC", new MapSqlParameterSource("t", tenantId), this::mapAutomation);
    }

    @Override
    public List<Automation> listArchivedAutomations(String tenantId) {
        return jdbc.query("SELECT " + autoCols() + " FROM fe_ai_automation WHERE tenant_id = :t AND del_flag = '0' "
                + "AND archived = '1' ORDER BY id DESC", new MapSqlParameterSource("t", tenantId), this::mapAutomation);
    }

    @Override
    public Automation findAutomation(String tenantId, Long id) {
        List<Automation> list = jdbc.query("SELECT " + autoCols() + " FROM fe_ai_automation WHERE tenant_id = :t "
                        + "AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapAutomation);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Automation findAutomationByWebhookKey(String webhookKey) {
        List<Automation> list = jdbc.query("SELECT " + autoCols() + " FROM fe_ai_automation WHERE webhook_key = :key "
                        + "AND del_flag = '0' AND status = '0' AND archived = '0'",
                new MapSqlParameterSource("key", webhookKey), this::mapAutomation);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<AutomationClaim> claimDueAutomations(LocalDateTime now, LocalDateTime leaseUntil,
                                                     String leaseOwner, int limit) {
        // 单条 UPDATE + FOR UPDATE SKIP LOCKED 在数据库层原子抢占：
        // 多实例并发扫描时同一行只会被一个实例锁住并返回，未抢到的实例直接跳过。
        String sql = "UPDATE fe_ai_automation SET lease_owner = :owner, lease_until = :leaseUntil, "
                + "run_key = COALESCE(NULLIF(run_key, ''), "
                + "'auto:' || tenant_id || ':' || id || ':' || to_char(next_run_time, 'YYYYMMDDHH24MISSMS')), "
                + "update_time = NOW() "
                + "WHERE id IN (SELECT id FROM fe_ai_automation WHERE del_flag = '0' AND status = '0' "
                + "AND archived = '0' AND next_run_time IS NOT NULL AND next_run_time <= :now "
                + "AND (lease_until IS NULL OR lease_until <= :now) "
                + "ORDER BY next_run_time ASC LIMIT :lim FOR UPDATE SKIP LOCKED) "
                + "RETURNING " + autoCols() + ", run_key";
        return jdbc.query(sql, new MapSqlParameterSource("now", now).addValue("leaseUntil", leaseUntil)
                        .addValue("owner", leaseOwner).addValue("lim", Math.min(Math.max(limit, 1), 50)),
                (rs, i) -> new AutomationClaim(mapAutomation(rs, i), rs.getString("run_key")));
    }

    @Override
    public Automation insertAutomation(String tenantId, Long userId, Automation a) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_automation (id, name, trigger_type, cron_expr, run_at, webhook_key, target_type, "
                        + "target_id, input_text, run_as_user_id, status, next_run_time, max_retries, retry_count, "
                        + "archived, tenant_id, create_by) VALUES (:id, :name, :tt, :cron, :runAt, :hook, :targetType, "
                        + ":targetId, :input, :runAs, :status, :next, :maxRetries, 0, '0', :t, :uid)",
                autoParams(a).addValue("id", id).addValue("runAs", a.runAsUserId() == null ? userId : a.runAsUserId())
                        .addValue("status", a.enabled() ? "0" : "1").addValue("next", a.nextRunTime())
                        .addValue("maxRetries", a.maxRetries()).addValue("t", tenantId).addValue("uid", userId));
        return new Automation(id, tenantId, a.name(), a.triggerType(), a.cronExpr(), a.runAt(), a.webhookKey(),
                a.targetType(), a.targetId(), a.inputText(), a.runAsUserId() == null ? userId : a.runAsUserId(),
                a.enabled(), null, null, null, a.nextRunTime(), a.maxRetries(), 0, false, null);
    }

    @Override
    public int updateAutomation(String tenantId, Long userId, Automation a) {
        return jdbc.update("UPDATE fe_ai_automation SET name = :name, trigger_type = :tt, cron_expr = :cron, run_at = :runAt, "
                        + "webhook_key = :hook, target_type = :targetType, target_id = :targetId, input_text = :input, "
                        + "run_as_user_id = :runAs, status = :status, next_run_time = :next, max_retries = :maxRetries, "
                        + "update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0' AND archived = '0'",
                autoParams(a).addValue("runAs", a.runAsUserId()).addValue("status", a.enabled() ? "0" : "1")
                        .addValue("next", a.nextRunTime()).addValue("maxRetries", a.maxRetries())
                        .addValue("uid", userId).addValue("t", tenantId).addValue("id", a.id()));
    }

    @Override
    public int deleteAutomation(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_automation SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public int updateAutomationRun(String tenantId, Long id, String leaseOwner, boolean clearRunKey,
                                   LocalDateTime lastRunTime, String lastStatus, String lastError,
                                   LocalDateTime nextRunTime, int retryCount, LocalDateTime nextRetryTime) {
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId).addValue("id", id)
                .addValue("lrt", lastRunTime).addValue("ls", lastStatus)
                .addValue("le", AiRules.truncate(lastError, 500)).addValue("next", nextRunTime)
                .addValue("rc", Math.max(0, retryCount)).addValue("nrt", nextRetryTime);
        if (leaseOwner != null && !leaseOwner.isBlank()) {
            // 租约 CAS：只有仍持有该租约的实例才能回写，避免超时被接管后旧实例覆盖新结果
            return jdbc.update("UPDATE fe_ai_automation SET last_run_time = :lrt, last_status = :ls, "
                            + "last_error = :le, next_run_time = :next, retry_count = :rc, next_retry_time = :nrt, "
                            + "lease_owner = NULL, lease_until = NULL, "
                            + "run_key = CASE WHEN :clearKey THEN NULL ELSE run_key END, update_time = NOW() "
                            + "WHERE tenant_id = :t AND id = :id AND lease_owner = :owner",
                    params.addValue("clearKey", clearRunKey).addValue("owner", leaseOwner));
        }
        return jdbc.update("UPDATE fe_ai_automation SET last_run_time = :lrt, last_status = :ls, last_error = :le, "
                        + "next_run_time = :next, retry_count = :rc, next_retry_time = :nrt, update_time = NOW() "
                        + "WHERE tenant_id = :t AND id = :id", params);
    }

    @Override
    public int setAutomationArchived(String tenantId, Long id, Long userId, boolean archived, LocalDateTime nextRunTime) {
        return jdbc.update("UPDATE fe_ai_automation SET archived = :arch, next_run_time = :next, "
                        + "update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("arch", archived ? "1" : "0").addValue("next", nextRunTime)
                        .addValue("uid", userId).addValue("t", tenantId).addValue("id", id));
    }

    private String autoCols() {
        return "id, tenant_id, name, trigger_type, cron_expr, run_at, webhook_key, target_type, target_id, input_text, "
                + "run_as_user_id, status, last_run_time, last_status, last_error, next_run_time, max_retries, "
                + "retry_count, archived, next_retry_time";
    }

    private MapSqlParameterSource autoParams(Automation a) {
        return new MapSqlParameterSource().addValue("name", a.name()).addValue("tt", a.triggerType())
                .addValue("cron", a.cronExpr()).addValue("runAt", a.runAt()).addValue("hook", a.webhookKey())
                .addValue("targetType", a.targetType()).addValue("targetId", a.targetId())
                .addValue("input", a.inputText());
    }

    private Automation mapAutomation(ResultSet rs, int i) throws SQLException {
        return new Automation(lng(rs, "id"), rs.getString("tenant_id"), rs.getString("name"),
                rs.getString("trigger_type"), rs.getString("cron_expr"), ldt(rs, "run_at"),
                rs.getString("webhook_key"), rs.getString("target_type"), lng(rs, "target_id"),
                rs.getString("input_text"), lng(rs, "run_as_user_id"), "0".equals(rs.getString("status")),
                ldt(rs, "last_run_time"), rs.getString("last_status"), rs.getString("last_error"),
                ldt(rs, "next_run_time"), rs.getInt("max_retries"), rs.getInt("retry_count"),
                "1".equals(rs.getString("archived")), ldt(rs, "next_retry_time"));
    }

    // ==================== 技能 / 记忆 ====================

    @Override
    public List<Skill> listSkills(String tenantId) {
        return jdbc.query("SELECT id, name, description, content, version, status, source_file, review_note, update_time "
                        + "FROM fe_ai_skill WHERE tenant_id = :t AND del_flag = '0' ORDER BY id DESC",
                new MapSqlParameterSource("t", tenantId), this::mapSkill);
    }

    @Override
    public Skill findSkill(String tenantId, Long id) {
        List<Skill> list = jdbc.query("SELECT id, name, description, content, version, status, source_file, review_note, update_time "
                        + "FROM fe_ai_skill WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapSkill);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Skill insertSkill(String tenantId, Long userId, Skill s) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_skill (id, name, description, content, version, status, source_file, review_note, tenant_id, "
                        + "create_by) VALUES (:id, :name, :desc, :content, :ver, :status, :src, :note, :t, :uid)",
                skillParams(s).addValue("id", id).addValue("status", nvl(s.status(), "DRAFT"))
                        .addValue("t", tenantId).addValue("uid", userId));
        return new Skill(id, s.name(), s.description(), s.content(), s.version(), s.status(), s.sourceFile(),
                s.reviewNote(), LocalDateTime.now());
    }

    @Override
    public int updateSkill(String tenantId, Long userId, Skill s) {
        return jdbc.update("UPDATE fe_ai_skill SET name = :name, description = :desc, content = :content, version = :ver, "
                        + "status = :status, source_file = :src, review_note = :note, update_by = :uid, "
                        + "update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                skillParams(s).addValue("status", nvl(s.status(), "DRAFT")).addValue("uid", userId)
                        .addValue("t", tenantId).addValue("id", s.id()));
    }

    @Override
    public int deleteSkill(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_skill SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    private MapSqlParameterSource skillParams(Skill s) {
        return new MapSqlParameterSource().addValue("name", s.name()).addValue("desc", nvl(s.description(), ""))
                .addValue("content", s.content()).addValue("ver", nvl(s.version(), "1.0.0"))
                .addValue("src", s.sourceFile()).addValue("note", nvl(s.reviewNote(), ""));
    }

    /**
     * D1-10-01 记忆合流：个人记忆统一读写 sys_memory_entry（Memory Fabric 底座），
     * 不再写 fe_ai_memory（该表已废弃，仅保留历史数据）。
     */
    @Override
    public List<Memory> listMemories(String tenantId, Long userId, boolean onlyEnabled) {
        return jdbc.query("SELECT memory_id, subject_id, source, content, status, created_at FROM sys_memory_entry "
                        + "WHERE tenant_id = :t AND subject_id = :uid AND memory_key LIKE 'legacy:%' "
                        + "AND status <> 'DELETED' "
                        + (onlyEnabled ? "AND status = 'ACTIVE' " : "") + "ORDER BY memory_id DESC LIMIT 100",
                new MapSqlParameterSource("t", tenantId).addValue("uid", String.valueOf(userId)), this::mapMemory);
    }

    @Override
    public Memory insertMemory(String tenantId, Long userId, Memory m) {
        String category = nvl(m.category(), "PREF");
        String source = nvl(m.source(), "MANUAL");
        Long id = jdbc.queryForObject("INSERT INTO sys_memory_entry "
                        + "(memory_type, subject_id, memory_key, content, summary, confidence, source, version, status, "
                        + "tenant_id, created_at, updated_at) VALUES "
                        + "(:type, :uid, :key, :content, :summary, 0.8000, :source, 1, :status, :t, NOW(), NOW()) "
                        + "RETURNING memory_id",
                new MapSqlParameterSource("type", memoryTypeOf(category))
                        .addValue("uid", String.valueOf(userId))
                        .addValue("key", "legacy:" + AiIds.next())
                        .addValue("content", m.content())
                        .addValue("summary", m.content() == null ? "" : m.content().substring(0, Math.min(120, m.content().length())))
                        .addValue("source", "fe_ai_memory:" + category + ":" + source)
                        .addValue("status", m.enabled() ? "ACTIVE" : "DISABLED")
                        .addValue("t", tenantId),
                Long.class);
        return new Memory(id, userId, category, m.content(), m.enabled(), source, LocalDateTime.now());
    }

    @Override
    public int updateMemoryEnabled(String tenantId, Long id, Long userId, boolean enabled) {
        return jdbc.update("UPDATE sys_memory_entry SET status = :e, updated_at = NOW() "
                        + "WHERE tenant_id = :t AND memory_id = :id AND subject_id = :uid AND status <> 'DELETED'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id)
                        .addValue("uid", String.valueOf(userId))
                        .addValue("e", enabled ? "ACTIVE" : "DISABLED"));
    }

    @Override
    public int deleteMemory(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE sys_memory_entry SET status = 'DELETED', updated_at = NOW() "
                        + "WHERE tenant_id = :t AND memory_id = :id AND subject_id = :uid AND status <> 'DELETED'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id)
                        .addValue("uid", String.valueOf(userId)));
    }

    /** 个人记忆 category → Memory Fabric 五类记忆。 */
    private String memoryTypeOf(String category) {
        return switch (category == null ? "" : category.toUpperCase()) {
            case "TASK" -> "WORK";
            case "FLOW" -> "PROCEDURAL";
            case "EVENT" -> "EPISODIC";
            case "ORG" -> "ORG";
            default -> "SEMANTIC";
        };
    }

    // ==================== 评测 ====================

    @Override
    public List<EvalCase> listEvalCases(String tenantId, Long agentId) {
        StringBuilder sql = new StringBuilder("SELECT id, name, agent_id, input_text, expected_text, match_mode, enabled ")
                .append("FROM fe_ai_eval_case WHERE tenant_id = :t AND del_flag = '0' ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId);
        if (agentId != null) {
            sql.append("AND agent_id = :aid ");
            params.addValue("aid", agentId);
        }
        sql.append("ORDER BY id DESC");
        return jdbc.query(sql.toString(), params, this::mapEvalCase);
    }

    @Override
    public EvalCase findEvalCase(String tenantId, Long id) {
        List<EvalCase> list = jdbc.query("SELECT id, name, agent_id, input_text, expected_text, match_mode, enabled "
                        + "FROM fe_ai_eval_case WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapEvalCase);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public EvalCase insertEvalCase(String tenantId, Long userId, EvalCase c) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_eval_case (id, name, agent_id, input_text, expected_text, match_mode, enabled, "
                        + "tenant_id, create_by) VALUES (:id, :name, :aid, :input, :expected, :mode, :enabled, :t, :uid)",
                evalCaseParams(c).addValue("id", id).addValue("t", tenantId).addValue("uid", userId));
        return new EvalCase(id, c.name(), c.agentId(), c.inputText(), c.expectedText(), c.matchMode(), c.enabled());
    }

    @Override
    public int updateEvalCase(String tenantId, Long userId, EvalCase c) {
        return jdbc.update("UPDATE fe_ai_eval_case SET name = :name, agent_id = :aid, input_text = :input, "
                        + "expected_text = :expected, match_mode = :mode, enabled = :enabled, update_by = :uid, "
                        + "update_time = NOW(), revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                evalCaseParams(c).addValue("uid", userId).addValue("t", tenantId).addValue("id", c.id()));
    }

    @Override
    public int deleteEvalCase(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_eval_case SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    private MapSqlParameterSource evalCaseParams(EvalCase c) {
        return new MapSqlParameterSource().addValue("name", c.name()).addValue("aid", c.agentId())
                .addValue("input", c.inputText()).addValue("expected", nvl(c.expectedText(), ""))
                .addValue("mode", nvl(c.matchMode(), "CONTAINS")).addValue("enabled", c.enabled() ? "1" : "0");
    }

    @Override
    public EvalRun insertEvalRun(String tenantId, EvalRun r) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_eval_run (id, case_id, agent_id, agent_version_id, batch_id, run_id, answer, passed, "
                        + "score, duration_ms, total_tokens, error_message, tenant_id) VALUES (:id, :cid, :aid, :vid, "
                        + ":bid, :rid, :answer, :passed, :score, :dur, :tokens, :err, :t)",
                new MapSqlParameterSource("id", id).addValue("cid", r.caseId()).addValue("aid", r.agentId())
                        .addValue("vid", r.agentVersionId()).addValue("bid", r.batchId())
                        .addValue("rid", r.runId()).addValue("answer", r.answer()).addValue("passed", r.passed() ? "1" : "0")
                        .addValue("score", r.score() == null ? BigDecimal.ZERO : r.score()).addValue("dur", r.durationMs())
                        .addValue("tokens", r.totalTokens()).addValue("err", AiRules.truncate(r.errorMessage(), 500))
                        .addValue("t", tenantId));
        return new EvalRun(id, r.caseId(), r.agentId(), r.agentVersionId(), r.batchId(), r.runId(), r.answer(),
                r.passed(), r.score(), r.durationMs(), r.totalTokens(), r.errorMessage(), LocalDateTime.now());
    }

    @Override
    public List<EvalRun> listEvalRuns(String tenantId, Long caseId, int limit) {
        StringBuilder sql = new StringBuilder("SELECT id, case_id, agent_id, agent_version_id, batch_id, run_id, answer, ")
                .append("passed, score, duration_ms, total_tokens, error_message, create_time FROM fe_ai_eval_run ")
                .append("WHERE tenant_id = :t ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId)
                .addValue("lim", Math.min(Math.max(limit, 1), 200));
        if (caseId != null) {
            sql.append("AND case_id = :cid ");
            params.addValue("cid", caseId);
        }
        sql.append("ORDER BY id DESC LIMIT :lim");
        return jdbc.query(sql.toString(), params, this::mapEvalRun);
    }

    @Override
    public List<EvalRun> listEvalRunsByAgent(String tenantId, Long agentId, int limit) {
        StringBuilder sql = new StringBuilder("SELECT id, case_id, agent_id, agent_version_id, batch_id, run_id, answer, ")
                .append("passed, score, duration_ms, total_tokens, error_message, create_time FROM fe_ai_eval_run ")
                .append("WHERE tenant_id = :t ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId)
                .addValue("lim", Math.min(Math.max(limit, 1), 1000));
        if (agentId != null) {
            sql.append("AND agent_id = :aid ");
            params.addValue("aid", agentId);
        }
        sql.append("ORDER BY id DESC LIMIT :lim");
        return jdbc.query(sql.toString(), params, this::mapEvalRun);
    }

    @Override
    public List<Map<String, Object>> listEvalTargets() {
        return jdbc.queryForList("SELECT DISTINCT tenant_id, agent_id FROM fe_ai_eval_case "
                + "WHERE enabled = '1' AND del_flag = '0' AND agent_id IS NOT NULL ORDER BY tenant_id, agent_id",
                new MapSqlParameterSource());
    }

    private EvalRun mapEvalRun(ResultSet rs, int i) throws SQLException {
        return new EvalRun(lng(rs, "id"), lng(rs, "case_id"), lng(rs, "agent_id"), lng(rs, "agent_version_id"),
                rs.getString("batch_id"), lng(rs, "run_id"), rs.getString("answer"), "1".equals(rs.getString("passed")),
                rs.getBigDecimal("score"), rs.getInt("duration_ms"), rs.getInt("total_tokens"),
                rs.getString("error_message"), ldt(rs, "create_time"));
    }

    // ==================== 行映射 ====================

    private Knowledge mapKb(ResultSet rs, int i) throws SQLException {
        return new Knowledge(lng(rs, "id"), rs.getString("name"), rs.getString("description"),
                lng(rs, "embedding_model_id"), rs.getInt("chunk_size"), rs.getInt("chunk_overlap"), rs.getInt("top_k"),
                rs.getString("scope_type"), rs.getString("scope_ids"), ldt(rs, "create_time"));
    }

    private KnowledgeDoc mapDoc(ResultSet rs, int i) throws SQLException {
        return new KnowledgeDoc(lng(rs, "id"), lng(rs, "kb_id"), rs.getString("name"), rs.getString("source_type"),
                rs.getString("source_ref"), rs.getString("file_name"), null, rs.getInt("char_count"),
                rs.getInt("chunk_count"), rs.getString("status"), rs.getString("error_message"), ldt(rs, "create_time"));
    }

    private KnowledgeDoc mapDocWithContent(ResultSet rs, int i) throws SQLException {
        return new KnowledgeDoc(lng(rs, "id"), lng(rs, "kb_id"), rs.getString("name"), rs.getString("source_type"),
                rs.getString("source_ref"), rs.getString("file_name"), rs.getString("content"), rs.getInt("char_count"),
                rs.getInt("chunk_count"), rs.getString("status"), rs.getString("error_message"), ldt(rs, "create_time"));
    }

    private Prompt mapPrompt(ResultSet rs, int i) throws SQLException {
        return new Prompt(lng(rs, "id"), rs.getString("name"), rs.getString("category"), rs.getString("description"),
                rs.getString("content"), readStrList(rs.getString("variables")), rs.getString("tags"),
                rs.getInt("current_version"), ldt(rs, "update_time"));
    }

    private PromptVersion mapPromptVersion(ResultSet rs, int i) throws SQLException {
        return new PromptVersion(lng(rs, "id"), lng(rs, "prompt_id"), rs.getInt("version_no"),
                rs.getString("content"), readStrList(rs.getString("variables")), rs.getString("tags"),
                rs.getString("change_note"), ldt(rs, "create_time"));
    }

    private Workflow mapWorkflow(ResultSet rs, int i) throws SQLException {
        return new Workflow(lng(rs, "id"), rs.getString("name"), rs.getString("description"), lng(rs, "model_id"),
                rs.getString("graph_json"), rs.getString("status"), rs.getInt("version"), lng(rs, "published_version_id"),
                ldt(rs, "update_time"));
    }

    private Skill mapSkill(ResultSet rs, int i) throws SQLException {
        return new Skill(lng(rs, "id"), rs.getString("name"), rs.getString("description"), rs.getString("content"),
                rs.getString("version"), rs.getString("status"), rs.getString("source_file"),
                rs.getString("review_note"), ldt(rs, "update_time"));
    }

    private Memory mapMemory(ResultSet rs, int i) throws SQLException {
        String raw = rs.getString("source");
        String category = "PREF";
        String source = "MANUAL";
        if (raw != null && raw.startsWith("fe_ai_memory:")) {
            String[] parts = raw.substring("fe_ai_memory:".length()).split(":", 2);
            if (parts.length > 0 && !parts[0].isBlank()) category = parts[0];
            if (parts.length > 1 && !parts[1].isBlank()) source = parts[1];
        } else if (raw != null && !raw.isBlank()) {
            source = raw;
        }
        long userId = 0L;
        try {
            userId = Long.parseLong(String.valueOf(rs.getString("subject_id")));
        } catch (Exception ignore) {
            // subject_id 非数字时保持 0，由上层按需处理
        }
        return new Memory(lng(rs, "memory_id"), userId, category, rs.getString("content"),
                "ACTIVE".equals(rs.getString("status")), source, ldt(rs, "created_at"));
    }

    private EvalCase mapEvalCase(ResultSet rs, int i) throws SQLException {
        return new EvalCase(lng(rs, "id"), rs.getString("name"), lng(rs, "agent_id"), rs.getString("input_text"),
                rs.getString("expected_text"), rs.getString("match_mode"), "1".equals(rs.getString("enabled")));
    }

    private static List<String> readStrList(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, STR_LIST);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static String writeJson(Object v) {
        if (v == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(v);
        } catch (Exception e) {
            return null;
        }
    }

    private static String nvl(String s, String fallback) {
        return s == null ? fallback : s;
    }
}


