package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysUiSchemaView;
import org.flowengine.system.mapper.SysUiSchemaViewMapper;
import org.flowengine.system.service.UiSchemaActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

/** 声明式 UI Schema：组件白名单、Action/Policy 绑定、恶意注入拦截、固定与安全分享。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class UiSchemaActionService implements UiSchemaActionPort {
    private static final SecureRandom RND = new SecureRandom();
    private static final Set<String> COMPONENTS = Set.of("page", "section", "card", "stat", "table", "form", "input", "select", "button", "text", "tabs", "chart");
    private static final Set<String> ACTIONS = Set.of("agent.task.create", "knowledge.search", "knowledge.ask", "model.invoke", "digitalEmployee.list", "memory.search", "workflow.run", "task.query", "none");
    private static final Set<String> FORBIDDEN_KEYS = Set.of("html", "innerHTML", "dangerouslySetInnerHTML", "srcDoc", "iframe");
    private static final java.util.regex.Pattern DANGEROUS = java.util.regex.Pattern.compile("(?i)(<script|javascript:|onerror\\s*=|onload\\s*=|data:text/html|vbscript:|<iframe|https?://)");
    private final SysUiSchemaViewMapper mapper;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> validateSchema(Map<String, Object> schema) {
        requireRead();
        List<String> errors = validate(schema, "root");
        return Map.of("valid", errors.isEmpty(), "errors", errors, "componentWhitelist", COMPONENTS, "actionWhitelist", ACTIONS);
    }

    @Override
    public Map<String, Object> generate(String intent, String taskType) {
        requireRead();
        if (intent == null || intent.isBlank()) throw new ServiceException("[UI_INTENT_REQUIRED]");
        if (DANGEROUS.matcher(intent).find()) throw new ServiceException("[UI_MALICIOUS_INPUT]");
        String tt = taskType == null ? "generic" : taskType.toLowerCase();
        List<Map<String, Object>> children = new ArrayList<>();
        children.add(Map.of("component", "section", "title", "AI 工作台", "children", List.of(
            Map.of("component", "stat", "label", "任务类型", "value", tt),
            Map.of("component", "stat", "label", "意图", "value", intent.length() > 60 ? intent.substring(0, 60) : intent),
            Map.of("component", "button", "label", "交给智能体执行", "action", "agent.task.create",
                "payload", Map.of("taskType", tt, "goal", intent)))));
        children.add(Map.of("component", "section", "title", "传统页面回退", "children", List.of(
            Map.of("component", "button", "label", "打开经典页面", "action", "none", "fallbackRoute", "/workai/legacy"))));
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("component", "page"); schema.put("title", "AI 原生工作台");
        schema.put("children", children);
        schema.put("fallbackRoute", "/workai/legacy");
        List<String> errors = validate(schema, "root");
        if (!errors.isEmpty()) throw new ServiceException("[UI_SCHEMA_INVALID] " + errors);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("schema", schema); out.put("renderMode", "stream"); out.put("chunks", List.of("page", "sections", "actions", "done"));
        out.put("whitelistBound", true); out.put("actionBound", true); out.put("fallbackRoute", "/workai/legacy");
        return out;
    }

    @Override
    public Map<String, Object> save(String name, Map<String, Object> schema, boolean publish) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (name == null || name.isBlank()) throw new ServiceException("[UI_NAME_REQUIRED]");
        List<String> errors = validate(schema, "root");
        if (!errors.isEmpty()) throw new ServiceException("[UI_SCHEMA_INVALID] " + errors);
        SysUiSchemaView v = new SysUiSchemaView();
        v.setTenantId(tenantId); v.setName(name); v.setSchemaJson(write(schema)); v.setVersion(1);
        v.setStatus(publish ? "PUBLISHED" : "DRAFT"); v.setOwner(u.getUserId()); v.setPinned(false);
        v.setInvalidated(false); v.setFallbackRoute(str(schema.get("fallbackRoute")) == null ? "/workai/legacy" : str(schema.get("fallbackRoute")));
        LocalDateTime now = LocalDateTime.now(); v.setCreatedAt(now); v.setUpdatedAt(now);
        mapper.insert(v);
        return view(v);
    }

    @Override
    public Map<String, Object> update(Long viewId, Map<String, Object> schema, boolean publish) {
        LoginUser u = requireWrite();
        SysUiSchemaView v = requireView(viewId);
        if (!Objects.equals(v.getOwner(), u.getUserId()) && !LoginHelper.isSuperAdmin(u.getUserId())) throw new ServiceException("[UI_OWNER_REQUIRED]");
        List<String> errors = validate(schema, "root");
        if (!errors.isEmpty()) throw new ServiceException("[UI_SCHEMA_INVALID] " + errors);
        v.setSchemaJson(write(schema)); v.setVersion(v.getVersion() + 1); v.setStatus(publish ? "PUBLISHED" : "DRAFT");
        v.setInvalidated(true); // 新版本使旧分享和旧固定引用失效
        v.setShareToken(null); v.setUpdatedAt(LocalDateTime.now()); mapper.updateById(v);
        return view(v);
    }

    @Override
    public Map<String, Object> pin(Long viewId) {
        requireWrite();
        SysUiSchemaView v = requireView(viewId);
        if ("DRAFT".equals(v.getStatus()) || Boolean.TRUE.equals(v.getInvalidated())) throw new ServiceException("[UI_PIN_REQUIRES_PUBLISHED]");
        v.setPinned(true); v.setUpdatedAt(LocalDateTime.now()); mapper.updateById(v);
        return view(v);
    }

    @Override
    public Map<String, Object> share(Long viewId, Map<String, Object> acl, LocalDateTime expiresAt) {
        requireWrite();
        SysUiSchemaView v = requireView(viewId);
        if (!"PUBLISHED".equals(v.getStatus()) || Boolean.TRUE.equals(v.getInvalidated())) throw new ServiceException("[UI_SHARE_REQUIRES_PUBLISHED]");
        byte[] b = new byte[24]; RND.nextBytes(b);
        String token = "uiv_" + HexFormat.of().formatHex(b);
        v.setShareToken(token); v.setShareAclJson(write(acl == null ? Map.of("public", false) : acl));
        v.setShareExpiresAt(expiresAt); v.setUpdatedAt(LocalDateTime.now()); mapper.updateById(v);
        Map<String, Object> out = view(v); out.put("shareToken", token); out.put("shareUrl", "/ui/shared/" + token);
        return out;
    }

    @Override
    public Map<String, Object> revokeShare(Long viewId) {
        requireWrite();
        SysUiSchemaView v = requireView(viewId);
        v.setShareToken(null); v.setShareAclJson(null); v.setShareExpiresAt(null); v.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(v);
        return Map.of("viewId", viewId, "shared", false, "revoked", true);
    }

    @Override
    public Map<String, Object> resolveShared(String token) {
        LoginUser u = requireRead();
        SysUiSchemaView v = mapper.selectOne(new LambdaQueryWrapper<SysUiSchemaView>()
            .eq(SysUiSchemaView::getTenantId, u.getTenantId()).eq(SysUiSchemaView::getShareToken, token).last("limit 1"));
        if (v == null) throw new ServiceException("[UI_SHARE_NOT_FOUND]");
        if (Boolean.TRUE.equals(v.getInvalidated()) || !"PUBLISHED".equals(v.getStatus())) throw new ServiceException("[UI_SHARE_INVALIDATED]");
        if (v.getShareExpiresAt() != null && LocalDateTime.now().isAfter(v.getShareExpiresAt())) throw new ServiceException("[UI_SHARE_EXPIRED]");
        if (!allowed(v, u)) throw new ServiceException("[UI_SHARE_FORBIDDEN]");
        Map<String, Object> out = view(v);
        out.put("schema", parse(v.getSchemaJson())); out.put("aclInherited", true);
        out.put("permissionBoundary", "server-side schema + action policy");
        out.put("fallbackRoute", v.getFallbackRoute());
        return out;
    }

    @Override
    public List<Map<String, Object>> views() {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysUiSchemaView v : mapper.selectList(new LambdaQueryWrapper<SysUiSchemaView>()
            .eq(SysUiSchemaView::getTenantId, TenantIsolationGuard.requireTenantId()).orderByDesc(SysUiSchemaView::getViewId).last("limit 100"))) out.add(view(v));
        return out;
    }

    private List<String> validate(Object node, String path) {
        List<String> errors = new ArrayList<>();
        if (!(node instanceof Map<?, ?> map)) { errors.add(path + " must be object"); return errors; }
        String component = str(map.get("component"));
        if (component == null || !COMPONENTS.contains(component)) errors.add(path + ".component not in whitelist: " + component);
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String k = String.valueOf(e.getKey());
            if (k.startsWith("on") || FORBIDDEN_KEYS.contains(k)) errors.add(path + "." + k + " forbidden");
            Object val = e.getValue();
            if (val instanceof String s) {
                if (DANGEROUS.matcher(s).find()) errors.add(path + "." + k + " dangerous content");
                if ("action".equals(k) && !ACTIONS.contains(s)) errors.add(path + ".action not bound: " + s);
            } else if (val instanceof List<?> l) {
                int i = 0;
                for (Object c : l) {
                    if (c instanceof Map<?, ?>) errors.addAll(validate(c, path + "[" + (i++) + "]"));
                    else if (c instanceof String s && DANGEROUS.matcher(s).find()) errors.add(path + " dangerous content");
                }
            } else if (val instanceof Map<?, ?>) errors.addAll(validate(val, path + "." + k));
        }
        if ("page".equals(component) && !map.containsKey("children")) errors.add(path + ".children required");
        return errors;
    }

    private boolean allowed(SysUiSchemaView v, LoginUser u) {
        if (LoginHelper.isSuperAdmin(u.getUserId()) || Objects.equals(v.getOwner(), u.getUserId())) return true;
        Map<String, Object> acl = parse(v.getShareAclJson());
        if (Boolean.TRUE.equals(acl.get("public"))) return true;
        if (list(acl.get("users")).contains(String.valueOf(u.getUserId()))) return true;
        if (u.getDeptId() != null && list(acl.get("depts")).contains(String.valueOf(u.getDeptId()))) return true;
        List<String> roles = list(acl.get("roles"));
        if (u.getRolePermission() != null) for (String r : u.getRolePermission()) if (roles.contains(r)) return true;
        return false;
    }

    private SysUiSchemaView requireView(Long id) {
        SysUiSchemaView v = mapper.selectOne(new LambdaQueryWrapper<SysUiSchemaView>()
            .eq(SysUiSchemaView::getViewId, id).eq(SysUiSchemaView::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (v == null) throw new ServiceException("[UI_VIEW_NOT_FOUND]");
        return v;
    }
    private Map<String, Object> view(SysUiSchemaView v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("viewId", v.getViewId()); m.put("name", v.getName()); m.put("version", v.getVersion()); m.put("status", v.getStatus());
        m.put("owner", v.getOwner()); m.put("pinned", v.getPinned()); m.put("invalidated", v.getInvalidated());
        m.put("schema", parse(v.getSchemaJson())); m.put("shareToken", v.getShareToken()); m.put("shareAcl", parse(v.getShareAclJson()));
        m.put("shareExpiresAt", v.getShareExpiresAt()); m.put("fallbackRoute", v.getFallbackRoute());
        return m;
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private List<String> list(Object o) { List<String> r = new ArrayList<>(); if (o instanceof Collection<?> c) for (Object x : c) r.add(String.valueOf(x)); return r; }
    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); } catch (Exception e) { return new LinkedHashMap<>(); }
    }
    private String write(Object o) { try { return objectMapper.writeValueAsString(o); } catch (Exception e) { return "{}"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[UI_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p)))
            throw new ServiceException("[UI_FORBIDDEN] 缺少权限: " + p);
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}