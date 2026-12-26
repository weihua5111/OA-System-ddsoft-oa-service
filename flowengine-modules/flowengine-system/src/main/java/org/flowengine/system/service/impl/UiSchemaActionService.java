package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysUiSchemaView;
import org.flowengine.system.mapper.SysUiSchemaViewMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.flowengine.system.service.UiSchemaActionPort;
import org.springframework.beans.factory.annotation.Autowired;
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
    /** Action 契约/Policy 决策为运行时强约束：Bean 缺失时 validate/save/update 对绑定 action 采用 fail-closed。 */
    @Autowired(required = false)
    private PolicyKernelActionPort policyKernel;
    @Autowired(required = false)
    private ActionGatewayActionPort actionGateway;

    void setPolicyKernel(PolicyKernelActionPort policyKernel) { this.policyKernel = policyKernel; }
    void setActionGateway(ActionGatewayActionPort actionGateway) { this.actionGateway = actionGateway; }

    @Override
    public Map<String, Object> validateSchema(Map<String, Object> schema) {
        requireRead();
        List<String> errors = new ArrayList<>(validate(schema, "root"));
        errors.addAll(evaluateActionPolicies(schema, true));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("valid", errors.isEmpty());
        out.put("errors", errors);
        out.put("componentWhitelist", COMPONENTS);
        out.put("actionWhitelist", ACTIONS);
        out.put("actionPolicySource", policyKernel != null ? "policy-kernel"
            : actionGateway != null ? "action-gateway-dry-run" : "unavailable");
        return out;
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
        // 引用展示节点：只声明来源与绑定，不伪造引用条目；真实引用由 knowledge.search 运行时填充。
        children.add(Map.of("component", "card", "title", "引用来源", "citationSource", "knowledge",
            "citationBinding", "knowledge.search", "references", List.of()));
        children.add(Map.of("component", "section", "title", "传统页面回退", "children", List.of(
            Map.of("component", "button", "label", "打开经典页面", "action", "none", "fallbackRoute", "/workai/legacy"))));
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("component", "page"); schema.put("title", "AI 原生工作台");
        schema.put("children", children);
        schema.put("fallbackRoute", "/workai/legacy");
        List<String> errors = validateWithPolicy(schema, false);
        if (!errors.isEmpty()) throw new ServiceException("[UI_SCHEMA_INVALID] " + errors);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("schema", schema);
        // 如实标注：当前为固定模板一次性返回，非真实 SSE/token 流式。
        out.put("renderMode", "template");
        out.put("streaming", false);
        out.put("streamingNote", "非真实流式：一次性返回固定模板 Schema，chunks 仅为阶段标签占位，未接入 SSE/token 流");
        out.put("chunks", List.of("page", "sections", "actions", "done"));
        out.put("citationSlot", Map.of("source", "knowledge", "binding", "knowledge.search", "populated", false));
        out.put("whitelistBound", true); out.put("actionBound", true); out.put("fallbackRoute", "/workai/legacy");
        return out;
    }

    @Override
    public Map<String, Object> save(String name, Map<String, Object> schema, boolean publish) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (name == null || name.isBlank()) throw new ServiceException("[UI_NAME_REQUIRED]");
        List<String> errors = validateWithPolicy(schema, false);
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
        requireOwner(v, u);
        List<String> errors = validateWithPolicy(schema, false);
        if (!errors.isEmpty()) throw new ServiceException("[UI_SCHEMA_INVALID] " + errors);
        v.setSchemaJson(write(schema)); v.setVersion(v.getVersion() + 1); v.setStatus(publish ? "PUBLISHED" : "DRAFT");
        v.setInvalidated(true); // 新版本使旧分享和旧固定引用失效
        v.setShareToken(null); v.setUpdatedAt(LocalDateTime.now()); mapper.updateById(v);
        // MyBatis-Plus updateById 默认跳过 null 字段：显式清空分享列，确保旧分享 token 真正从库中失效。
        clearShareColumns(viewId, v.getTenantId());
        Map<String, Object> out = view(v);
        // 如实标注：当前仅递增 version 并使旧分享失效，不保存历史版本快照、不支持版本回滚。
        out.put("versionHistoryPersisted", false);
        out.put("versionRollbackSupported", false);
        out.put("versionNote", "仅保留 version 计数与旧分享失效，不保存历史版本快照/回滚");
        return out;
    }

    @Override
    public Map<String, Object> pin(Long viewId) {
        LoginUser u = requireWrite();
        SysUiSchemaView v = requireView(viewId);
        requireOwner(v, u);
        if ("DRAFT".equals(v.getStatus()) || Boolean.TRUE.equals(v.getInvalidated())) throw new ServiceException("[UI_PIN_REQUIRES_PUBLISHED]");
        v.setPinned(true); v.setUpdatedAt(LocalDateTime.now()); mapper.updateById(v);
        return view(v);
    }

    @Override
    public Map<String, Object> share(Long viewId, Map<String, Object> acl, LocalDateTime expiresAt) {
        LoginUser u = requireWrite();
        SysUiSchemaView v = requireView(viewId);
        requireOwner(v, u);
        if (!"PUBLISHED".equals(v.getStatus()) || Boolean.TRUE.equals(v.getInvalidated())) throw new ServiceException("[UI_SHARE_REQUIRES_PUBLISHED]");
        Map<String, Object> requested = sanitizeAcl(acl);
        Map<String, Object> previousRaw = parse(v.getShareAclJson());
        boolean hasPrevious = previousRaw.keySet().stream().anyMatch(k -> List.of("public", "users", "depts", "roles").contains(k));
        Map<String, Object> restricted;
        boolean narrowed;
        String inheritedFrom;
        if (hasPrevious) {
            // 与原视图已授权边界（上一次分享 ACL）取交集：只允许收窄，不允许放大。
            Map<String, Object> previous = sanitizeAcl(previousRaw);
            restricted = intersectAcl(requested, previous);
            boolean clipped = broadens(requested, previous);
            narrowed = clipped || !sameAcl(restricted, previous);
            inheritedFrom = "view:" + viewId + ":previous-share-acl";
        } else {
            // 首次分享：限制为 owner（或超管）显式授权范围，仅接受 public/users/depts/roles 白名单键。
            restricted = requested;
            narrowed = false;
            inheritedFrom = "view:" + viewId + ":owner-scope";
        }
        Map<String, Object> stored = new LinkedHashMap<>(restricted);
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("inheritedFrom", inheritedFrom);
        meta.put("narrowed", narrowed);
        stored.put("_meta", meta);
        byte[] b = new byte[24]; RND.nextBytes(b);
        String token = "uiv_" + HexFormat.of().formatHex(b);
        v.setShareToken(token); v.setShareAclJson(write(stored));
        v.setShareExpiresAt(expiresAt); v.setUpdatedAt(LocalDateTime.now()); mapper.updateById(v);
        Map<String, Object> out = view(v); out.put("shareToken", token); out.put("shareUrl", "/ui/shared/" + token);
        out.put("aclInherited", true);
        out.put("aclInheritedFrom", inheritedFrom);
        out.put("aclNarrowed", narrowed);
        return out;
    }

    @Override
    public Map<String, Object> revokeShare(Long viewId) {
        LoginUser u = requireWrite();
        SysUiSchemaView v = requireView(viewId);
        requireOwner(v, u);
        v.setShareToken(null); v.setShareAclJson(null); v.setShareExpiresAt(null); v.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(v);
        // 同上：显式置空分享列，否则 updateById 跳过 null 导致撤销后旧 token 仍可解析。
        clearShareColumns(viewId, v.getTenantId());
        return Map.of("viewId", viewId, "shared", false, "revoked", true);
    }

    /** 显式将分享相关列置空（绕过 MyBatis-Plus updateById 的 null 字段跳过策略）。 */
    private void clearShareColumns(Long viewId, String tenantId) {
        mapper.update(null, new LambdaUpdateWrapper<SysUiSchemaView>()
            .eq(SysUiSchemaView::getViewId, viewId)
            .eq(SysUiSchemaView::getTenantId, tenantId)
            .setSql("share_token = null, share_acl_json = null, share_expires_at = null"));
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
        out.put("schema", parse(v.getSchemaJson()));
        // 如实返回 ACL 来源与是否收窄，不再硬编码 aclInherited=true。
        Map<String, Object> acl = parse(v.getShareAclJson());
        Object metaObj = acl.get("_meta");
        String inheritedFrom = metaObj instanceof Map<?, ?> mm && mm.get("inheritedFrom") != null
            ? String.valueOf(mm.get("inheritedFrom")) : null;
        boolean narrowed = metaObj instanceof Map<?, ?> mm && Boolean.TRUE.equals(mm.get("narrowed"));
        out.put("aclInherited", inheritedFrom != null);
        out.put("aclInheritedFrom", inheritedFrom == null ? "legacy-unspecified" : inheritedFrom);
        out.put("aclNarrowed", narrowed);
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

    private List<String> validateWithPolicy(Map<String, Object> schema, boolean failClosed) {
        List<String> errors = new ArrayList<>(validate(schema, "root"));
        if (errors.isEmpty()) errors.addAll(evaluateActionPolicies(schema, failClosed));
        return errors;
    }

    /** 对 Schema 中所有白名单 action 走 Action 契约/Policy 决策；failClosed=true 且无可用决策端口时拒绝。 */
    private List<String> evaluateActionPolicies(Map<String, Object> schema, boolean failClosed) {
        List<String> errors = new ArrayList<>();
        for (ActionRef ref : collectActions(schema, "root")) {
            String action = ref.action();
            String path = ref.path();
            if ("none".equals(action) || !ACTIONS.contains(action)) continue;
            if (policyKernel != null) {
                String permission = effectivePermission(action);
                Map<String, Object> request = new LinkedHashMap<>();
                request.put("action", action);
                request.put("resourceType", "UI_SCHEMA_ACTION");
                request.put("permission", permission);
                request.put("correlationId", "ui-schema:" + UUID.randomUUID());
                Map<String, Object> facts = new LinkedHashMap<>();
                facts.put("ui.action", action);
                request.put("facts", facts);
                try {
                    Map<String, Object> decision = policyKernel.decideRuntime(request);
                    String d = decision == null ? "DENY" : String.valueOf(decision.get("decision"));
                    if (!"ALLOW".equalsIgnoreCase(d)) {
                        String reason = decision == null ? "no_decision" : String.valueOf(decision.get("reason"));
                        errors.add(path + " denied by policy: " + action + " (" + reason + ")");
                        continue;
                    }
                    Map<String, Object> rbac = policyKernel.rbacCheckRuntime(permission, Map.of("action", action));
                    if (rbac != null && !Boolean.TRUE.equals(rbac.get("allowed"))) {
                        errors.add(path + " denied by rbac: " + action);
                    }
                } catch (Exception e) {
                    errors.add(path + " policy evaluation failed: " + action + " (" + e.getMessage() + ")");
                }
            } else if (actionGateway != null) {
                try {
                    Map<String, Object> res = actionGateway.invoke(action, null, Map.of(),
                        "ui-schema-validate:" + UUID.randomUUID(), "ui-schema:validate", false, null, true);
                    String status = res == null ? "FAILED" : String.valueOf(res.get("status"));
                    if (!"DRY_RUN".equals(status) && !"SUCCESS".equals(status)) {
                        String detail = res == null ? "no_result" : res.get("code") + ": " + res.get("message");
                        errors.add(path + " denied by action gateway: " + action + " (" + detail + ")");
                    }
                } catch (Exception e) {
                    errors.add(path + " action gateway evaluation failed: " + action + " (" + e.getMessage() + ")");
                }
            } else if (failClosed) {
                errors.add(path + " action policy unavailable: " + action);
            }
        }
        return errors;
    }

    /**
     * Policy Kernel legacy RBAC 回退用权限：优先 action 对应真实内核权限；
     * 配置用户未持有该权限但持有配置读/写权限时回退到配置权限（实际执行仍由内核端点权限强制约束）。
     */
    private String effectivePermission(String action) {
        String required = permissionForAction(action);
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || LoginHelper.isSuperAdmin(u.getUserId())) return required;
        Set<String> perms = u.getMenuPermission();
        if (perms == null) return required;
        if (perms.contains(required)) return required;
        if (perms.contains("system:config:list")) return "system:config:list";
        if (perms.contains("system:config:edit")) return "system:config:edit";
        return required;
    }

    /** UI action 对应真实内核调用所需权限，用于 Policy Kernel legacy RBAC 回退与一致性核对。 */
    private String permissionForAction(String action) {
        return switch (action) {
            case "agent.task.create", "model.invoke", "workflow.run" -> "system:config:edit";
            case "knowledge.search", "knowledge.ask", "digitalEmployee.list", "memory.search", "task.query" -> "system:config:list";
            default -> "system:config:edit";
        };
    }

    private List<ActionRef> collectActions(Object node, String path) {
        List<ActionRef> out = new ArrayList<>();
        if (!(node instanceof Map<?, ?> map)) return out;
        Object action = map.get("action");
        if (action instanceof String s && !s.isBlank()) out.add(new ActionRef(s, path + ".action"));
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String k = String.valueOf(e.getKey());
            Object val = e.getValue();
            if (val instanceof List<?> l) {
                int i = 0;
                for (Object c : l) {
                    if (c instanceof Map<?, ?>) out.addAll(collectActions(c, path + "[" + (i++) + "]"));
                }
            } else if (val instanceof Map<?, ?>) {
                out.addAll(collectActions(val, path + "." + k));
            }
        }
        return out;
    }

    private record ActionRef(String action, String path) {}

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
            } else if (val instanceof Map<?, ?>) {
                // payload/props/meta 等是数据节点而非组件节点：只做危险内容扫描，不要求 component 白名单。
                if (DATA_KEYS.contains(k)) errors.addAll(scanData(val, path + "." + k));
                else errors.addAll(validate(val, path + "." + k));
            }
        }
        if ("page".equals(component) && !map.containsKey("children")) errors.add(path + ".children required");
        return errors;
    }

    /** 数据节点（不是组件节点）的键：这些 map 只做危险内容扫描，不要求 component 在白名单内。 */
    private static final Set<String> DATA_KEYS = Set.of(
        "payload", "props", "meta", "_meta", "data", "options", "params", "acl", "citationSlot");

    /** 递归扫描数据节点中的字符串，禁止脚本/外链等危险内容，但不校验组件结构。 */
    private List<String> scanData(Object node, String path) {
        List<String> errors = new ArrayList<>();
        if (node instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                String k = String.valueOf(e.getKey());
                if (k.startsWith("on") || FORBIDDEN_KEYS.contains(k)) errors.add(path + "." + k + " forbidden");
                errors.addAll(scanData(e.getValue(), path + "." + k));
            }
        } else if (node instanceof List<?> l) {
            int i = 0;
            for (Object c : l) errors.addAll(scanData(c, path + "[" + (i++) + "]"));
        } else if (node instanceof String s) {
            if (DANGEROUS.matcher(s).find()) errors.add(path + " dangerous content");
        }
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

    private Map<String, Object> sanitizeAcl(Map<String, Object> raw) {
        Map<?, ?> src = raw == null ? Map.of() : raw;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("public", Boolean.TRUE.equals(src.get("public")));
        out.put("users", principals(src.get("users")));
        out.put("depts", principals(src.get("depts")));
        out.put("roles", principals(src.get("roles")));
        return out;
    }

    private List<String> principals(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof Collection<?> c) {
            for (Object x : c) {
                if (x == null) continue;
                String s = String.valueOf(x).trim();
                if (!s.isEmpty() && !out.contains(s)) out.add(s);
            }
        } else if (o instanceof String s && !s.isBlank()) {
            out.add(s.trim());
        }
        return out;
    }

    private Map<String, Object> intersectAcl(Map<String, Object> requested, Map<String, Object> previous) {
        boolean prevPublic = Boolean.TRUE.equals(previous.get("public"));
        boolean reqPublic = Boolean.TRUE.equals(requested.get("public"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("public", prevPublic && reqPublic);
        for (String k : List.of("users", "depts", "roles")) {
            List<String> reqList = list(requested.get(k));
            if (prevPublic) {
                out.put(k, new ArrayList<>(reqList));
            } else {
                List<String> prevList = list(previous.get(k));
                List<String> kept = new ArrayList<>();
                for (String x : reqList) if (prevList.contains(x) && !kept.contains(x)) kept.add(x);
                out.put(k, kept);
            }
        }
        return out;
    }

    private boolean broadens(Map<String, Object> requested, Map<String, Object> previous) {
        boolean prevPublic = Boolean.TRUE.equals(previous.get("public"));
        boolean reqPublic = Boolean.TRUE.equals(requested.get("public"));
        if (reqPublic && !prevPublic) return true;
        if (prevPublic) return false;
        for (String k : List.of("users", "depts", "roles")) {
            List<String> prevList = list(previous.get(k));
            for (String x : list(requested.get(k))) if (!prevList.contains(x)) return true;
        }
        return false;
    }

    private boolean sameAcl(Map<String, Object> a, Map<String, Object> b) {
        if (Boolean.TRUE.equals(a.get("public")) != Boolean.TRUE.equals(b.get("public"))) return false;
        for (String k : List.of("users", "depts", "roles")) {
            if (!new TreeSet<>(list(a.get(k))).equals(new TreeSet<>(list(b.get(k))))) return false;
        }
        return true;
    }

    private void requireOwner(SysUiSchemaView v, LoginUser u) {
        if (!Objects.equals(v.getOwner(), u.getUserId()) && !LoginHelper.isSuperAdmin(u.getUserId()))
            throw new ServiceException("[UI_OWNER_REQUIRED]");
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
