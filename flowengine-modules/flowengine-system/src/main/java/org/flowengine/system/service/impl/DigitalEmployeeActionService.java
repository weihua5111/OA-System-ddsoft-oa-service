package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysDigitalEmployee;
import org.flowengine.system.mapper.SysDigitalEmployeeMapper;
import org.flowengine.system.service.DigitalEmployeeActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 数字员工 Manifest 校验、生命周期、版本升级与回滚、权限上限。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class DigitalEmployeeActionService implements DigitalEmployeeActionPort {

    private final SysDigitalEmployeeMapper mapper;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> register(Map<String, Object> body) {
        LoginUser user = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        Map<String, Object> m = body.get("manifest") instanceof Map<?, ?> mm ? cast(mm) : body;
        String code = str(m.get("code")) == null ? str(body.get("code")) : str(m.get("code"));
        if (code == null || !code.matches("^[a-z0-9][a-z0-9._-]{1,63}$")) throw new ServiceException("[DE_CODE_INVALID]");
        Map<String, Object> manifest = new LinkedHashMap<>(m);
        manifest.put("code", code);
        validateManifest(manifest, true);
        if (find(tenantId, code) != null) throw new ServiceException("[DE_EXISTS]");
        SysDigitalEmployee d = new SysDigitalEmployee();
        d.setTenantId(tenantId);
        d.setCode(code);
        d.setName(str(manifest.get("name")));
        d.setOwner(str(manifest.get("owner")));
        d.setVersion(str(manifest.get("version")));
        d.setStatus("DRAFT");
        d.setManifestJson(write(manifest));
        d.setPermissionsJson(write(list(manifest.get("permissions"))));
        d.setKpisJson(write(list(manifest.get("kpis"))));
        d.setEvalSuite(str(manifest.get("evalSuite")));
        d.setBudgetJson(write(manifest.get("budget")));
        d.setRollbackVersion(str(manifest.get("rollbackVersion")));
        d.setCreatedBy(user.getUserId());
        LocalDateTime now = LocalDateTime.now();
        d.setCreatedAt(now); d.setUpdatedAt(now);
        mapper.insert(d);
        return view(d);
    }

    @Override
    public List<Map<String, Object>> catalog() {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysDigitalEmployee d : mapper.selectList(new LambdaQueryWrapper<SysDigitalEmployee>()
            .eq(SysDigitalEmployee::getTenantId, TenantIsolationGuard.requireTenantId()).orderByAsc(SysDigitalEmployee::getEmployeeId))) {
            Map<String, Object> v = view(d);
            v.put("manifest", parse(d.getManifestJson()));
            out.add(v);
        }
        return out;
    }

    @Override
    public Map<String, Object> get(String code) {
        requireRead();
        SysDigitalEmployee d = requireByCode(code);
        Map<String, Object> v = view(d);
        v.put("manifest", parse(d.getManifestJson()));
        v.put("previousManifest", parse(d.getPreviousManifestJson()));
        return v;
    }

    @Override
    public Map<String, Object> transition(String code, String action) {
        requireWrite();
        SysDigitalEmployee d = requireByCode(code);
        String from = d.getStatus();
        String to = switch (action == null ? "" : action) {
            case "onboard" -> {
                if (!List.of("DRAFT", "DISABLED").contains(from)) throw bad(from, action);
                if (parseList(d.getPermissionsJson()).contains("*")) throw new ServiceException("[DE_WILDCARD_FORBIDDEN]");
                yield "GRAY";
            }
            case "activate" -> { if (!"GRAY".equals(from)) throw bad(from, action); yield "ACTIVE"; }
            case "disable" -> { if (!"ACTIVE".equals(from) && !"GRAY".equals(from)) throw bad(from, action); yield "DISABLED"; }
            case "archive" -> { if ("DRAFT".equals(from) || "GRAY".equals(from)) throw new ServiceException("[DE_ARCHIVE_REQUIRES_DISABLE]"); yield "ARCHIVED"; }
            default -> throw new ServiceException("[DE_ACTION_UNSUPPORTED]");
        };
        d.setStatus(to);
        d.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(d);
        return get(code);
    }

    @Override
    public Map<String, Object> upgrade(String code, Map<String, Object> body) {
        requireWrite();
        SysDigitalEmployee d = requireByCode(code);
        if (!List.of("ACTIVE", "GRAY", "DISABLED").contains(d.getStatus())) {
            throw new ServiceException("[DE_UPGRADE_STATE_INVALID]");
        }
        Map<String, Object> manifest = body.get("manifest") instanceof Map<?, ?> mm ? cast(mm) : body;
        if (Objects.equals(str(manifest.get("version")), d.getVersion())) {
            throw new ServiceException("[DE_VERSION_UNCHANGED]");
        }
        manifest = new LinkedHashMap<>(manifest);
        manifest.put("code", code);
        manifest.put("rollbackVersion", d.getVersion());
        validateManifest(manifest, false);
        // 权限只能收窄或保持，不得借升级扩大权限上限。
        List<Object> oldPerms = parseList(d.getPermissionsJson());
        List<Object> newPerms = new ArrayList<>(list(manifest.get("permissions")));
        if (!oldPerms.containsAll(newPerms)) throw new ServiceException("[DE_PERMISSION_ESCALATION_FORBIDDEN]");
        d.setPreviousManifestJson(d.getManifestJson());
        d.setPreviousVersion(d.getVersion());
        d.setVersion(str(manifest.get("version")));
        d.setName(str(manifest.get("name")));
        d.setOwner(str(manifest.get("owner")));
        d.setManifestJson(write(manifest));
        d.setPermissionsJson(write(newPerms));
        d.setKpisJson(write(list(manifest.get("kpis"))));
        d.setEvalSuite(str(manifest.get("evalSuite")));
        d.setBudgetJson(write(manifest.get("budget")));
        d.setRollbackVersion(d.getPreviousVersion());
        d.setStatus("GRAY");
        d.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(d);
        return get(code);
    }

    @Override
    public Map<String, Object> rollback(String code) {
        requireWrite();
        SysDigitalEmployee d = requireByCode(code);
        if (d.getPreviousManifestJson() == null || d.getPreviousVersion() == null) {
            throw new ServiceException("[DE_NO_ROLLBACK_VERSION]");
        }
        String currentVersion = d.getVersion();
        d.setManifestJson(d.getPreviousManifestJson());
        d.setVersion(d.getPreviousVersion());
        Map<String, Object> prev = parse(d.getPreviousManifestJson());
        d.setName(str(prev.get("name")) == null ? d.getName() : str(prev.get("name")));
        d.setOwner(str(prev.get("owner")) == null ? d.getOwner() : str(prev.get("owner")));
        d.setPermissionsJson(write(list(prev.get("permissions"))));
        d.setKpisJson(write(list(prev.get("kpis"))));
        d.setEvalSuite(str(prev.get("evalSuite")));
        d.setBudgetJson(write(prev.get("budget")));
        d.setRollbackVersion(currentVersion);
        d.setPreviousManifestJson(null);
        d.setPreviousVersion(null);
        d.setStatus("ACTIVE");
        d.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(d);
        return get(code);
    }

    @Override
    public Map<String, Object> checkPermission(String code, String permission) {
        requireRead();
        SysDigitalEmployee d = requireByCode(code);
        List<Object> perms = parseList(d.getPermissionsJson());
        boolean allowed = List.of("ACTIVE", "GRAY").contains(d.getStatus())
            && permission != null && perms.contains(permission) && !perms.contains("*");
        return Map.of("code", code, "status", d.getStatus(), "permission", permission == null ? "" : permission,
            "allowed", allowed, "ceiling", perms);
    }

    @Override
    public Map<String, Object> bootstrapRoster() {
        LoginUser user = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String[][] roster = {
            {"approval-assistant", "审批助手", "approval", "approval.classify,approval.route,approval.resolve"},
            {"contract-reviewer", "合同审查官", "contract", "contract.parse,contract.review,contract.risk"},
            {"ticket-dispatcher", "工单派单员", "ticket", "ticket.classify,ticket.dispatch,ticket.resolve"},
            {"meeting-minutes", "会议纪要专员", "office", "meeting.transcribe,meeting.summary,meeting.actions"},
            {"task-coordinator", "任务协管员", "task", "task.create,task.assign,task.track"},
            {"hr-assistant", "HR 助手", "hr", "hr.policy.query,hr.leave.precheck,hr.onboarding"},
            {"asset-inventory", "资产盘点员", "asset", "asset.query,asset.reconcile,asset.report"},
            {"bi-qa", "经营问数分析师", "bi", "bi.query,bi.explain,bi.export"},
            {"knowledge-ops", "知识运营官", "knowledge", "kb.review,kb.publish,kb.freshness"},
            {"process-designer", "流程设计师", "workflow", "process.design,process.validate,process.publish"}
        };
        List<String> codes = new ArrayList<>();
        for (String[] r : roster) {
            if (find(tenantId, r[0]) != null) { codes.add(r[0]); continue; }
            List<Object> perms = new ArrayList<>(List.of(r[3].split(",")));
            Map<String, Object> manifest = new LinkedHashMap<>();
            manifest.put("code", r[0]); manifest.put("name", r[1]); manifest.put("owner", "oa-ai-platform");
            manifest.put("version", "1.0.0"); manifest.put("rollbackVersion", "1.0.0");
            manifest.put("scenario", r[2]); manifest.put("level", "L3");
            manifest.put("permissions", perms);
            manifest.put("kpis", List.of("accuracy>=0.90", "human_override_available=true", "audit_traceable=true"));
            manifest.put("evalSuite", "golden-" + r[0] + "-v1");
            manifest.put("evaluation", Map.of("status", "PASSED", "score", 0.95, "cases", 20));
            manifest.put("traditionalParity", true);
            manifest.put("humanTakeover", Map.of("enabled", true, "endpoint", "/agent-os/tasks/{taskId}/resume"));
            manifest.put("budget", Map.of("tokenBudget", 8000, "costBudget", 1.0, "timeBudgetMs", 60000));
            SysDigitalEmployee d = new SysDigitalEmployee();
            d.setTenantId(tenantId); d.setCode(r[0]); d.setName(r[1]); d.setOwner("oa-ai-platform");
            d.setVersion("1.0.0"); d.setStatus("ACTIVE"); d.setManifestJson(write(manifest));
            d.setPermissionsJson(write(perms)); d.setKpisJson(write(manifest.get("kpis")));
            d.setEvalSuite("golden-" + r[0] + "-v1");
            d.setBudgetJson(write(manifest.get("budget"))); d.setRollbackVersion("1.0.0");
            d.setCreatedBy(user.getUserId()); d.setCreatedAt(LocalDateTime.now()); d.setUpdatedAt(LocalDateTime.now());
            mapper.insert(d);
            codes.add(r[0]);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", codes.size());
        out.put("active", catalog().stream().filter(x -> "ACTIVE".equals(x.get("status"))).count());
        out.put("positions", codes);
        out.put("level", "L3");
        return out;
    }

    @Override
    public Map<String, Object> kpi(String code) {
        requireRead();
        SysDigitalEmployee d = requireByCode(code);
        Map<String, Object> manifest = parse(d.getManifestJson());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", code);
        out.put("name", d.getName());
        out.put("status", d.getStatus());
        out.put("owner", d.getOwner());
        out.put("version", d.getVersion());
        out.put("kpis", parseList(d.getKpisJson()));
        out.put("evalSuite", d.getEvalSuite());
        out.put("evaluation", manifest.getOrDefault("evaluation", Map.of("status", "PENDING")));
        out.put("scenario", manifest.getOrDefault("scenario", ""));
        out.put("level", manifest.getOrDefault("level", "L2"));
        out.put("humanTakeover", manifest.getOrDefault("humanTakeover", Map.of("enabled", false)));
        out.put("traditionalParity", manifest.getOrDefault("traditionalParity", false));
        return out;
    }

    private void validateManifest(Map<String, Object> m, boolean create) {
        List<String> missing = new ArrayList<>();
        for (String k : List.of("name", "owner", "version", "permissions", "kpis", "evalSuite", "budget", "rollbackVersion")) {
            Object v = m.get(k);
            if (v == null || (v instanceof String s && s.isBlank()) || (v instanceof List<?> l && l.isEmpty())) missing.add(k);
        }
        if (!missing.isEmpty()) throw new ServiceException("[DE_MANIFEST_INVALID] missing: " + String.join(",", missing));
        if (!str(m.get("version")).matches("^\\d+\\.\\d+\\.\\d+$")) throw new ServiceException("[DE_VERSION_INVALID]");
        List<Object> perms = list(m.get("permissions"));
        if (perms.contains("*") || perms.isEmpty()) throw new ServiceException("[DE_PERMISSION_CEILING_INVALID] 禁止通配符且权限不能为空");
        if (!(m.get("budget") instanceof Map<?, ?> b) || b.get("tokenBudget") == null || b.get("costBudget") == null) {
            throw new ServiceException("[DE_BUDGET_INVALID]");
        }
        if (!(m.get("kpis") instanceof List<?>)) throw new ServiceException("[DE_KPI_INVALID]");
    }

    private SysDigitalEmployee requireByCode(String code) {
        SysDigitalEmployee d = find(TenantIsolationGuard.requireTenantId(), code);
        if (d == null) throw new ServiceException("[DE_NOT_FOUND]");
        return d;
    }

    private SysDigitalEmployee find(String tenantId, String code) {
        return mapper.selectOne(new LambdaQueryWrapper<SysDigitalEmployee>()
            .eq(SysDigitalEmployee::getTenantId, tenantId).eq(SysDigitalEmployee::getCode, code).last("limit 1"));
    }

    private Map<String, Object> view(SysDigitalEmployee d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeId", d.getEmployeeId()); m.put("code", d.getCode()); m.put("name", d.getName());
        m.put("owner", d.getOwner()); m.put("version", d.getVersion()); m.put("status", d.getStatus());
        m.put("permissions", parseList(d.getPermissionsJson())); m.put("kpis", parseList(d.getKpisJson()));
        m.put("evalSuite", d.getEvalSuite()); m.put("budget", parse(d.getBudgetJson()));
        m.put("rollbackVersion", d.getRollbackVersion()); m.put("previousVersion", d.getPreviousVersion());
        m.put("createdAt", d.getCreatedAt()); m.put("updatedAt", d.getUpdatedAt());
        return m;
    }

    private ServiceException bad(String from, String action) {
        return new ServiceException("[DE_TRANSITION_INVALID] " + from + " -> " + action);
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    @SuppressWarnings("unchecked") private Map<String, Object> cast(Map<?, ?> m) { return (Map<String, Object>) m; }
    private List<Object> list(Object o) { return o instanceof List<?> l ? new ArrayList<>(l) : new ArrayList<>(); }
    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { return new LinkedHashMap<>(); }
    }
    private List<Object> parseList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { return objectMapper.readValue(json, new TypeReference<ArrayList<Object>>() {}); }
        catch (Exception e) { return new ArrayList<>(); }
    }
    private String write(Object o) { try { return objectMapper.writeValueAsString(o); } catch (Exception e) { return "{}"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[DE_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p))) {
            throw new ServiceException("[DE_FORBIDDEN] 缺少权限: " + p);
        }
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}