package org.flowengine.workai.application.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.AclRule;
import org.flowengine.workai.domain.model.ai.AiModels.Approval;
import org.flowengine.workai.domain.model.ai.AiModels.AuditLog;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilitySetting;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 能力门面：元数据合并、ACL 判定、审批拦截、统一执行与审计。 */
@Service
public class AiCapabilityExecutor {

    public record ToolMeta(String code, String name, String description, String category, String sideEffect,
                           String schema, boolean enabled, String approvalMode, boolean requiresApproval) {
    }

    /** status: SUCCESS / FAILED / PENDING_APPROVAL */
    public record Outcome(String status, String text, Long approvalId, String resultJson, int durationMs,
                          boolean success) {
    }

    private static final ExecutorService CAPABILITY_POOL = Executors.newVirtualThreadPerTaskExecutor();

    private final java.util.Map<String, WaCapabilityHandler> handlers;
    private final AiModelAgentRepository modelRepo;
    private final AiChatRepository chatRepo;
    private volatile Semaphore concurrencyGate;

    @Value("${workai.capability.max-concurrency:32}")
    private int maxConcurrency = 32;

    @Value("${workai.capability.acquire-timeout-ms:2000}")
    private long acquireTimeoutMs = 2000L;

    @Value("${workai.capability.timeout-ms:15000}")
    private long timeoutMs = 15000L;

    @Value("${workai.capability.read-retries:1}")
    private int readRetries = 1;

    public AiCapabilityExecutor(java.util.List<WaCapabilityHandler> handlerList, AiModelAgentRepository modelRepo,
                                AiChatRepository chatRepo) {
        this.handlers = new LinkedHashMap<>();
        for (WaCapabilityHandler h : handlerList) {
            this.handlers.putIfAbsent(h.code(), h);
        }
        this.modelRepo = modelRepo;
        this.chatRepo = chatRepo;
    }

    public List<ToolMeta> listTools(String tenantId) {
        Map<String, CapabilitySetting> settings = new LinkedHashMap<>();
        for (CapabilitySetting s : modelRepo.listCapabilitySettings(tenantId)) {
            settings.put(s.code(), s);
        }
        List<ToolMeta> out = new ArrayList<>();
        for (WaCapabilityHandler h : handlers.values()) {
            CapabilitySetting s = settings.get(h.code());
            boolean enabled = s == null || s.enabled();
            String mode = s == null || s.approvalMode() == null ? "INHERIT" : s.approvalMode();
            out.add(new ToolMeta(h.code(), h.name(), h.description(), h.category(), h.sideEffect(), h.parametersSchema(),
                    enabled, mode, requiresApproval(mode, h.sideEffect())));
        }
        out.sort(Comparator.comparing(ToolMeta::category).thenComparing(ToolMeta::code));
        return out;
    }

    public ToolMeta findTool(String tenantId, String code) {
        if (code == null) {
            return null;
        }
        // 直接读配置即可，避免每次调用全量装配
        return listTools(tenantId).stream().filter(t -> t.code().equals(code)).findFirst().orElse(null);
    }

    static boolean requiresApproval(String mode, String sideEffect) {
        boolean dangerous = "DANGEROUS".equalsIgnoreCase(sideEffect);
        if (dangerous || "ALWAYS".equalsIgnoreCase(mode)) {
            return true;
        }
        if ("DIRECT".equalsIgnoreCase(mode)) {
            return false;
        }
        return "WRITE".equalsIgnoreCase(sideEffect) || dangerous;
    }

    public boolean isAllowed(CapabilityContext ctx, String code) {
        if (ctx.admin()) {
            return true;
        }
        return AiRules.aclAllowed(false, modelRepo.listAclRules(ctx.tenantId()), code, ctx.userId(), ctx.deptId(),
                roles(ctx.userId()), posts(ctx.userId()));
    }

