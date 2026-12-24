package org.flowengine.workai.application.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.AclRule;
import org.flowengine.workai.domain.model.ai.AiModels.Agent;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilitySetting;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/** 能力与权限：工具目录（启停/审批模式/试调用）与调用权限 ACL 规则。 */
@Service
public class AiCapabilityAppService {

    private static final List<String> SUBJECT_TYPES = List.of("ALL", "ROLE", "DEPT", "POSITION", "USER");
    private static final List<String> EFFECTS = List.of("ALLOW", "DENY");
    private static final List<String> APPROVAL_MODES = List.of("INHERIT", "ALWAYS", "DIRECT");

    private final AiModelAgentRepository repo;
    private final AiCapabilityExecutor executor;

    public AiCapabilityAppService(AiModelAgentRepository repo, AiCapabilityExecutor executor) {
        this.repo = repo;
        this.executor = executor;
    }

    public List<Map<String, Object>> list(AiContext ctx) {
        List<Agent> agents = repo.listAgents(ctx.tenantId(), null);
        List<AclRule> rules = repo.listAclRules(ctx.tenantId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (AiCapabilityExecutor.ToolMeta t : executor.listTools(ctx.tenantId())) {
            long bound = agents.stream().filter(a -> {
                List<String> codes = a.toolCodes();
                return codes == null || codes.isEmpty() || codes.contains("*") || codes.contains(t.code());
            }).count();
            long allow = rules.stream().filter(r -> toolRuleMatches(r, t.code()) && "ALLOW".equalsIgnoreCase(r.effect()))
                    .count();
            long deny = rules.stream().filter(r -> toolRuleMatches(r, t.code()) && "DENY".equalsIgnoreCase(r.effect()))
                    .count();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", t.code());
            m.put("name", t.name());
            m.put("description", t.description());
            m.put("category", t.category());
            m.put("sideEffect", t.sideEffect());
            m.put("schema", t.schema());
            m.put("enabled", t.enabled());
            m.put("approvalMode", t.approvalMode());
            m.put("requiresApproval", t.requiresApproval());
            m.put("agentCount", bound);
            m.put("aclAllowCount", allow);
            m.put("aclDenyCount", deny);
            out.add(m);
        }
        return out;
    }

    private static boolean toolRuleMatches(AclRule r, String code) {
        return "*".equals(r.toolCode()) || code.equalsIgnoreCase(r.toolCode());
    }

    /** 授权对象候选（角色/部门/岗位/用户），供权限配置下拉选择。 */
    public List<Map<String, Object>> subjectOptions(AiContext ctx, String subjectType) {
        String type = subjectType == null ? "" : subjectType.trim().toUpperCase();
        if (!List.of("ROLE", "DEPT", "POSITION", "USER").contains(type)) {
            return List.of();
        }
        return repo.listAclSubjectOptions(ctx.tenantId(), type);
    }

    public Map<String, Object> updateSetting(AiContext ctx, Map<String, Object> body) {
        String code = AiJson.trimStr(body, "code");
        if (executor.findTool(ctx.tenantId(), code) == null) {
            throw new ServiceException("[AI_CAP_003] 工具不存在：" + code);
        }
        boolean enabled = AiJson.boolVal(body, "enabled", true);
        String mode = AiJson.trimStr(body, "approvalMode").toUpperCase();
        if (mode.isEmpty()) {
            mode = "INHERIT";
        }
        if (!APPROVAL_MODES.contains(mode)) {
            throw new ServiceException("[AI_CAP_001] 审批模式仅支持 INHERIT / ALWAYS / DIRECT");
        }
        String remark = AiRules.truncate(AiJson.trimStr(body, "remark"), 300);
        repo.upsertCapabilitySetting(ctx.tenantId(), ctx.userId(), new CapabilitySetting(code, enabled, mode, remark));
        AiCapabilityExecutor.ToolMeta t = executor.findTool(ctx.tenantId(), code);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", t.code());
        m.put("enabled", t.enabled());
        m.put("approvalMode", t.approvalMode());
        m.put("requiresApproval", t.requiresApproval());
        return m;
    }

    public Map<String, Object> testInvoke(AiContext ctx, Map<String, Object> body) {
        String code = AiJson.trimStr(body, "code");
        Map<String, Object> args = argsOf(body.get("args"));
        boolean confirm = AiJson.boolVal(body, "confirm", false);
        CapabilityContext cctx = new CapabilityContext(ctx.tenantId(), ctx.userId(), ctx.deptId(), true, ctx.ip(),
                null, null, null);
        AiCapabilityExecutor.Outcome outcome = executor.testInvoke(cctx, code, args, confirm);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", outcome.status());
        m.put("success", outcome.success());
        m.put("text", outcome.text());
        m.put("result", outcome.resultJson() == null ? null : AiJson.map(outcome.resultJson()));
        if (outcome.resultJson() != null && m.get("result") instanceof Map<?, ?> mm && mm.isEmpty()) {
            m.put("result", outcome.resultJson());
        }
        m.put("durationMs", outcome.durationMs());
        return m;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> argsOf(Object raw) {
        if (raw == null) {
            return new LinkedHashMap<>();
        }
        if (raw instanceof Map<?, ?> m) {
            return (Map<String, Object>) m;
        }
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> parsed = AiJson.map(s);
        if (parsed.isEmpty() && !"{}".equals(s)) {
            throw new ServiceException("[AI_CAP_007] 调用参数需为合法的 JSON 对象");
        }
        return parsed;
    }

    // ---- ACL ----
    public List<Map<String, Object>> aclRules(AiContext ctx) {
        return repo.listAclRules(ctx.tenantId()).stream().map(AiCapabilityAppService::aclView).toList();
    }

    public Map<String, Object> saveAcl(AiContext ctx, Long id, Map<String, Object> body) {
        String subjectType = AiJson.trimStr(body, "subjectType").toUpperCase();
        if (!SUBJECT_TYPES.contains(subjectType)) {
            throw new ServiceException("[AI_CAP_008] 授权对象仅支持 全员(ALL) / 角色(ROLE) / 部门(DEPT) / 岗位(POSITION) / 用户(USER)");
        }
        String subjectId = AiJson.trimStr(body, "subjectId");
        if ("ALL".equals(subjectType)) {
            subjectId = "";
        } else {
            Long parsed = AiIds.parseLong(subjectId);
            if (parsed == null) {
                throw new ServiceException("[AI_CAP_009] 请填写有效的角色/部门/岗位/用户 ID");
            }
            subjectId = String.valueOf(parsed);
        }
        String toolCode = AiJson.trimStr(body, "toolCode");
        if (toolCode.isEmpty()) {
            toolCode = "*";
        }
        if (!"*".equals(toolCode) && executor.findTool(ctx.tenantId(), toolCode) == null) {
            throw new ServiceException("[AI_CAP_003] 工具不存在：" + toolCode);
        }
        String effect = AiJson.trimStr(body, "effect").toUpperCase();
        if (!EFFECTS.contains(effect)) {
            throw new ServiceException("[AI_CAP_010] 规则效果仅支持 ALLOW / DENY");
        }
        String remark = AiRules.truncate(AiJson.trimStr(body, "remark"), 300);
        AclRule rule = new AclRule(id, subjectType, subjectId, toolCode, effect, remark);
        if (id == null) {
            return aclView(repo.insertAclRule(ctx.tenantId(), ctx.userId(), rule));
        }
        if (repo.findAclRule(ctx.tenantId(), id) == null) {
            throw new ServiceException("[AI_CAP_011] 规则不存在或已删除");
        }
        repo.updateAclRule(ctx.tenantId(), ctx.userId(), rule);
        return aclView(repo.findAclRule(ctx.tenantId(), id));
    }

    public void deleteAcl(AiContext ctx, Long id) {
        if (repo.deleteAclRule(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_CAP_011] 规则不存在或已删除");
        }
    }

    public Map<String, Object> checkAcl(AiContext ctx, Map<String, Object> body) {
        String subjectType = AiJson.trimStr(body, "subjectType").toUpperCase();
        String subjectId = AiJson.trimStr(body, "subjectId");
        String toolCode = AiJson.trimStr(body, "toolCode");
        return executor.checkAccess(ctx.tenantId(), subjectType, subjectId, toolCode);
    }

    static Map<String, Object> aclView(AclRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(r.id()));
        m.put("subjectType", r.subjectType());
        m.put("subjectId", r.subjectId());
        m.put("toolCode", r.toolCode());
        m.put("effect", r.effect());
        m.put("remark", r.remark());
        return m;
    }
}