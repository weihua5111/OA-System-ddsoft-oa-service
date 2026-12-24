package org.flowengine.workai.infrastructure.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.AclRule;
import org.flowengine.workai.domain.model.ai.AiModels.Agent;
import org.flowengine.workai.domain.model.ai.AiModels.AgentVersion;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilitySetting;
import org.flowengine.workai.domain.model.ai.AiModels.Model;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.model.ai.AiModels.Provider;
import org.flowengine.workai.domain.model.ai.AiModels.ProviderWithKey;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.databind.ObjectMapper;

/** 模型/智能体/能力配置/ACL 的 JDBC 实现：单条 SQL 完成查询，租户条件显式携带。 */
@Repository
public class JdbcAiModelAgentRepository implements AiModelAgentRepository {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String PROVIDER_COLS =
            "id, code, name, type, base_url, api_key_cipher, timeout_seconds, max_output_tokens, status, sort, remark";
    private static final String MODEL_COLS =
            "m.id, m.provider_id, p.code AS provider_code, m.model_key, m.display_name, m.model_type, "
            + "m.context_length, m.max_output, m.input_price, m.output_price, m.is_default, m.status, m.sort, m.remark";
    private static final String AGENT_COLS =
            "id, code, name, avatar, description, category, welcome, suggestions, system_prompt, model_id, "
            + "temperature, max_tokens, tool_codes, knowledge_ids, workflow_id, skill_ids, scope_type, scope_ids, "
            + "output_safety, status, published_version_id, published_version, sort";

    private final NamedParameterJdbcTemplate jdbc;
    private final AiSecretCipher cipher;

    public JdbcAiModelAgentRepository(NamedParameterJdbcTemplate jdbc, AiSecretCipher cipher) {
        this.jdbc = jdbc;
        this.cipher = cipher;
    }

    // ==================== 厂商 ====================

    @Override
    public List<Provider> listProviders(String tenantId) {
        return jdbc.query("SELECT " + PROVIDER_COLS + " FROM fe_ai_provider WHERE tenant_id = :t AND del_flag = '0' "
                + "ORDER BY sort ASC, id ASC", new MapSqlParameterSource("t", tenantId), this::mapProvider);
    }

    @Override
    public Provider findProvider(String tenantId, Long id) {
        List<Provider> list = jdbc.query("SELECT " + PROVIDER_COLS + " FROM fe_ai_provider "
                + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapProvider);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public ProviderWithKey findProviderWithKey(String tenantId, Long id) {
        List<ProviderWithKey> list = jdbc.query("SELECT " + PROVIDER_COLS + ", api_key_cipher AS key_plain FROM fe_ai_provider "
                + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), (rs, i) -> {
                    Provider p = mapProvider(rs, i);
                    String plain = cipher.decrypt(rs.getString("key_plain"));
                    return new ProviderWithKey(p, plain);
                });
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Provider insertProvider(String tenantId, Long userId, Provider p, String apiKeyPlain) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_provider (id, code, name, type, base_url, api_key_cipher, timeout_seconds, "
                        + "max_output_tokens, status, sort, remark, tenant_id, create_by) VALUES (:id, :code, :name, "
                        + ":type, :baseUrl, :cipher, :timeout, :maxOut, :status, :sort, :remark, :t, :uid)",
                new MapSqlParameterSource()
                        .addValue("id", id).addValue("code", p.code()).addValue("name", p.name())
                        .addValue("type", p.type() == null ? "OPENAI_COMPATIBLE" : p.type())
                        .addValue("baseUrl", p.baseUrl() == null ? "" : p.baseUrl())
                        .addValue("cipher", cipher.encrypt(apiKeyPlain))
                        .addValue("timeout", p.timeoutSeconds() <= 0 ? 120 : p.timeoutSeconds())
                        .addValue("maxOut", p.maxOutputTokens() <= 0 ? 4096 : p.maxOutputTokens())
                        .addValue("status", p.status() == null ? "0" : p.status())
                        .addValue("sort", p.sort()).addValue("remark", p.remark())
                        .addValue("t", tenantId).addValue("uid", userId));
        return new Provider(id, p.code(), p.name(), p.type(), p.baseUrl(), cipher.mask(apiKeyPlain),
                p.timeoutSeconds(), p.maxOutputTokens(), p.status(), p.sort(), p.remark());
    }