    public List<ToolMeta> availableTools(CapabilityContext ctx, List<String> agentToolCodes) {
        Set<String> selected = agentToolCodes == null || agentToolCodes.isEmpty() ? Set.of("*")
                : Set.copyOf(agentToolCodes);
        boolean admin = ctx.admin();
        List<AclRule> rules = admin ? List.of() : modelRepo.listAclRules(ctx.tenantId());
        Set<Long> roleIds = admin ? Set.of() : roles(ctx.userId());
        Set<Long> postIds = admin ? Set.of() : posts(ctx.userId());
        return listTools(ctx.tenantId()).stream()
                .filter(ToolMeta::enabled)
                .filter(t -> selected.contains("*") || selected.contains(t.code()))
                .filter(t -> admin || AiRules.aclAllowed(false, rules, t.code(), ctx.userId(), ctx.deptId(), roleIds,
                        postIds))
                .toList();
    }

    /** 权限检查工具：按授权对象（全员/角色/部门/岗位/用户）模拟普通员工判断某工具是否可用，管理员不参与检查 */
    public Map<String, Object> checkAccess(String tenantId, String subjectType, String subjectId, String toolCode) {
        String st = subjectType == null ? "" : subjectType.trim().toUpperCase(java.util.Locale.ROOT);
        if (!List.of("ALL", "ROLE", "DEPT", "POSITION", "USER").contains(st)) {
            throw new org.flowengine.common.core.exception.ServiceException(
                    "[AI_CAP_008] 授权对象仅支持 全员(ALL) / 角色(ROLE) / 部门(DEPT) / 岗位(POSITION) / 用户(USER)");
        }
        String code = toolCode == null ? "" : toolCode.trim();
        if (code.isEmpty()) {
            throw new org.flowengine.common.core.exception.ServiceException("[AI_CAP_003] 请选择要检查的工具");
        }
        Long userId = null;
        Long deptId = null;
        Set<Long> roleIds = Set.of();
        Set<Long> postIds = Set.of();
        if (!"ALL".equals(st)) {
            Long sid = AiIds.parseLong(subjectId);
            if (sid == null) {
                throw new org.flowengine.common.core.exception.ServiceException(
                        "[AI_CAP_009] 请填写有效的角色/部门/岗位/用户 ID");
            }
            if ("ROLE".equals(st)) {
                roleIds = Set.of(sid);
            } else if ("DEPT".equals(st)) {
                deptId = sid;
            } else if ("POSITION".equals(st)) {
                postIds = Set.of(sid);
            } else {
                userId = sid;
                roleIds = roles(userId);
                postIds = posts(userId);
                deptId = modelRepo.findUserDeptId(userId);
            }
        }
        List<AclRule> rules = modelRepo.listAclRules(tenantId);
        boolean allowed = AiRules.aclAllowed(false, rules, code, userId, deptId, roleIds, postIds);
        String reason = allowed ? "命中 ALLOW 规则，允许调用" : "未命中允许规则或命中 DENY 规则，默认拒绝";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("allowed", allowed);
        out.put("effect", allowed ? "ALLOW" : "DENY");
        out.put("reason", reason);
        out.put("subjectType", st);
        out.put("subjectId", subjectId == null ? "" : subjectId);
        out.put("toolCode", code);
        return out;
    }

    public List<ToolSpec> toSpecs(List<ToolMeta> tools) {
        List<ToolSpec> out = new ArrayList<>();
        for (ToolMeta t : tools) {
            out.add(new ToolSpec(t.code(), t.name() + "。" + t.description(), t.schema()));
        }
        return out;
    }

