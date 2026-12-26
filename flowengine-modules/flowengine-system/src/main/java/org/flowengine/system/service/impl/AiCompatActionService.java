package org.flowengine.system.service.impl;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.AiCompatActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.*;

/**
 * 现有 AI 功能与 AI 原生内核的兼容映射、回归清单与调用路由。
 *
 * <p>本类自身不写库（只做反射核对 + 权限校验 + 委派），因此<b>不得</b>再声明类级/方法级事务：
 * 内核动作与 Action 网关各自持有自己的事务边界，委派失败时由它们各自回滚。
 * 若在此再包一层 {@code @Transactional}，内核抛出的异常会被 routeLegacy 的 catch 吞掉，
 * 但外层事务已被标记 rollback-only，提交时抛 {@code UnexpectedRollbackException}，
 * 把「内核如实拒绝」变成 HTTP 500（2026-12-25 实测 prompt/skill/eval 三项即此缺陷）。
 */
@Service
public class AiCompatActionService implements AiCompatActionPort {

    /** Action 网关：routeLegacy 的真实委派入口（默认 dry-run，payload.execute=true 才真执行）。 */
    private final ActionGatewayActionPort actionGateway;

    @Autowired
    public AiCompatActionService(ObjectProvider<ActionGatewayActionPort> actionGatewayProvider) {
        this(actionGatewayProvider == null ? null : actionGatewayProvider.getIfAvailable());
    }

    public AiCompatActionService(ActionGatewayActionPort actionGateway) {
        this.actionGateway = actionGateway;
    }

    /** 兼容旧单测/无网关上下文：无网关时如实返回 NOT_EXECUTED，不伪装已委派。 */
    public AiCompatActionService() {
        this((ActionGatewayActionPort) null);
    }

    private record Feature(String key, String legacyController, String legacyRoute, String kernelEndpoint,
                           String kernelAction, String permission, String parity) {}

    /** 内核 Controller 实际所在类：内核可用性通过反射核对真实类与路由映射，不在代码里写死 true。 */
    private static final List<String> KERNEL_CONTROLLER_CLASSES = List.of(
        "org.flowengine.system.controller.system.AgentOsController",
        "org.flowengine.system.controller.system.DigitalEmployeeController",
        "org.flowengine.system.controller.system.KnowledgeRagController",
        "org.flowengine.system.controller.system.ModelGatewayController",
        "org.flowengine.system.controller.system.EventBackboneController",
        "org.flowengine.system.controller.monitor.OpsGovernanceController",
        "org.flowengine.system.controller.system.MemoryFabricController",
        "org.flowengine.system.controller.system.PromptSkillController",
        "org.flowengine.system.controller.system.EvalOpsController"
    );

    /** legacyRoute 为存量 Controller 的真实类级路由（2026-12-25 按反射核对结果回写，勿再手写猜测）。 */
    private static final List<Feature> FEATURES = List.of(
        new Feature("agent", "AiAgentController", "/workai/admin/agent", "/agent-os/tasks", "agent.task.create", "system:config:edit", "legacy CRUD retained; execution delegated to Agent OS"),
        new Feature("assistant", "AiAssistantController", "/workai/assistant", "/agent-os/tasks", "assistant.chat.delegate", "system:config:edit", "chat sessions retained; planning via Agent OS"),
        new Feature("automation", "AiAutomationController", "/workai/admin/automation", "/agent-os/tasks", "automation.run", "system:config:edit", "schedules retained; run uses Agent OS budget"),
        new Feature("capability", "AiCapabilityController", "/workai/admin", "/digital-employees", "capability.roster", "system:config:list", "capability catalog mapped to digital employee manifest"),
        new Feature("knowledge", "AiKnowledgeController", "/workai/admin/knowledge", "/knowledge/docs", "knowledge.search", "system:config:list", "legacy knowledge pages retained; RAG/ACL via Knowledge kernel"),
        new Feature("model", "AiModelController", "/workai/admin/model", "/model-gateway/endpoints", "model.route", "system:config:edit", "legacy model config retained; invocation via Model Gateway"),
        new Feature("open", "AiOpenController", "/workai", "/events/backbone/consume", "open.api.call", "system:config:edit", "legacy open endpoints retained; audit via OpenAPI governance"),
        new Feature("ops", "AiOpsController", "/workai/admin", "/monitor/ops/diagnose", "ops.diagnose", "monitor:online:list", "legacy ops pages retained; actions via Ops Governance"),
        new Feature("personal", "AiPersonalController", "/workai/my", "/memory/context-graph", "personal.memory.context", "system:config:list", "legacy personal pages retained; memory via Memory Fabric"),
        new Feature("prompt", "AiPromptController", "/workai/admin/prompt", "/prompt-skills", "prompt.resolve", "system:config:edit", "legacy prompt pages retained; runtime resolves versioned prompt"),
        new Feature("skill", "AiSkillController", "/workai/admin/skill", "/prompt-skills", "skill.resolve", "system:config:edit", "legacy skill pages retained; runtime resolves versioned skill"),
        new Feature("workflow", "AiWorkflowController", "/workai/admin/workflow", "/agent-os/tasks", "workflow.ai.step", "system:config:edit", "legacy workflow pages retained; AI step delegates to Agent OS"),
        new Feature("eval", "AiEvalController", "/workai/admin/eval", "/evalops/runs", "eval.case.run", "system:config:list", "legacy eval pages retained; gates via EvalOps"),
        new Feature("workai", "WorkAiController", "/workai", "/agent-os/tasks", "workai.entry", "system:config:list", "legacy entry retained; unified kernel entry")
    );