    @Override
    public int updateProvider(String tenantId, Long userId, Provider p, String apiKeyPlain) {
        boolean changeKey = apiKeyPlain != null && !apiKeyPlain.isBlank();
        return jdbc.update("UPDATE fe_ai_provider SET code = :code, name = :name, type = :type, base_url = :baseUrl, "
                        + (changeKey ? "api_key_cipher = :cipher, " : "")
                        + "timeout_seconds = :timeout, max_output_tokens = :maxOut, status = :status, sort = :sort, "
                        + "remark = :remark, update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource()
                        .addValue("code", p.code()).addValue("name", p.name())
                        .addValue("type", p.type() == null ? "OPENAI_COMPATIBLE" : p.type())
                        .addValue("baseUrl", p.baseUrl() == null ? "" : p.baseUrl())
                        .addValue("cipher", cipher.encrypt(apiKeyPlain))
                        .addValue("timeout", p.timeoutSeconds() <= 0 ? 120 : p.timeoutSeconds())
                        .addValue("maxOut", p.maxOutputTokens() <= 0 ? 4096 : p.maxOutputTokens())
                        .addValue("status", p.status() == null ? "0" : p.status())
                        .addValue("sort", p.sort()).addValue("remark", p.remark())
                        .addValue("uid", userId).addValue("t", tenantId).addValue("id", p.id()));
    }