    /**
     * 执行入口：ACL 校验 → 若需审批则创建审批单（冻结参数）→ 否则直接执行并审计。
     * 调用方负责记录 TOOL/APPROVAL 步骤。
     */
    public Outcome execute(CapabilityContext ctx, ToolMeta tool, Map<String, Object> args, Long agentId,
                           String resumeJson) {
        WaCapabilityHandler handler = handlers.get(tool.code());
        if (handler == null || !tool.enabled()) {
            return new Outcome("FAILED", "工具不存在或已停用：" + tool.code(), null, null, 0, false);
        }
        if (!isAllowed(ctx, tool.code())) {
            audit(ctx, agentId, tool.code(), args, null, false, 0, "无调用权限");
            return new Outcome("FAILED", "当前用户无权调用工具：" + tool.code(), null, null, 0, false);
        }
        if (tool.requiresApproval()) {
            return createApproval(ctx, tool, args, agentId, resumeJson);
        }
        return executeRaw(ctx, tool.code(), handler, args, agentId);
    }

    private Outcome createApproval(CapabilityContext ctx, ToolMeta tool, Map<String, Object> args, Long agentId,
                                   String resumeJson) {
        if (ctx.userId() == null) {
            return new Outcome("FAILED", "缺少操作人身份，无法提交审批", null, null, 0, false);
        }
        String paramsJson = AiJson.toJson(args);
        long approvalId = AiIds.next();
        LocalDateTime now = LocalDateTime.now();
        String summary = AiRules.maskSensitive(tool.name() + "：" + paramsJson);
        Approval approval = new Approval(approvalId, ctx.runId(), ctx.conversationId(), ctx.messageId(), ctx.userId(),
                ctx.deptId(), agentId, tool.code(), tool.name(), paramsJson, AiRules.digest(paramsJson),
                AiRules.truncate(summary, 900), "PENDING", null, null, null, null, null,
                now.plusHours(24), resumeJson, now);
        chatRepo.insertApproval(ctx.tenantId(), approval);
        return new Outcome("PENDING_APPROVAL", "已提交审批（单号 " + approvalId + "），等待审批人通过后执行",
                approvalId, null, 0, true);
    }

    /** 审批通过后以申请人身份执行（重新校验启用状态与 ACL，审计留痕） */
    public Outcome executeApproved(String tenantId, Long userId, Long deptId, Long runId, Long agentId,
                                   String toolCode, Map<String, Object> args) {
        ToolMeta tool = findTool(tenantId, toolCode);
        WaCapabilityHandler handler = handlers.get(toolCode);
        if (tool == null || handler == null || !tool.enabled()) {
            return new Outcome("FAILED", "工具不存在或已停用：" + toolCode, null, null, 0, false);
        }
        CapabilityContext ctx = new CapabilityContext(tenantId, userId, deptId, false, "approval", runId, null, null);
        if (!isAllowed(ctx, toolCode)) {
            audit(ctx, agentId, toolCode, args, null, false, 0, "审批执行时权限校验未通过");
            return new Outcome("FAILED", "执行时权限校验未通过：申请人已无权调用该工具", null, null, 0, false);
        }
        return executeRaw(ctx, toolCode, handler, args, agentId);
    }

    /** 管理端试调用：只读工具直接执行；写/危险工具必须显式确认，且跳过审批直接以调用者身份执行并审计 */
    public Outcome testInvoke(CapabilityContext ctx, String code, Map<String, Object> args, boolean confirm) {
        ToolMeta tool = findTool(ctx.tenantId(), code);
        WaCapabilityHandler handler = handlers.get(code);
        if (tool == null || handler == null) {
            throw new org.flowengine.common.core.exception.ServiceException("[AI_CAP_003] 工具不存在：" + code);
        }
        if (!tool.enabled()) {
            throw new org.flowengine.common.core.exception.ServiceException("[AI_CAP_004] 工具已停用，请先启用");
        }
        if (!isAllowed(ctx, code)) {
            throw new org.flowengine.common.core.exception.ServiceException("[AI_CAP_005] 当前用户无权调用该工具");
        }
        if (tool.requiresApproval() && !confirm) {
            throw new org.flowengine.common.core.exception.ServiceException(
                    "[AI_CAP_006] 该工具会产生写操作，试调用需勾选确认（将跳过审批直接以您的身份执行）");
        }
        return executeRaw(ctx, code, handler, args, null);
    }

