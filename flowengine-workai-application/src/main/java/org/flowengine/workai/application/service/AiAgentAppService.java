package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiAgentSnapshots;
import org.flowengine.workai.application.support.AiChatSink;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Agent;
import org.flowengine.workai.domain.model.ai.AiModels.AgentVersion;
import org.flowengine.workai.domain.model.ai.AiModels.Model;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/** 智能体管理：草稿配置、发布快照、下线、版本回滚、调试对话。 */
@Service
public class AiAgentAppService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,64}$");
    private static final List<String> SCOPE_TYPES = List.of("ALL", "ROLE", "DEPT");

    /** 已发布快照（运行时执行体） */
    public record PublishedAgent(Agent agent, Long versionId) {
    }

    private final AiModelAgentRepository repo;
    private final AiContentRepository contentRepo;
    private final AiChatEngine engine;

    public AiAgentAppService(AiModelAgentRepository repo, AiContentRepository contentRepo, AiChatEngine engine) {
        this.repo = repo;
        this.contentRepo = contentRepo;
        this.engine = engine;
    }

    public List<Map<String, Object>> list(AiContext ctx, String keyword) {
        List<Map<String, Object>> out = new ArrayList<>();
        var counts = repo.countAgentVersionsByAgent(ctx.tenantId());
        for (Agent a : repo.listAgents(ctx.tenantId(), keyword)) {
            Map<String, Object> m = agentView(a);
            m.put("versionCount", counts.getOrDefault(a.id(), 0));
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> get(AiContext ctx, Long id) {
        Agent a = require(ctx.tenantId(), id);
        Map<String, Object> m = agentView(a);
        m.put("versions", versions(ctx, id));
        return m;
    }

    public Map<String, Object> save(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Agent old = id == null ? null : require(tenant, id);
        String code = AiJson.trimStr(body, "code");
        if (code.isEmpty() && old != null) {
            code = old.code();
        }
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new ServiceException("[AI_AGENT_001] 智能体标识需为 2-64 位字母、数字、下划线或短横线");
        }
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 64) {
            throw new ServiceException("[AI_AGENT_002] 智能体名称不能为空且不超过 64 字");
        }
        Agent byCode = repo.findAgentByCode(tenant, code);
        if (byCode != null && (id == null || !byCode.id().equals(id))) {
            throw new ServiceException("[AI_AGENT_003] 智能体标识已存在：" + code);
        }
        Long modelId = AiJson.longVal(body, "modelId");
        if (body.containsKey("modelId") && modelId == null && old != null) {
            modelId = old.modelId();
        }
        if (modelId != null) {
            final Long mid = modelId;
            boolean exists = repo.listModels(tenant, null, null).stream().anyMatch(x -> x.id().equals(mid));
            if (!exists) {
                throw new ServiceException("[AI_AGENT_004] 所选模型不存在或已删除");
            }
        }
        Long workflowId = body.containsKey("workflowId") ? AiJson.longVal(body, "workflowId")
                : old == null ? null : old.workflowId();
        if (workflowId != null && contentRepo.findWorkflow(tenant, workflowId) == null) {
            throw new ServiceException("[AI_AGENT_005] 所选工作流不存在或已删除");
        }
        if (modelId == null && workflowId == null) {
            throw new ServiceException("[AI_AGENT_006] 请为智能体绑定至少一个模型或工作流");
        }
        BigDecimal temperature = AiJson.decimal(body, "temperature", old == null ? new BigDecimal("0.70")
                : old.temperature());
        if (temperature.compareTo(BigDecimal.ZERO) < 0 || temperature.compareTo(new BigDecimal("2")) > 0) {
            throw new ServiceException("[AI_AGENT_007] 温度需在 0 ~ 2 之间");
        }
        int maxTokens = AiJson.intVal(body, "maxTokens", old == null ? 2048 : old.maxTokens());
        if (maxTokens < 100 || maxTokens > 8000) {
            throw new ServiceException("[AI_AGENT_008] 最大输出 Token 需在 100 ~ 8000 之间");
        }
        String scopeType = AiJson.trimStr(body, "scopeType").toUpperCase();
        if (scopeType.isEmpty()) {
            scopeType = old == null ? "ALL" : old.scopeType();
        }
        if (!SCOPE_TYPES.contains(scopeType)) {
            throw new ServiceException("[AI_AGENT_009] 可见范围仅支持 全员(ALL) / 角色(ROLE) / 部门(DEPT)");
        }
        List<String> scopeIds = body.containsKey("scopeIds") ? AiJson.asStrList(body.get("scopeIds"))
                : old == null ? new ArrayList<>() : old.scopeIds();
        if ("ALL".equals(scopeType)) {
            scopeIds = new ArrayList<>();
        } else if (scopeIds.isEmpty()) {
            throw new ServiceException("[AI_AGENT_010] 请选择可见范围对应的角色或部门");
        }
        List<String> toolCodes = body.containsKey("toolCodes") ? AiJson.asStrList(body.get("toolCodes"))
                : old == null ? List.of("*") : old.toolCodes();
        if (toolCodes.isEmpty()) {
            toolCodes = List.of("*");
        }
        List<Long> knowledgeIds = body.containsKey("knowledgeIds") ? AiJson.asLongList(body.get("knowledgeIds"))
                : old == null ? new ArrayList<>() : old.knowledgeIds();
        for (Long kid : knowledgeIds) {
            if (contentRepo.findKnowledge(tenant, kid) == null) {
                throw new ServiceException("[AI_AGENT_011] 所选知识库不存在或已删除");
            }
        }
        List<Long> skillIds = body.containsKey("skillIds") ? AiJson.asLongList(body.get("skillIds"))
                : old == null ? new ArrayList<>() : old.skillIds();
        for (Long sid : skillIds) {
            if (contentRepo.findSkill(tenant, sid) == null) {
                throw new ServiceException("[AI_AGENT_012] 所选技能不存在或已删除");
            }
        }
        String avatar = AiJson.str(body, "avatar", old == null ? "" : old.avatar());
        String description = AiJson.str(body, "description", old == null ? "" : old.description());
        String category = AiJson.str(body, "category", old == null ? "" : old.category());
        String welcome = AiJson.str(body, "welcome", old == null ? "" : old.welcome());
        List<String> suggestions = body.containsKey("suggestions") ? AiJson.asStrList(body.get("suggestions"))
                : old == null ? new ArrayList<>() : old.suggestions();
        String systemPrompt = AiJson.str(body, "systemPrompt", old == null ? "" : old.systemPrompt());
        boolean outputSafety = AiJson.boolVal(body, "outputSafety", old == null || old.outputSafety());
        Long promptId = AiJson.longVal(body, "promptId");
        if (promptId != null) {
            int promptVersion = AiJson.intVal(body, "promptVersion", 0);
            systemPrompt = resolvePrompt(tenant, promptId, promptVersion);
        }
        Agent a = new Agent(id, code, name, AiRules.truncate(avatar, 200), AiRules.truncate(description, 1000),
                AiRules.truncate(category, 32), AiRules.truncate(welcome, 1000),
                limitList(suggestions, 6, 120), AiRules.truncate(systemPrompt, 12000), modelId, temperature, maxTokens,
                limitList(toolCodes, 100, 64), knowledgeIds, workflowId, skillIds, scopeType, scopeIds, outputSafety,
                old == null ? "DRAFT" : old.status(), old == null ? null : old.publishedVersionId(),
                old == null ? 0 : old.publishedVersion(), old == null ? 0 : old.sort());
        Agent saved = old == null ? repo.insertAgent(tenant, ctx.userId(), a)
                : (repo.updateAgent(tenant, ctx.userId(), a) > 0 ? a : null);
        if (saved == null) {
            throw new ServiceException("[AI_AGENT_013] 保存失败，智能体不存在或已删除");
        }
        return agentView(require(tenant, saved.id()));
    }

    public void delete(AiContext ctx, Long id) {
        if (repo.deleteAgent(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_AGENT_014] 智能体不存在或已删除");
        }
    }

    public Map<String, Object> publish(AiContext ctx, Long id, String note) {
        String tenant = ctx.tenantId();
        Agent a = require(tenant, id);
        if (a.modelId() == null && a.workflowId() == null) {
            throw new ServiceException("[AI_AGENT_006] 请先为智能体绑定模型或工作流");
        }
        int versionNo = a.publishedVersion() + 1;
        String snapshot = AiAgentSnapshots.toSnapshot(a);
        AgentVersion v = repo.insertAgentVersion(tenant, ctx.userId(), id, versionNo, snapshot,
                AiRules.truncate(note == null ? "" : note.trim(), 200));
        repo.updateAgentPublished(tenant, ctx.userId(), id, versionNo, v.id());
        return versionView(v);
    }

    public Map<String, Object> offline(AiContext ctx, Long id) {
        String tenant = ctx.tenantId();
        Agent a = require(tenant, id);
        if ("PUBLISHED".equals(a.status())) {
            repo.updateAgentStatus(tenant, ctx.userId(), id, "OFFLINE");
        }
        return agentView(require(tenant, id));
    }

    public Map<String, Object> rollback(AiContext ctx, Long id, Long versionId) {
        String tenant = ctx.tenantId();
        Agent current = require(tenant, id);
        AgentVersion v = repo.findAgentVersion(tenant, versionId);
        if (v == null || !id.equals(v.agentId())) {
            throw new ServiceException("[AI_AGENT_015] 版本不存在");
        }
        Agent snap = AiAgentSnapshots.fromSnapshot(v.snapshotJson(), id, v.id());
        Agent restored = new Agent(id, current.code(), snap.name(), snap.avatar(), snap.description(), snap.category(),
                snap.welcome(), snap.suggestions(), snap.systemPrompt(), snap.modelId(), snap.temperature(),
                snap.maxTokens(), snap.toolCodes(), snap.knowledgeIds(), snap.workflowId(), snap.skillIds(),
                snap.scopeType(), snap.scopeIds(), snap.outputSafety(), "PUBLISHED", v.id(), v.versionNo(), current.sort());
        if (repo.updateAgent(tenant, ctx.userId(), restored) == 0) {
            throw new ServiceException("[AI_AGENT_014] 智能体不存在或已删除");
        }
        repo.updateAgentPublished(tenant, ctx.userId(), id, v.versionNo(), v.id());
        return agentView(require(tenant, id));
    }

    public List<Map<String, Object>> versions(AiContext ctx, Long id) {
        return repo.listAgentVersions(ctx.tenantId(), id).stream().map(AiAgentAppService::versionView).toList();
    }

    public AiChatEngine.ChatResult debug(AiContext ctx, Long id, Map<String, Object> body, AiChatSink sink) {
        String tenant = ctx.tenantId();
        Agent draft = require(tenant, id);
        String content = AiJson.trimStr(body, "content");
        if (content.isEmpty()) {
            throw new ServiceException("[AI_AGENT_016] 请输入调试内容");
        }
        if (content.length() > 8000) {
            throw new ServiceException("[AI_AGENT_017] 调试内容不能超过 8000 字");
        }
        boolean draftFlag = AiJson.boolVal(body, "draft", true);
        Agent target = draft;
        Long versionId = null;
        if (!draftFlag) {
            if (draft.publishedVersionId() == null) {
                throw new ServiceException("[AI_AGENT_018] 该智能体尚未发布，无法调试已发布版本");
            }
            AgentVersion v = repo.findAgentVersion(tenant, draft.publishedVersionId());
            if (v == null) {
                throw new ServiceException("[AI_AGENT_018] 已发布版本不存在，请重新发布");
            }
            target = AiAgentSnapshots.fromSnapshot(v.snapshotJson(), id, v.id());
            versionId = v.id();
        }
        List<String> images = AiJson.asStrList(body.get("images"));
        if (images.size() > 4) {
            throw new ServiceException("[AI_AGENT_019] 图片附件最多 4 张");
        }
        return engine.chat(ctx, target, versionId, null, null, List.of(), content, images, "DEBUG", null, sink);
    }

    /** 解析已发布智能体快照；未发布/已下线返回 null */
    public PublishedAgent published(String tenantId, Long agentId) {
        Agent a = repo.findAgent(tenantId, agentId);
        if (a == null || !"PUBLISHED".equals(a.status()) || a.publishedVersionId() == null) {
            return null;
        }
        AgentVersion v = repo.findAgentVersion(tenantId, a.publishedVersionId());
        if (v == null) {
            return null;
        }
        return new PublishedAgent(AiAgentSnapshots.fromSnapshot(v.snapshotJson(), a.id(), v.id()), v.id());
    }

    /** 按指定版本解析快照（评测历史版本对比用；必须属于该智能体） */
    public PublishedAgent version(String tenantId, Long agentId, Long versionId) {
        Agent a = repo.findAgent(tenantId, agentId);
        if (a == null) {
            return null;
        }
        AgentVersion v = repo.findAgentVersion(tenantId, versionId);
        if (v == null || !agentId.equals(v.agentId())) {
            throw new ServiceException("[AI_AGENT_015] 版本不存在或不属于当前智能体");
        }
        return new PublishedAgent(AiAgentSnapshots.fromSnapshot(v.snapshotJson(), a.id(), v.id()), v.id());
    }

    /** 解析提示词固定引用：复制所选版本内容到智能体 systemPrompt，发布时再固化到快照。 */
    private String resolvePrompt(String tenant, Long promptId, int versionNo) {
        var p = contentRepo.findPrompt(tenant, promptId);
        if (p == null) {
            throw new ServiceException("[AI_AGENT_015] 所选提示词不存在或已删除");
        }
        int target = versionNo > 0 ? versionNo : p.currentVersion();
        if (target <= 0) {
            throw new ServiceException("[AI_AGENT_016] 所选提示词尚未发布版本，请先发布版本");
        }
        var v = contentRepo.findPromptVersion(tenant, promptId, target);
        if (v == null) {
            throw new ServiceException("[AI_AGENT_017] 提示词版本不存在：" + target);
        }
        return AiRules.truncate(v.content(), 12000);
    }

    private Agent require(String tenantId, Long id) {
        Agent a = repo.findAgent(tenantId, id);
        if (a == null) {
            throw new ServiceException("[AI_AGENT_014] 智能体不存在或已删除");
        }
        return a;
    }

    private static List<String> limitList(List<String> list, int maxSize, int maxLen) {
        List<String> out = new ArrayList<>();
        for (String s : list) {
            if (out.size() >= maxSize) {
                break;
            }
            if (s != null && !s.isBlank()) {
                out.add(AiRules.truncate(s.trim(), maxLen));
            }
        }
        return out;
    }

    static Map<String, Object> versionView(AgentVersion v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(v.id()));
        m.put("agentId", String.valueOf(v.agentId()));
        m.put("versionNo", v.versionNo());
        m.put("publishNote", v.publishNote());
        m.put("createTime", v.createTime());
        return m;
    }

    static Map<String, Object> agentView(Agent a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(a.id()));
        m.put("code", a.code());
        m.put("name", a.name());
        m.put("avatar", a.avatar());
        m.put("description", a.description());
        m.put("category", a.category());
        m.put("welcome", a.welcome());
        m.put("suggestions", a.suggestions());
        m.put("systemPrompt", a.systemPrompt());
        m.put("modelId", a.modelId() == null ? null : String.valueOf(a.modelId()));
        m.put("temperature", a.temperature());
        m.put("maxTokens", a.maxTokens());
        m.put("toolCodes", a.toolCodes());
        m.put("knowledgeIds", a.knowledgeIds() == null ? List.of()
                : a.knowledgeIds().stream().map(String::valueOf).toList());
        m.put("workflowId", a.workflowId() == null ? null : String.valueOf(a.workflowId()));
        m.put("skillIds", a.skillIds() == null ? List.of() : a.skillIds().stream().map(String::valueOf).toList());
        m.put("scopeType", a.scopeType());
        m.put("scopeIds", a.scopeIds());
        m.put("outputSafety", a.outputSafety());
        m.put("status", a.status());
        m.put("publishedVersionId", a.publishedVersionId() == null ? null : String.valueOf(a.publishedVersionId()));
        m.put("publishedVersion", a.publishedVersion());
        m.put("sort", a.sort());
        return m;
    }

    /** 租户下全部智能体（含草稿/下线），供员工侧按范围过滤 */
    public List<Agent> allAgents(String tenantId) {
        return repo.listAgents(tenantId, null);
    }

    /** 校验智能体已发布且在用户可见范围内 */
    public Agent requirePublishedForUser(String tenantId, Long agentId, Set<Long> roles, String dept) {
        Agent a = repo.findAgent(tenantId, agentId);
        if (a == null || !"PUBLISHED".equals(a.status()) || a.publishedVersionId() == null) {
            throw new ServiceException("[AI_CHAT_007] 智能体未发布或已下线");
        }
        String scope = a.scopeType() == null ? "ALL" : a.scopeType();
        boolean ok = "ALL".equals(scope);
        List<String> ids = a.scopeIds() == null ? List.of() : a.scopeIds();
        if ("ROLE".equals(scope)) {
            ok = ids.stream().map(AiIds::parseLong).anyMatch(v -> v != null && roles.contains(v));
        } else if ("DEPT".equals(scope)) {
            ok = dept != null && ids.contains(dept);
        }
        if (!ok) {
            throw new ServiceException("[AI_CHAT_011] 当前账号无权使用该智能体");
        }
        return a;
    }

    /** 给模型下拉等场景复用：查询所有可用模型简要信息 */
    public List<Model> allModels(AiContext ctx) {
        return repo.listModels(ctx.tenantId(), null, null);
    }
}