    @Override
    public int deleteProvider(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_provider SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public int countModelsByProvider(String tenantId, Long providerId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM fe_ai_model WHERE tenant_id = :t AND provider_id = :pid "
                + "AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("pid", providerId), Integer.class);
        return n == null ? 0 : n;
    }

    // ==================== 模型 ====================

    @Override
    public List<Model> listModels(String tenantId, Long providerId, String modelType) {
        String type = blankToNull(modelType);
        StringBuilder sql = new StringBuilder("SELECT ").append(MODEL_COLS)
                .append(" FROM fe_ai_model m LEFT JOIN fe_ai_provider p ON p.id = m.provider_id ")
                .append("WHERE m.tenant_id = :t AND m.del_flag = '0' ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId);
        if (providerId != null) {
            sql.append("AND m.provider_id = :pid ");
            params.addValue("pid", providerId);
        }
        if (type != null) {
            sql.append("AND m.model_type = :type ");
            params.addValue("type", type);
        }
        sql.append("ORDER BY m.sort ASC, m.id ASC");
        return jdbc.query(sql.toString(), params, this::mapModel);
    }

    @Override
    public List<ModelConnection> listConnections(String tenantId, Long providerId, String modelType, boolean enabledOnly) {
        String type = blankToNull(modelType);
        StringBuilder sql = new StringBuilder("SELECT ").append(MODEL_COLS)
                .append(", p.name AS p_name, p.type AS p_type, p.base_url AS p_base_url, ")
                .append("p.api_key_cipher AS p_key, p.timeout_seconds AS p_timeout, p.max_output_tokens AS p_max_out, ")
                .append("p.status AS p_status, p.sort AS p_sort, p.remark AS p_remark ")
                .append("FROM fe_ai_model m JOIN fe_ai_provider p ON p.id = m.provider_id AND p.tenant_id = m.tenant_id AND p.del_flag = '0' ")
                .append("WHERE m.tenant_id = :t AND m.del_flag = '0' ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId);
        if (providerId != null) {
            sql.append("AND m.provider_id = :pid ");
            params.addValue("pid", providerId);
        }
        if (type != null) {
            sql.append("AND m.model_type = :type ");
            params.addValue("type", type);
        }
        if (enabledOnly) {
            sql.append("AND m.status = '0' AND p.status = '0' ");
        }
        sql.append("ORDER BY m.sort ASC, m.id ASC");
        return jdbc.query(sql.toString(), params, (rs, i) -> mapConnection(rs));
    }

    @Override
    public ModelConnection findConnection(String tenantId, Long modelId) {
        String sql = "SELECT " + MODEL_COLS + ", p.name AS p_name, p.type AS p_type, p.base_url AS p_base_url, "
                + "p.api_key_cipher AS p_key, p.timeout_seconds AS p_timeout, p.max_output_tokens AS p_max_out, "
                + "p.status AS p_status, p.sort AS p_sort, p.remark AS p_remark, p.del_flag AS p_del "
                + "FROM fe_ai_model m JOIN fe_ai_provider p ON p.id = m.provider_id AND p.tenant_id = m.tenant_id "
                + "WHERE m.tenant_id = :t AND m.id = :id AND m.del_flag = '0' AND p.del_flag = '0'";
        List<ModelConnection> list = jdbc.query(sql, new MapSqlParameterSource("t", tenantId).addValue("id", modelId),
                (rs, i) -> mapConnection(rs));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public ModelConnection findDefaultConnection(String tenantId, String modelType) {
        String sql = "SELECT " + MODEL_COLS + ", p.name AS p_name, p.type AS p_type, p.base_url AS p_base_url, "
                + "p.api_key_cipher AS p_key, p.timeout_seconds AS p_timeout, p.max_output_tokens AS p_max_out, "
                + "p.status AS p_status, p.sort AS p_sort, p.remark AS p_remark "
                + "FROM fe_ai_model m JOIN fe_ai_provider p ON p.id = m.provider_id AND p.tenant_id = m.tenant_id AND p.del_flag = '0' "
                + "WHERE m.tenant_id = :t AND m.del_flag = '0' AND m.model_type = :type AND m.status = '0' AND p.status = '0' "
                + "ORDER BY m.is_default DESC, m.sort ASC, m.id ASC LIMIT 1";
        List<ModelConnection> list = jdbc.query(sql, new MapSqlParameterSource("t", tenantId).addValue("type", modelType),
                (rs, i) -> mapConnection(rs));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Model insertModel(String tenantId, Long userId, Model m) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_model (id, provider_id, model_key, display_name, model_type, context_length, "
                        + "max_output, input_price, output_price, is_default, status, sort, remark, tenant_id, create_by) "
                        + "VALUES (:id, :pid, :key, :name, :type, :ctx, :maxOut, :inPrice, :outPrice, :def, :status, :sort, "
                        + ":remark, :t, :uid)",
                new MapSqlParameterSource().addValue("id", id).addValue("pid", m.providerId())
                        .addValue("key", m.modelKey()).addValue("name", nvl(m.displayName(), m.modelKey()))
                        .addValue("type", m.modelType() == null ? "CHAT" : m.modelType())
                        .addValue("ctx", m.contextLength()).addValue("maxOut", m.maxOutput())
                        .addValue("inPrice", nvl(m.inputPrice())).addValue("outPrice", nvl(m.outputPrice()))
                        .addValue("def", "1".equals(m.isDefault()) ? "1" : "0")
                        .addValue("status", m.status() == null ? "0" : m.status())
                        .addValue("sort", m.sort()).addValue("remark", m.remark())
                        .addValue("t", tenantId).addValue("uid", userId));
        return new Model(id, m.providerId(), m.providerCode(), m.modelKey(), m.displayName(), m.modelType(),
                m.contextLength(), m.maxOutput(), m.inputPrice(), m.outputPrice(), m.isDefault(), m.status(),
                m.sort(), m.remark());
    }

    @Override
    public int updateModel(String tenantId, Long userId, Model m) {
        return jdbc.update("UPDATE fe_ai_model SET provider_id = :pid, model_key = :key, display_name = :name, "
                        + "model_type = :type, context_length = :ctx, max_output = :maxOut, input_price = :inPrice, "
                        + "output_price = :outPrice, is_default = :def, status = :status, sort = :sort, remark = :remark, "
                        + "update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource().addValue("pid", m.providerId()).addValue("key", m.modelKey())
                        .addValue("name", nvl(m.displayName(), m.modelKey()))
                        .addValue("type", m.modelType() == null ? "CHAT" : m.modelType())
                        .addValue("ctx", m.contextLength()).addValue("maxOut", m.maxOutput())
                        .addValue("inPrice", nvl(m.inputPrice())).addValue("outPrice", nvl(m.outputPrice()))
                        .addValue("def", "1".equals(m.isDefault()) ? "1" : "0")
                        .addValue("status", m.status() == null ? "0" : m.status())
                        .addValue("sort", m.sort()).addValue("remark", m.remark())
                        .addValue("uid", userId).addValue("t", tenantId).addValue("id", m.id()));
    }

    @Override
    public int deleteModel(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_model SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public int clearDefaultModel(String tenantId, Long keepId, String modelType) {
        StringBuilder sql = new StringBuilder("UPDATE fe_ai_model SET is_default = '0' WHERE tenant_id = :t "
                + "AND model_type = :type AND del_flag = '0' AND is_default = '1'");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId).addValue("type", modelType);
        if (keepId != null) {
            sql.append(" AND id <> :keep");
            params.addValue("keep", keepId);
        }
        return jdbc.update(sql.toString(), params);
    }

    // ==================== 智能体 ====================

    @Override
    public List<Agent> listAgents(String tenantId, String keyword) {
        String kw = blankToNull(keyword);
        StringBuilder sql = new StringBuilder("SELECT ").append(AGENT_COLS)
                .append(" FROM fe_ai_agent WHERE tenant_id = :t AND del_flag = '0' ");
        MapSqlParameterSource params = new MapSqlParameterSource("t", tenantId);
        if (kw != null) {
            sql.append("AND (name ILIKE :like OR code ILIKE :like OR description ILIKE :like) ");
            params.addValue("like", "%" + kw + "%");
        }
        sql.append("ORDER BY sort ASC, id DESC");
        return jdbc.query(sql.toString(), params, this::mapAgent);
    }

    @Override
    public Agent findAgent(String tenantId, Long id) {
        List<Agent> list = jdbc.query("SELECT " + AGENT_COLS + " FROM fe_ai_agent WHERE tenant_id = :t AND id = :id "
                + "AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapAgent);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Agent findAgentByCode(String tenantId, String code) {
        List<Agent> list = jdbc.query("SELECT " + AGENT_COLS + " FROM fe_ai_agent WHERE tenant_id = :t AND code = :code "
                + "AND del_flag = '0'", new MapSqlParameterSource("t", tenantId).addValue("code", code), this::mapAgent);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public Agent insertAgent(String tenantId, Long userId, Agent a) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_agent (id, code, name, avatar, description, category, welcome, suggestions, "
                        + "system_prompt, model_id, temperature, max_tokens, tool_codes, knowledge_ids, workflow_id, "
                        + "skill_ids, scope_type, scope_ids, output_safety, status, sort, tenant_id, create_by) VALUES (:id, :code, :name, "
                        + ":avatar, :desc, :cat, :welcome, :suggestions, :prompt, :modelId, :temp, :maxTokens, :tools, "
                        + ":kbs, :wf, :skills, :scopeType, :scopeIds, :outputSafety, 'DRAFT', :sort, :t, :uid)",
                agentParams(a).addValue("id", id).addValue("status", "DRAFT").addValue("t", tenantId).addValue("uid", userId));
        return new Agent(id, a.code(), a.name(), a.avatar(), a.description(), a.category(), a.welcome(),
                a.suggestions(), a.systemPrompt(), a.modelId(), a.temperature(), a.maxTokens(), a.toolCodes(),
                a.knowledgeIds(), a.workflowId(), a.skillIds(), a.scopeType(), a.scopeIds(), a.outputSafety(), "DRAFT",
                null, 0, a.sort());
    }

    @Override
    public int updateAgent(String tenantId, Long userId, Agent a) {
        return jdbc.update("UPDATE fe_ai_agent SET code = :code, name = :name, avatar = :avatar, description = :desc, "
                        + "category = :cat, welcome = :welcome, suggestions = :suggestions, system_prompt = :prompt, "
                        + "model_id = :modelId, temperature = :temp, max_tokens = :maxTokens, tool_codes = :tools, "
                        + "knowledge_ids = :kbs, workflow_id = :wf, skill_ids = :skills, scope_type = :scopeType, "
                        + "scope_ids = :scopeIds, output_safety = :outputSafety, sort = :sort, update_by = :uid, "
                        + "update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                agentParams(a).addValue("uid", userId).addValue("t", tenantId).addValue("id", a.id()));
    }

    @Override
    public int updateAgentPublished(String tenantId, Long userId, Long agentId, int versionNo, Long versionId) {
        return jdbc.update("UPDATE fe_ai_agent SET status = 'PUBLISHED', published_version = :vno, "
                        + "published_version_id = :vid, update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", agentId).addValue("vno", versionNo)
                        .addValue("vid", versionId).addValue("uid", userId));
    }

    @Override
    public int updateAgentStatus(String tenantId, Long userId, Long agentId, String status) {
        return jdbc.update("UPDATE fe_ai_agent SET status = :status, update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", agentId)
                        .addValue("status", status).addValue("uid", userId));
    }

    @Override
    public int deleteAgent(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_agent SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public AgentVersion insertAgentVersion(String tenantId, Long userId, Long agentId, int versionNo,
                                           String snapshotJson, String publishNote) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_agent_version (id, agent_id, version_no, snapshot_json, publish_note, tenant_id, "
                        + "create_by) VALUES (:id, :aid, :vno, :snap, :note, :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("aid", agentId).addValue("vno", versionNo)
                        .addValue("snap", snapshotJson).addValue("note", publishNote)
                        .addValue("t", tenantId).addValue("uid", userId));
        return new AgentVersion(id, agentId, versionNo, snapshotJson, publishNote, LocalDateTime.now());
    }

    @Override
    public List<AgentVersion> listAgentVersions(String tenantId, Long agentId) {
        return jdbc.query("SELECT id, agent_id, version_no, snapshot_json, publish_note, create_time "
                        + "FROM fe_ai_agent_version WHERE tenant_id = :t AND agent_id = :aid ORDER BY version_no DESC",
                new MapSqlParameterSource("t", tenantId).addValue("aid", agentId), (rs, i) -> mapAgentVersion(rs));
    }

    @Override
    public Map<Long, Integer> countAgentVersionsByAgent(String tenantId) {
        Map<Long, Integer> out = new java.util.HashMap<>();
        jdbc.query("SELECT agent_id, count(*) AS cnt FROM fe_ai_agent_version WHERE tenant_id = :t GROUP BY agent_id",
                new MapSqlParameterSource("t", tenantId),
                rs -> {
                    out.put(rs.getLong("agent_id"), rs.getInt("cnt"));
                });
        return out;
    }

    @Override
    public AgentVersion findAgentVersion(String tenantId, Long id) {
        List<AgentVersion> list = jdbc.query("SELECT id, agent_id, version_no, snapshot_json, publish_note, create_time "
                        + "FROM fe_ai_agent_version WHERE tenant_id = :t AND id = :id",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), (rs, i) -> mapAgentVersion(rs));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public AgentVersion findAgentVersionByNo(String tenantId, Long agentId, int versionNo) {
        List<AgentVersion> list = jdbc.query("SELECT id, agent_id, version_no, snapshot_json, publish_note, create_time "
                        + "FROM fe_ai_agent_version WHERE tenant_id = :t AND agent_id = :aid AND version_no = :vno",
                new MapSqlParameterSource("t", tenantId).addValue("aid", agentId).addValue("vno", versionNo),
                (rs, i) -> mapAgentVersion(rs));
        return list.isEmpty() ? null : list.get(0);
    }

    // ==================== 能力设置 / ACL ====================

    @Override
    public List<CapabilitySetting> listCapabilitySettings(String tenantId) {
        return jdbc.query("SELECT code, enabled, approval_mode, remark FROM fe_ai_capability WHERE tenant_id = :t "
                        + "AND del_flag = '0'", new MapSqlParameterSource("t", tenantId),
                (rs, i) -> new CapabilitySetting(rs.getString("code"), "1".equals(rs.getString("enabled")),
                        rs.getString("approval_mode"), rs.getString("remark")));
    }

    @Override
    public void upsertCapabilitySetting(String tenantId, Long userId, CapabilitySetting s) {
        jdbc.update("INSERT INTO fe_ai_capability (id, code, enabled, approval_mode, remark, tenant_id, create_by) "
                        + "VALUES (:id, :code, :enabled, :mode, :remark, :t, :uid) "
                        + "ON CONFLICT (tenant_id, code) WHERE del_flag = '0' DO UPDATE SET enabled = EXCLUDED.enabled, "
                        + "approval_mode = EXCLUDED.approval_mode, remark = EXCLUDED.remark, update_by = :uid, "
                        + "update_time = NOW(), revision = fe_ai_capability.revision + 1",
                new MapSqlParameterSource("id", AiIds.next()).addValue("code", s.code())
                        .addValue("enabled", s.enabled() ? "1" : "0")
                        .addValue("mode", s.approvalMode() == null ? "INHERIT" : s.approvalMode())
                        .addValue("remark", s.remark()).addValue("t", tenantId).addValue("uid", userId));
    }

    @Override
    public List<AclRule> listAclRules(String tenantId) {
        return jdbc.query("SELECT id, subject_type, subject_id, tool_code, effect, remark FROM fe_ai_acl_rule "
                        + "WHERE tenant_id = :t AND del_flag = '0' ORDER BY id DESC",
                new MapSqlParameterSource("t", tenantId), this::mapAcl);
    }

    @Override
    public AclRule findAclRule(String tenantId, Long id) {
        List<AclRule> list = jdbc.query("SELECT id, subject_type, subject_id, tool_code, effect, remark "
                        + "FROM fe_ai_acl_rule WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id), this::mapAcl);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public AclRule insertAclRule(String tenantId, Long userId, AclRule r) {
        long id = AiIds.next();
        jdbc.update("INSERT INTO fe_ai_acl_rule (id, subject_type, subject_id, tool_code, effect, remark, tenant_id, "
                        + "create_by) VALUES (:id, :st, :sid, :tool, :effect, :remark, :t, :uid)",
                new MapSqlParameterSource("id", id).addValue("st", r.subjectType())
                        .addValue("sid", nvl(r.subjectId(), "*")).addValue("tool", nvl(r.toolCode(), "*"))
                        .addValue("effect", "DENY".equalsIgnoreCase(r.effect()) ? "DENY" : "ALLOW")
                        .addValue("remark", r.remark()).addValue("t", tenantId).addValue("uid", userId));
        return new AclRule(id, r.subjectType(), r.subjectId(), r.toolCode(), r.effect(), r.remark());
    }

    @Override
    public int updateAclRule(String tenantId, Long userId, AclRule r) {
        return jdbc.update("UPDATE fe_ai_acl_rule SET subject_type = :st, subject_id = :sid, tool_code = :tool, "
                        + "effect = :effect, remark = :remark, update_by = :uid, update_time = NOW(), revision = revision + 1 "
                        + "WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource().addValue("st", r.subjectType())
                        .addValue("sid", nvl(r.subjectId(), "*")).addValue("tool", nvl(r.toolCode(), "*"))
                        .addValue("effect", "DENY".equalsIgnoreCase(r.effect()) ? "DENY" : "ALLOW")
                        .addValue("remark", r.remark()).addValue("uid", userId).addValue("t", tenantId).addValue("id", r.id()));
    }

    @Override
    public int deleteAclRule(String tenantId, Long id, Long userId) {
        return jdbc.update("UPDATE fe_ai_acl_rule SET del_flag = '1', update_by = :uid, update_time = NOW(), "
                        + "revision = revision + 1 WHERE tenant_id = :t AND id = :id AND del_flag = '0'",
                new MapSqlParameterSource("t", tenantId).addValue("id", id).addValue("uid", userId));
    }

    @Override
    public List<Long> listRoleIds(Long userId) {
        try {
            return jdbc.queryForList("SELECT role_id FROM sys_user_role WHERE user_id = :uid",
                    new MapSqlParameterSource("uid", userId), Long.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    @Override
    public List<Long> listPostIds(Long userId) {
        try {
            return jdbc.queryForList(
                    "SELECT post_id FROM sys_user_post WHERE user_id = :uid "
                            + "UNION SELECT post_id FROM sys_user WHERE user_id = :uid AND post_id IS NOT NULL",
                    new MapSqlParameterSource("uid", userId), Long.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    @Override
    public Long findUserDeptId(Long userId) {
        try {
            List<Long> list = jdbc.queryForList("SELECT dept_id FROM sys_user WHERE user_id = :uid LIMIT 1",
                    new MapSqlParameterSource("uid", userId), Long.class);
            return list.isEmpty() ? null : list.get(0);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public List<Long> findActiveUserIdsByIds(String tenantId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        try {
            return jdbc.queryForList("SELECT user_id FROM sys_user WHERE tenant_id = :t AND del_flag = '0' "
                            + "AND status = '0' AND user_id IN (:ids) ORDER BY user_id",
                    new MapSqlParameterSource("t", tenantId).addValue("ids", ids), Long.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    @Override
    public List<Long> findActiveUserIdsByNames(String tenantId, List<String> names) {
        if (names == null || names.isEmpty()) {
            return List.of();
        }
        try {
            return jdbc.queryForList("SELECT user_id FROM sys_user WHERE tenant_id = :t AND del_flag = '0' "
                            + "AND status = '0' AND (user_name IN (:names) OR nick_name IN (:names)) ORDER BY user_id",
                    new MapSqlParameterSource("t", tenantId).addValue("names", names), Long.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    @Override
    public List<Long> findActiveUserIdsByRoleKeys(String tenantId, List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        try {
            return jdbc.queryForList("SELECT DISTINCT u.user_id FROM sys_user u JOIN sys_user_role ur "
                            + "ON ur.user_id = u.user_id JOIN sys_role r ON r.role_id = ur.role_id "
                            + "WHERE u.tenant_id = :t AND u.del_flag = '0' AND u.status = '0' "
                            + "AND (r.tenant_id = :t OR r.tenant_id IS NULL) AND r.del_flag = '0' "
                            + "AND (CAST(ur.role_id AS VARCHAR) IN (:keys) OR r.role_name IN (:keys)) ORDER BY u.user_id",
                    new MapSqlParameterSource("t", tenantId).addValue("keys", keys), Long.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    @Override
    public List<Long> findActiveUserIdsByPostKeys(String tenantId, List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        try {
            return jdbc.queryForList("SELECT DISTINCT u.user_id FROM sys_user u WHERE u.tenant_id = :t "
                            + "AND u.del_flag = '0' AND u.status = '0' AND ("
                            + "u.post_id IN (SELECT p.post_id FROM sys_post p WHERE p.post_status = '0' "
                            + "AND (CAST(p.post_id AS VARCHAR) IN (:keys) OR p.post_name IN (:keys))) OR EXISTS ("
                            + "SELECT 1 FROM sys_user_post up JOIN sys_post p ON p.post_id = up.post_id "
                            + "WHERE up.user_id = u.user_id AND p.post_status = '0' "
                            + "AND (CAST(p.post_id AS VARCHAR) IN (:keys) OR p.post_name IN (:keys)))) ORDER BY u.user_id",
                    new MapSqlParameterSource("t", tenantId).addValue("keys", keys), Long.class);
        } catch (Exception e) {
            return List.of();
        }
    }
    @Override
    public List<Map<String, Object>> listAclSubjectOptions(String tenantId, String subjectType) {
        String type = subjectType == null ? "" : subjectType.toUpperCase(Locale.ROOT);
        String sql = switch (type) {
            case "ROLE" -> "SELECT role_id AS id, role_name AS label FROM sys_role "
                    + "WHERE del_flag = '0' AND (tenant_id = :t OR tenant_id IS NULL) ORDER BY role_id LIMIT 500";
            case "DEPT" -> "SELECT dept_id AS id, dept_name AS label FROM sys_dept "
                    + "WHERE del_flag = '0' AND tenant_id = :t ORDER BY order_num, dept_id LIMIT 500";
            case "USER" -> "SELECT user_id AS id, COALESCE(nick_name, user_name) AS label FROM sys_user "
                    + "WHERE del_flag = '0' AND tenant_id = :t AND status = '0' ORDER BY user_id LIMIT 500";
            case "POSITION" -> "SELECT post_id AS id, post_name AS label FROM sys_post "
                    + "WHERE post_status = '0' AND tenant_id = :t ORDER BY post_id LIMIT 500";
            default -> null;
        };
        if (sql == null) {
            return List.of();
        }
        try {
            return jdbc.queryForList(sql, new MapSqlParameterSource("t", tenantId));
        } catch (Exception e) {
            return List.of();
        }
    }

    // ==================== 行映射与参数 ====================

    private Provider mapProvider(ResultSet rs, int i) throws SQLException {
        return new Provider(lng(rs, "id"), rs.getString("code"), rs.getString("name"), rs.getString("type"),
                rs.getString("base_url"), cipher.mask(cipher.decrypt(rs.getString("api_key_cipher"))),
                rs.getInt("timeout_seconds"), rs.getInt("max_output_tokens"), rs.getString("status"),
                rs.getInt("sort"), rs.getString("remark"));
    }

    private Model mapModel(ResultSet rs, int i) throws SQLException {
        return new Model(lng(rs, "id"), lng(rs, "provider_id"), rs.getString("provider_code"),
                rs.getString("model_key"), rs.getString("display_name"), rs.getString("model_type"),
                integer(rs, "context_length"), rs.getInt("max_output"), rs.getBigDecimal("input_price"),
                rs.getBigDecimal("output_price"), rs.getString("is_default"), rs.getString("status"),
                rs.getInt("sort"), rs.getString("remark"));
    }

    private ModelConnection mapConnection(ResultSet rs) throws SQLException {
        Provider provider = new Provider(lng(rs, "provider_id"), rs.getString("provider_code"), rs.getString("p_name"),
                rs.getString("p_type"), rs.getString("p_base_url"),
                cipher.mask(cipher.decrypt(rs.getString("p_key"))), rs.getInt("p_timeout"), rs.getInt("p_max_out"),
                rs.getString("p_status"), rs.getInt("p_sort"), rs.getString("p_remark"));
        Model model = new Model(lng(rs, "id"), lng(rs, "provider_id"), rs.getString("provider_code"),
                rs.getString("model_key"), rs.getString("display_name"), rs.getString("model_type"),
                integer(rs, "context_length"), rs.getInt("max_output"), rs.getBigDecimal("input_price"),
                rs.getBigDecimal("output_price"), rs.getString("is_default"), rs.getString("status"),
                rs.getInt("sort"), rs.getString("remark"));
        return new ModelConnection(new ProviderWithKey(provider, cipher.decrypt(rs.getString("p_key"))), model);
    }

    private Agent mapAgent(ResultSet rs, int i) throws SQLException {
        List<String> tools = readList(rs.getString("tool_codes"), String.class);
        if (tools.isEmpty()) {
            tools = List.of("*");
        }
        return new Agent(lng(rs, "id"), rs.getString("code"), rs.getString("name"), rs.getString("avatar"),
                rs.getString("description"), rs.getString("category"), rs.getString("welcome"),
                readList(rs.getString("suggestions"), String.class), rs.getString("system_prompt"),
                lng(rs, "model_id"), rs.getBigDecimal("temperature"), rs.getInt("max_tokens"), tools,
                readList(rs.getString("knowledge_ids"), Long.class), lng(rs, "workflow_id"),
                readList(rs.getString("skill_ids"), Long.class), rs.getString("scope_type"),
                readList(rs.getString("scope_ids"), String.class), "1".equals(rs.getString("output_safety")),
                rs.getString("status"), lng(rs, "published_version_id"), rs.getInt("published_version"), rs.getInt("sort"));
    }

    private AgentVersion mapAgentVersion(ResultSet rs) throws SQLException {
        return new AgentVersion(lng(rs, "id"), lng(rs, "agent_id"), rs.getInt("version_no"),
                rs.getString("snapshot_json"), rs.getString("publish_note"), ldt(rs, "create_time"));
    }

    private AclRule mapAcl(ResultSet rs, int i) throws SQLException {
        return new AclRule(lng(rs, "id"), rs.getString("subject_type"), rs.getString("subject_id"),
                rs.getString("tool_code"), rs.getString("effect"), rs.getString("remark"));
    }

    private MapSqlParameterSource agentParams(Agent a) {
        return new MapSqlParameterSource()
                .addValue("code", nvl(a.code(), "")).addValue("name", a.name())
                .addValue("avatar", nvl(a.avatar(), "")).addValue("desc", nvl(a.description(), ""))
                .addValue("cat", nvl(a.category(), "通用")).addValue("welcome", nvl(a.welcome(), ""))
                .addValue("suggestions", writeJson(a.suggestions())).addValue("prompt", nvl(a.systemPrompt(), ""))
                .addValue("modelId", a.modelId())
                .addValue("temp", a.temperature() == null ? new BigDecimal("0.70") : a.temperature())
                .addValue("maxTokens", a.maxTokens() <= 0 ? 2048 : a.maxTokens())
                .addValue("tools", writeJson(a.toolCodes() == null ? List.of("*") : a.toolCodes()))
                .addValue("kbs", writeJson(a.knowledgeIds())).addValue("wf", a.workflowId())
                .addValue("skills", writeJson(a.skillIds()))
                .addValue("scopeType", nvl(a.scopeType(), "ALL")).addValue("scopeIds", writeJson(a.scopeIds()))
                .addValue("outputSafety", a.outputSafety() ? "1" : "0")
                .addValue("sort", a.sort());
    }

    private static String writeJson(Object value) {
        try {
            return value == null ? null : MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private static <T> List<T> readList(String json, Class<T> item) {
        if (json == null || json.isBlank()) {
            return new java.util.ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, item));
        } catch (Exception e) {
            return new java.util.ArrayList<>();
        }
    }

    static Long lng(ResultSet rs, String col) throws SQLException {
        Object v = rs.getObject(col);
        return v == null ? null : ((Number) v).longValue();
    }

    static Integer integer(ResultSet rs, String col) throws SQLException {
        Object v = rs.getObject(col);
        return v == null ? null : ((Number) v).intValue();
    }

    static LocalDateTime ldt(ResultSet rs, String col) throws SQLException {
        return rs.getObject(col, LocalDateTime.class);
    }

    private static String nvl(String s, String fallback) {
        return s == null ? fallback : s;
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