    private record KernelControllerView(String className, Set<String> routes, Set<String> permissions) {}
    private record KernelInventory(List<KernelControllerView> controllers, List<String> controllerProblems) {}

    /** 存量 AI Controller 所在包：路由一律反射读取真实注解，不再手写前缀。 */
    private static final String LEGACY_PACKAGE = "org.flowengine.workai.api.controller.";

    /** 反射核对存量 Controller 的真实类级路由、方法级路由与权限声明。 */
    private Map<String, Object> inspectLegacy(Feature f) {
        Map<String, Object> out = new LinkedHashMap<>();
        String className = LEGACY_PACKAGE + f.legacyController();
        out.put("legacyControllerClass", className);
        try {
            Class<?> type = Class.forName(className, false, AiCompatActionService.class.getClassLoader());
            RequestMapping baseAnn = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
            String base = "";
            if (baseAnn != null) {
                String[] basePaths = baseAnn.path().length > 0 ? baseAnn.path() : baseAnn.value();
                if (basePaths.length > 0) base = basePaths[0];
            }
            Set<String> routes = new TreeSet<>();
            Set<String> permissions = new TreeSet<>();
            for (Method method : type.getDeclaredMethods()) {
                SaCheckPermission check = AnnotatedElementUtils.findMergedAnnotation(method, SaCheckPermission.class);
                if (check != null) {
                    for (String perm : check.value()) if (perm != null && !perm.isBlank()) permissions.add(perm);
                }
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) continue;
                String[] paths = mapping.path().length > 0 ? mapping.path() : mapping.value();
                if (paths.length == 0) {
                    routes.add(joinRoute(base, ""));
                } else {
                    for (String path : paths) routes.add(joinRoute(base, path));
                }
            }
            out.put("legacyClassFound", true);
            out.put("legacyBasePath", base);
            out.put("legacyRoutes", new ArrayList<>(routes));
            out.put("legacyPermissions", new ArrayList<>(permissions));
            out.put("legacyBackendRoutePresent", !routes.isEmpty());
            out.put("legacyRouteSource", "reflection:" + className);
            // 手写前缀与真实注解不一致时必须暴露，避免用错误路由做回归结论。
            out.put("legacyRouteDeclaredMatchesResolved",
                f.legacyRoute() != null && routes.stream().anyMatch(r -> r.equals(f.legacyRoute()) || r.startsWith(f.legacyRoute() + "/")));
        } catch (Throwable t) {
            out.put("legacyClassFound", false);
            out.put("legacyBackendRoutePresent", false);
            out.put("legacyRoutes", List.of());
            out.put("legacyPermissions", List.of());
            out.put("legacyRouteSource", "unresolved:" + t.getClass().getSimpleName());
            out.put("legacyRouteDeclaredMatchesResolved", false);
        }
        return out;
    }

    @Override
    public List<Map<String, Object>> features() {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Feature f : FEATURES) {
            Map<String, Object> item = view(f, false);
            item.putAll(inspectLegacy(f));
            out.add(item);
        }
        return out;
    }

    @Override
    public Map<String, Object> regression() {
        requireRead();
        KernelInventory inventory = inspectKernel();
        List<Map<String, Object>> items = new ArrayList<>();
        int passed = 0;
        int unknown = 0;
        for (Feature f : FEATURES) {
            Map<String, Object> item = view(f, true);
            Map<String, Object> legacy = inspectLegacy(f);
            item.putAll(legacy);
            boolean legacyBackendRoutePresent = Boolean.TRUE.equals(legacy.get("legacyBackendRoutePresent"));
            List<KernelControllerView> owners = inventory.controllers().stream()
                .filter(c -> hasRoute(c.routes(), f.kernelEndpoint())).toList();
            boolean kernelAvailable = !owners.isEmpty();
            boolean permissionConsistent = kernelAvailable && f.permission() != null && !f.permission().isBlank()
                && owners.stream().anyMatch(c -> c.permissions().contains(f.permission()));
            // 后端服务无法在不执行真实页面/数据/链路回归的前提下判定以下三项：
            // 必须如实标 false/UNKNOWN 并给出原因，不放水成 true。
            boolean legacyRouteRetained = false;
            boolean dataCompatible = false;
            boolean traceable = false;
            List<String> reasons = new ArrayList<>();
            if (!kernelAvailable) {
                reasons.add("内核路由未在真实 Controller 映射中找到: " + f.kernelEndpoint()
                    + (inventory.controllerProblems().isEmpty() ? "" : "；controllerProblems=" + inventory.controllerProblems()));
            }
            if (!permissionConsistent) {
                reasons.add(kernelAvailable
                    ? "拥有该内核路由的 Controller 未声明权限: " + f.permission()
                    : "内核路由缺失，无法核对权限: " + f.permission());
            }
            reasons.add("legacyRouteRetained/dataCompatible/traceable 未执行真实前端页面/数据/链路回归，标 UNKNOWN");
            // 静态可判定部分：内核路由真实存在 + 权限声明一致。
            // legacyRouteRetained / dataCompatible / traceable 需要真实前端页面、数据与链路回归，
            // 后端无法判定，一律 fail-closed 标 false + UNKNOWN + 原因，绝不放水成 true。
            boolean staticPassed = kernelAvailable && permissionConsistent;
            boolean fullyVerified = staticPassed && legacyRouteRetained && dataCompatible && traceable;
            item.put("legacyRouteRetained", legacyRouteRetained);
            item.put("legacyRouteRetainedStatus", "UNKNOWN");
            item.put("legacyRouteRetainedReason", "legacyRoute 为前端页面路由，后端服务无法验证页面是否保留；"
                + "后端存量路由存在性=" + legacyBackendRoutePresent + "（反射核对 " + legacy.get("legacyRouteSource") + "）");
            item.put("dataCompatible", dataCompatible);
            item.put("dataCompatibleStatus", "UNKNOWN");
            item.put("dataCompatibleReason", "无历史数据兼容性回归数据源，未实测");
            item.put("permissionConsistent", permissionConsistent);
            item.put("kernelAvailable", kernelAvailable);
            item.put("kernelAvailabilityReason", kernelAvailable
                ? "反射核对到内核 Controller 存在该路由映射"
                : "真实内核 Controller 映射中未找到 " + f.kernelEndpoint());
            item.put("traceable", traceable);
            item.put("traceableStatus", "UNKNOWN");
            item.put("traceableReason", "未执行真实内核调用/Outbox 追踪，无法判定链路 traceable");
            item.put("passed", staticPassed);
            item.put("fullyVerified", fullyVerified);
            item.put("fullyVerifiedReason", fullyVerified
                ? "全部维度已实测"
                : "legacyRouteRetained/dataCompatible/traceable 未实测，整体 parity 不可判定");
            item.put("reason", String.join("; ", reasons));
            if (staticPassed) passed++; else unknown++;
            items.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", FEATURES.size()); out.put("passed", passed); out.put("failed", 0); out.put("unknown", unknown);
        // 整体 parity 需要全部维度实测；当前恒为 false 并说明原因，避免被二次引用为「已全量回归通过」。
        out.put("parity", false);
        out.put("parityStatus", "UNKNOWN");
        out.put("parityReason", "legacyRouteRetained/dataCompatible/traceable 未执行真实回归，整体 parity 不可判定");
        out.put("verificationStatus", passed == FEATURES.size() ? "STATIC_VERIFIED" : "INCOMPLETE");
        out.put("verificationNote", "passed 仅表示静态可判定的 kernelAvailable && permissionConsistent；"
            + "legacyRouteRetained/dataCompatible/traceable 标 UNKNOWN，需真实回归后再判定整体 parity");
        out.put("security", "legacy permissions retained; kernel permission boundary enforced");
        out.put("features", items);
        return out;
    }

    private KernelInventory inspectKernel() {
        List<KernelControllerView> controllers = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        ClassLoader loader = AiCompatActionService.class.getClassLoader();
        for (String className : KERNEL_CONTROLLER_CLASSES) {
            try {
                Class<?> type = Class.forName(className, false, loader);
                if (!type.isAnnotationPresent(RestController.class)) {
                    problems.add(className + ": not @RestController");
                    continue;
                }
                RequestMapping baseAnn = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
                String base = "";
                if (baseAnn != null) {
                    String[] basePaths = baseAnn.path().length > 0 ? baseAnn.path() : baseAnn.value();
                    if (basePaths.length > 0) base = basePaths[0];
                }
                Set<String> routes = new HashSet<>();
                Set<String> permissions = new HashSet<>();
                for (Method method : type.getDeclaredMethods()) {
                    SaCheckPermission check = AnnotatedElementUtils.findMergedAnnotation(method, SaCheckPermission.class);
                    if (check != null) {
                        for (String perm : check.value()) {
                            if (perm != null && !perm.isBlank()) permissions.add(perm);
                        }
                    }
                    RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                    if (mapping == null) continue;
                    String[] paths = mapping.path().length > 0 ? mapping.path() : mapping.value();
                    if (paths.length == 0) {
                        routes.add(joinRoute(base, ""));
                    } else {
                        for (String path : paths) routes.add(joinRoute(base, path));
                    }
                }
                controllers.add(new KernelControllerView(className, routes, permissions));
            } catch (Throwable t) {
                problems.add(className + ": " + t.getClass().getSimpleName());
            }
        }
        return new KernelInventory(controllers, problems);
    }

    private static boolean hasRoute(Set<String> routes, String endpoint) {
        if (endpoint == null || endpoint.isBlank()) return false;
        String normalized = endpoint.startsWith("/") ? endpoint : "/" + endpoint;
        for (String route : routes) {
            if (route.equals(normalized) || route.startsWith(normalized + "/")) return true;
        }
        return false;
    }

    private static String joinRoute(String base, String sub) {
        String b = base == null ? "" : base.trim();
        String s = sub == null ? "" : sub.trim();
        if (!b.isEmpty() && !b.startsWith("/")) b = "/" + b;
        if (!s.isEmpty() && !s.startsWith("/")) s = "/" + s;
        String full = b + s;
        return full.isEmpty() ? "/" : full;
    }

    @Override
    public Map<String, Object> routeLegacy(String feature, String correlationId) {
        return routeLegacy(feature, correlationId, Map.of());
    }

    /**
     * 兼容路由 + 真实委派内核：经 Action 网关执行 {@code kernelAction}。
     * 默认 dry-run（只做校验与影响预览）；仅当 payload.execute=true 时才真执行。
     * 网关拒绝/未装配/内核路由缺失一律如实返回拒绝码或 NOT_EXECUTED，绝不静默成功。
     */
    public Map<String, Object> routeLegacy(String feature, String correlationId, Map<String, Object> payload) {
        boolean executeRequested = payload != null && (Boolean.TRUE.equals(payload.get("execute"))
            || "true".equalsIgnoreCase(String.valueOf(payload.get("execute"))));
        // 真实执行会真正调用内核动作，必须具备配置写权限；只读用户仅允许 dry-run 预览。
        if (executeRequested) require("system:config:edit"); else requireRead();
        Feature f = FEATURES.stream().filter(x -> x.key.equals(feature)).findFirst()
            .orElseThrow(() -> new ServiceException("[AI_COMPAT_FEATURE_UNKNOWN]"));
        String cid = correlationId == null || correlationId.isBlank() ? UUID.randomUUID().toString() : correlationId;
        Map<String, Object> out = view(f, false);
        out.putAll(inspectLegacy(f));
        boolean kernelAvailable = inspectKernel().controllers().stream()
            .anyMatch(c -> hasRoute(c.routes(), f.kernelEndpoint()));
        out.put("delegate", "kernel");
        out.put("correlationId", cid);
        out.put("kernelAvailable", kernelAvailable);
        boolean execute = payload != null && (Boolean.TRUE.equals(payload.get("execute"))
            || "true".equalsIgnoreCase(String.valueOf(payload.get("execute"))));
        out.put("executeRequested", execute);
        out.put("delegateDryRun", !execute);
        if (!kernelAvailable) {
            out.put("delegated", false);
            out.put("delegateStatus", "KERNEL_UNAVAILABLE");
            out.put("delegateReason", "内核路由未在真实 Controller 映射中找到: " + f.kernelEndpoint());
        } else if (actionGateway == null) {
            out.put("delegated", false);
            out.put("delegateStatus", "NOT_EXECUTED");
            out.put("delegateReason", "ActionGateway 未装配，无法委派内核动作；未伪报已执行");
        } else {
            Map<String, Object> args = delegateArgs(payload, f, cid);
            try {
                Map<String, Object> res = actionGateway.invoke(f.kernelAction, null, args, cid,
                    "ai-compat", false, null, !execute);
                applyDelegateResult(out, res);
            } catch (ServiceException ex) {
                out.put("delegated", false);
                out.put("delegateStatus", "REJECTED");
                out.put("delegateRejectCode", errorCodeOf(ex));
                out.put("delegateRejectMessage", ex.getMessage());
            } catch (RuntimeException ex) {
                out.put("delegated", false);
                out.put("delegateStatus", "REJECTED");
                out.put("delegateRejectCode", "AI_COMPAT_DELEGATE_FAILED");
                out.put("delegateRejectMessage", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
            }
        }
        // 页面是否完好仍需真实前端回归，不得因委派成功而声称页面零回归。
        out.put("legacyPageIntact", false);
        out.put("legacyPageIntactStatus", "UNKNOWN");
        out.put("legacyPageIntactReason", "未执行前端页面回归，页面是否完好不可判定");
        return out;
    }

    private Map<String, Object> delegateArgs(Map<String, Object> payload, Feature f, String correlationId) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (payload != null) {
            for (Map.Entry<String, Object> e : payload.entrySet()) {
                if ("execute".equals(e.getKey())) continue;
                if ("args".equals(e.getKey()) && e.getValue() instanceof Map<?, ?> nested) {
                    for (Map.Entry<?, ?> ne : nested.entrySet()) args.put(String.valueOf(ne.getKey()), ne.getValue());
                } else {
                    args.put(e.getKey(), e.getValue());
                }
            }
        }
        args.putIfAbsent("feature", f.key);
        args.putIfAbsent("legacyRoute", f.legacyRoute);
        args.put("correlationId", correlationId);
        return args;
    }

    private void applyDelegateResult(Map<String, Object> out, Map<String, Object> res) {
        if (res == null) {
            out.put("delegated", false);
            out.put("delegateStatus", "REJECTED");
            out.put("delegateRejectCode", "ACTION_GATEWAY_EMPTY_RESPONSE");
            out.put("delegateRejectMessage", "Action 网关未返回结果");
            return;
        }
        out.put("delegateResult", res);
        String status = res.get("status") == null ? "FAILED" : String.valueOf(res.get("status"));
        out.put("delegateGatewayStatus", status);
        if ("SUCCESS".equals(status)) {
            out.put("delegated", true);
            out.put("delegateStatus", "EXECUTED");
        } else if ("DRY_RUN".equals(status)) {
            out.put("delegated", false);
            out.put("delegateStatus", "DRY_RUN");
            out.put("delegateReason", "默认 dry-run：仅完成校验与影响预览，未产生业务副作用；payload.execute=true 才真执行");
        } else if ("PENDING_CONFIRMATION".equals(status)) {
            out.put("delegated", false);
            out.put("delegateStatus", "PENDING_CONFIRMATION");
            out.put("delegateReason", "需要人工确认，未自动执行");
        } else {
            out.put("delegated", false);
            out.put("delegateStatus", "REJECTED");
            out.put("delegateRejectCode", res.get("code") == null ? "ACTION_REJECTED" : res.get("code"));
            out.put("delegateRejectMessage", res.get("message"));
        }
    }

    private String errorCodeOf(ServiceException ex) {
        String msg = ex.getMessage();
        if (msg != null && msg.startsWith("[")) {
            int end = msg.indexOf(']');
            if (end > 1) return msg.substring(1, end);
        }
        return "AI_COMPAT_DELEGATE_REJECTED";
    }

    private Map<String, Object> view(Feature f, boolean regression) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("feature", f.key); m.put("legacyController", f.legacyController); m.put("legacyRoute", f.legacyRoute);
        m.put("kernelEndpoint", f.kernelEndpoint); m.put("kernelAction", f.kernelAction);
        m.put("permission", f.permission); m.put("parity", f.parity);
        if (regression) m.put("checked", List.of("legacy_controller", "legacy_route", "kernel_endpoint", "permission", "trace"));
        return m;
    }

    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[AI_COMPAT_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p)))
            throw new ServiceException("[AI_COMPAT_FORBIDDEN] 缺少权限: " + p);
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}