    private Outcome executeRaw(CapabilityContext ctx, String toolCode, WaCapabilityHandler handler,
                               Map<String, Object> args, Long agentId) {
        long start = System.currentTimeMillis();
        Semaphore gate = gate();
        boolean acquired = false;
        try {
            acquired = gate.tryAcquire(Math.max(1L, acquireTimeoutMs), TimeUnit.MILLISECONDS);
            if (!acquired) {
                return fail(ctx, agentId, toolCode, args, start, "工具并发已达上限，请稍后重试");
            }
            Map<String, Object> safeArgs = args == null ? Map.of() : args;
            int attempts = "READ".equalsIgnoreCase(handler.sideEffect()) ? Math.max(0, readRetries) + 1 : 1;
            Exception last = null;
            for (int i = 0; i < attempts; i++) {
                Future<Map<String, Object>> future = null;
                try {
                    future = CAPABILITY_POOL.submit(() -> handler.execute(ctx, safeArgs));
                    Map<String, Object> result = future.get(Math.max(1L, timeoutMs), TimeUnit.MILLISECONDS);
                    String json = AiJson.toJson(result);
                    int dur = (int) (System.currentTimeMillis() - start);
                    audit(ctx, agentId, toolCode, args, json, true, dur, null);
                    return new Outcome("SUCCESS", json, null, json, dur, true);
                } catch (TimeoutException e) {
                    if (future != null) {
                        future.cancel(true);
                    }
                    last = new IllegalStateException("工具执行超时（" + timeoutMs + "ms）");
                    break;
                } catch (InterruptedException e) {
                    if (future != null) {
                        future.cancel(true);
                    }
                    Thread.currentThread().interrupt();
                    last = e;
                    break;
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    last = cause instanceof Exception ce ? ce : e;
                    if (cause instanceof IllegalArgumentException || !"READ".equalsIgnoreCase(handler.sideEffect())) {
                        break;
                    }
                }
            }
            String msg = last == null ? "未知错误" : last.getMessage() == null
                    ? last.getClass().getSimpleName() : last.getMessage();
            return fail(ctx, agentId, toolCode, args, start, msg);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return fail(ctx, agentId, toolCode, args, start, "工具调用被中断");
        } finally {
            if (acquired) {
                gate.release();
            }
        }
    }

    private Outcome fail(CapabilityContext ctx, Long agentId, String toolCode, Map<String, Object> args,
                         long start, String rawMessage) {
        int dur = (int) (System.currentTimeMillis() - start);
        String msg = AiRules.truncate(AiRules.maskSensitive(rawMessage), 300);
        audit(ctx, agentId, toolCode, args, null, false, dur, msg);
        return new Outcome("FAILED", "工具执行失败：" + msg, null, null, dur, false);
    }

    private Semaphore gate() {
        Semaphore g = concurrencyGate;
        if (g == null) {
            synchronized (this) {
                if (concurrencyGate == null) {
                    concurrencyGate = new Semaphore(Math.max(1, maxConcurrency));
                }
                g = concurrencyGate;
            }
        }
        return g;
    }

    private void audit(CapabilityContext ctx, Long agentId, String toolCode, Map<String, Object> args, String result,
                       boolean success, int durationMs, String error) {
        try {
            String argsJson = AiJson.toJson(args);
            String resultText = result == null ? error : result;
            chatRepo.insertAudit(ctx.tenantId(), new AuditLog(null, ctx.userId(), agentId, ctx.runId(), toolCode,
                    AiRules.digest(argsJson), AiRules.digest(resultText), success, durationMs, ctx.ip(), error,
                    LocalDateTime.now()));
        } catch (Exception ignore) {
            // 审计失败不阻断主流程
        }
    }

    private Set<Long> roles(Long userId) {
        return AiRules.toLongSet(modelRepo.listRoleIds(userId));
    }

    private Set<Long> posts(Long userId) {
        return AiRules.toLongSet(modelRepo.listPostIds(userId));
    }
}