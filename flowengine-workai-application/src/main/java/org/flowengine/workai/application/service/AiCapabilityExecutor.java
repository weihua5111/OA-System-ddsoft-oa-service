package org.flowengine.workai.application.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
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

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.model.SaRequest;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.context.model.SaStorage;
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
import org.flowengine.workai.domain.port.WaContextEnvelopePort;
import org.flowengine.workai.domain.port.WaEventBackbonePort;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 能力门面：元数据合并、ACL 判定、审批拦截、统一执行与审计。 */
@Service
public class AiCapabilityExecutor {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AiCapabilityExecutor.class);

    public record ToolMeta(String code, String name, String description, String category, String sideEffect,
                           String schema, boolean enabled, String approvalMode, boolean requiresApproval) {
    }

    /** status: SUCCESS / FAILED / PENDING_APPROVAL */
    public record Outcome(String status, String text, Long approvalId, String resultJson, int durationMs,
                          boolean success) {
    }

    private static final ExecutorService CAPABILITY_POOL = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * 请求线程的 Sa-Token 上下文快照。
     *
     * <p>Sa-Token 的上下文存储在线程本地（{@code SaTokenContextForThreadLocal}），
     * CAPABILITY_POOL 的虚拟线程拿不到调用线程的请求上下文，于是能力处理器里凡依赖
     * {@code LoginHelper}/{@code StpUtil}/{@code TenantHelper} 的调用都会退化成「未登录」
     * （例如内核能力经 Action 网关执行时被 {@code [ACTION_FORBIDDEN] 未登录} 拒绝，
     * 会议创建直接抛 SaTokenContext 未初始化）。这里在提交前捕获请求/响应/存储三个包装对象，
     * 在虚拟线程内重新绑定，执行结束立即清除，避免线程复用造成上下文串味。</p>
     */
    private record SaContextSnapshot(SaRequest request, SaResponse response, SaStorage storage) {
    }

    private static SaContextSnapshot captureSaContext() {
        try {
            SaTokenContext ctx = SaHolder.getContext();
            if (ctx == null || !ctx.isValid()) {
                return null;
            }
            return new SaContextSnapshot(ctx.getRequest(), ctx.getResponse(), ctx.getStorage());
        } catch (Exception e) {
            return null;
        }
    }

    private static void bindSaContext(SaContextSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        SaTokenContext ctx = SaHolder.getContext();
        if (ctx != null) {
            ctx.setContext(snapshot.request(), snapshot.response(), snapshot.storage());
        }
    }

    private static void clearSaContext(SaContextSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        try {
            SaTokenContext ctx = SaHolder.getContext();
            if (ctx != null) {
                ctx.clearContext();
            }
        } catch (Exception ignored) {
        }
    }

    private final java.util.Map<String, WaCapabilityHandler> handlers;
    private final AiModelAgentRepository modelRepo;
    private final AiChatRepository chatRepo;
    private final AiContractPrecheck contractPrecheck;
    private final AiContextTargetResolver contextTargetResolver;
    private final ObjectProvider<WaContextEnvelopePort> contextEnvelopeProvider;
    private final ObjectProvider<WaEventBackbonePort> eventBackboneProvider;
    private volatile Semaphore concurrencyGate;

    @Value("${workai.capability.max-concurrency:32}")
    private int maxConcurrency = 32;

    @Value("${workai.capability.acquire-timeout-ms:2000}")
    private long acquireTimeoutMs = 2000L;

    @Value("${workai.capability.timeout-ms:15000}")
    private long timeoutMs = 15000L;

    @Value("${workai.capability.read-retries:1}")
    private int readRetries = 1;

    @Value("${workai.context.envelope-enabled:true}")
    private boolean contextEnvelopeEnabled = true;

    @Value("${workai.context.token-budget:1200}")
    private int contextTokenBudget = 1200;

    public AiCapabilityExecutor(java.util.List<WaCapabilityHandler> handlerList, AiModelAgentRepository modelRepo,
                                AiChatRepository chatRepo, AiContractPrecheck contractPrecheck,
                                AiContextTargetResolver contextTargetResolver,
                                ObjectProvider<WaContextEnvelopePort> contextEnvelopeProvider,
                                ObjectProvider<WaEventBackbonePort> eventBackboneProvider) {
        this.handlers = new LinkedHashMap<>();
        for (WaCapabilityHandler h : handlerList) {
            this.handlers.putIfAbsent(h.code(), h);
        }
        this.modelRepo = modelRepo;
        this.chatRepo = chatRepo;
        this.contractPrecheck = contractPrecheck;
        this.contextTargetResolver = contextTargetResolver;
        this.contextEnvelopeProvider = contextEnvelopeProvider;
        this.eventBackboneProvider = eventBackboneProvider;
    }

    /** 契约预检计数快照（UNMAPPED / PRECHECK_OK / PRECHECK_DENIED / UNAVAILABLE / OFF）。 */
    public Map<String, Long> contractPrecheckStats() {
        return contractPrecheck == null ? Map.of() : contractPrecheck.stats();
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
            // 契约预检（W0-01）：以 dryRun 走一遍契约层的权限 / agent_allowed / Schema 校验并留痕。
            // 零副作用、不改变执行路径；预检自身异常已在 AiContractPrecheck 内吞掉并记为 UNAVAILABLE。
            if (contractPrecheck != null) {
                AiContractPrecheck.Verdict verdict = contractPrecheck.precheck(ctx, toolCode, safeArgs);
                log.debug("[契约预检] capability={} action={} status={} code={}",
                        verdict.capability(), verdict.action(), verdict.status(), verdict.code());
            }
            // D1-04-01：写能力必须经 Event Backbone 事务 Outbox 发布事件，适配器缺失时执行前拒绝
            WaEventBackbonePort eventBackbone = null;
            if (isWrite(handler)) {
                eventBackbone = eventBackboneProvider == null ? null : eventBackboneProvider.getIfAvailable();
                if (eventBackbone == null) {
                    return fail(ctx, agentId, toolCode, args, start, "事件骨干未装配，写能力拒绝绕开事件发布");
                }
            }
            // D1-02-01：能力执行上下文接入 Context Envelope（权限裁剪 / PII 脱敏 / Token 预算 / 缓存快照）
            EnvelopeOutcome envelope = buildContextEnvelope(ctx, toolCode, safeArgs);
            if (envelope.denied()) {
                return fail(ctx, agentId, toolCode, args, start, envelope.error());
            }
            int attempts = "READ".equalsIgnoreCase(handler.sideEffect()) ? Math.max(0, readRetries) + 1 : 1;
            SaContextSnapshot saContext = captureSaContext();
            Exception last = null;
            for (int i = 0; i < attempts; i++) {
                Future<Map<String, Object>> future = null;
                try {
                    future = CAPABILITY_POOL.submit(() -> {
                        bindSaContext(saContext);
                        try {
                            return handler.execute(ctx, safeArgs);
                        } finally {
                            clearSaContext(saContext);
                        }
                    });
                    Map<String, Object> result = future.get(Math.max(1L, timeoutMs), TimeUnit.MILLISECONDS);
                    Map<String, Object> delivered = applyContextEnvelope(result, envelope);
                    if (eventBackbone != null) {
                        publishWriteEvent(eventBackbone, ctx, toolCode, handler, safeArgs, delivered, agentId,
                                envelope);
                    }
                    String json = AiJson.toJson(delivered);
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

    private record EnvelopeOutcome(boolean denied, String error, String status, String detail,
                                   AiContextTargetResolver.Target target, Map<String, Object> envelope) {
        static EnvelopeOutcome skip(String status, String detail) {
            return new EnvelopeOutcome(false, null, status, detail, null, null);
        }

        static EnvelopeOutcome denied(String error) {
            return new EnvelopeOutcome(true, error, "DENIED", error, null, null);
        }

        static EnvelopeOutcome applied(AiContextTargetResolver.Target target, Map<String, Object> envelope) {
            return new EnvelopeOutcome(false, null, "APPLIED", null, target, envelope);
        }
    }

    private static boolean isWrite(WaCapabilityHandler handler) {
        return "WRITE".equalsIgnoreCase(handler.sideEffect()) || "DANGEROUS".equalsIgnoreCase(handler.sideEffect());
    }

    /**
     * 装配能力执行上下文信封：真实调用 ContextEnvelopeActionPort（经 WaContextEnvelopePort 适配器）。
     * 显式权限拒绝 (CONTEXT_FORBIDDEN) 阻断执行；其余异常/未定位到对象显式降级并留痕，绝不静默假装成功。
     */
    private EnvelopeOutcome buildContextEnvelope(CapabilityContext ctx, String toolCode, Map<String, Object> args) {
        if (!contextEnvelopeEnabled) {
            return EnvelopeOutcome.skip("DISABLED", "workai.context.envelope-enabled=false");
        }
        WaContextEnvelopePort port = contextEnvelopeProvider == null ? null : contextEnvelopeProvider.getIfAvailable();
        if (port == null) {
            return EnvelopeOutcome.skip("UNAVAILABLE", "ContextEnvelope 适配器未装配");
        }
        if (ctx == null || ctx.tenantId() == null || ctx.userId() == null) {
            return EnvelopeOutcome.skip("NO_IDENTITY", "缺少租户或操作人身份");
        }
        AiContextTargetResolver.Target target = contextTargetResolver == null
                ? null : contextTargetResolver.resolve(toolCode, args);
        if (target == null) {
            return EnvelopeOutcome.skip("NO_TARGET", "能力参数未定位到 Ontology 对象，跳过上下文信封");
        }
        try {
            Map<String, Object> envelope = port.build(target.objectType(), target.objectId(),
                    "capability:" + toolCode, contextTokenBudget, focusOf(args), "agent");
            if (envelope == null) {
                return EnvelopeOutcome.skip("EMPTY", "ContextEnvelope 返回为空");
            }
            return EnvelopeOutcome.applied(target, envelope);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (msg.contains("CONTEXT_FORBIDDEN") && !msg.contains("未登录")) {
                return EnvelopeOutcome.denied("上下文权限裁剪拒绝：" + msg);
            }
            log.warn("[能力上下文] capability={} objectType={} objectId={} 上下文信封降级：{}",
                    toolCode, target.objectType(), target.objectId(), msg);
            return EnvelopeOutcome.skip("DEGRADED", AiRules.truncate(msg, 200));
        }
    }

    private static String focusOf(Map<String, Object> args) {
        if (args == null) {
            return null;
        }
        for (String key : List.of("keyword", "query", "focus", "title", "name")) {
            Object value = args.get(key);
            if (value instanceof String s && !s.isBlank()) {
                return AiRules.truncate(s, 64);
            }
        }
        return null;
    }

    /**
     * 将上下文信封结果应用到能力输出：按 Policy/Context 权限裁剪结果脱敏敏感字段，
     * 并附上信封元信息（contextId / token 使用 / 缓存命中 / 降级原因），确保结果被真实消费。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> applyContextEnvelope(Map<String, Object> result, EnvelopeOutcome envelope) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (result != null) {
            out.putAll(result);
        }
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("status", envelope.status());
        if (envelope.detail() != null) {
            meta.put("detail", envelope.detail());
        }
        if (envelope.target() != null) {
            meta.put("objectType", envelope.target().objectType());
            meta.put("objectId", envelope.target().objectId());
        }
        if (envelope.envelope() != null) {
            Map<String, Object> env = envelope.envelope();
            meta.put("contextId", env.get("contextId"));
            meta.put("tokenBudget", env.get("tokenBudget"));
            meta.put("tokenUsed", env.get("tokenUsed"));
            meta.put("truncated", env.get("truncated"));
            meta.put("cacheHit", env.get("cacheHit"));
            meta.put("permissionFiltered", env.get("permissionFiltered"));
            List<String> masked = stringList(env.get("maskedFields"));
            meta.put("maskedFields", masked);
            if (!masked.isEmpty()) {
                Object maskedOut = maskCopy(out, new HashSet<>(masked));
                if (maskedOut instanceof Map<?, ?> mm) {
                    out.clear();
                    out.putAll((Map<String, Object>) mm);
                }
            }
        }
        out.put("_contextEnvelope", meta);
        return out;
    }

    private static Object maskCopy(Object node, Set<String> fields) {
        if (node instanceof Map<?, ?> raw) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : raw.entrySet()) {
                String key = String.valueOf(e.getKey());
                out.put(key, fields.contains(key) ? "***" : maskCopy(e.getValue(), fields));
            }
            return out;
        }
        if (node instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object item : list) {
                out.add(maskCopy(item, fields));
            }
            return out;
        }
        return node;
    }

    private void publishWriteEvent(WaEventBackbonePort backbone, CapabilityContext ctx, String toolCode,
                                   WaCapabilityHandler handler, Map<String, Object> args,
                                   Map<String, Object> delivered, Long agentId, EnvelopeOutcome envelope) {
        String argsDigest = AiRules.digest(AiJson.toJson(args == null ? Map.of() : args));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tenantId", ctx.tenantId());
        payload.put("userId", ctx.userId());
        payload.put("deptId", ctx.deptId());
        payload.put("runId", ctx.runId());
        payload.put("conversationId", ctx.conversationId());
        payload.put("messageId", ctx.messageId());
        payload.put("agentId", agentId);
        payload.put("capability", toolCode);
        payload.put("capabilityName", handler.name());
        payload.put("sideEffect", handler.sideEffect());
        payload.put("argsDigest", argsDigest);
        payload.put("resultDigest", AiRules.digest(AiJson.toJson(delivered == null ? Map.of() : delivered)));
        if (envelope != null && envelope.envelope() != null) {
            payload.put("contextId", envelope.envelope().get("contextId"));
        }
        String aggregateType = envelope != null && envelope.target() != null
                ? envelope.target().objectType() : toolCode;
        String aggregateId = envelope != null && envelope.target() != null
                ? String.valueOf(envelope.target().objectId()) : null;
        String correlationId = "ai:" + (ctx.runId() == null ? "-" : ctx.runId()) + ":" + toolCode + ":"
                + argsDigest;
        if (correlationId.length() > 120) {
            correlationId = correlationId.substring(0, 120);
        }
        Map<String, Object> published;
        try {
            published = backbone.publish("AiCapabilityWriteSucceeded", "1.0.0", aggregateType, aggregateId,
                    payload, correlationId);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            throw new IllegalStateException("[AI_EVENT_PUBLISH_FAILED] 写能力事件发布失败：" + msg);
        }
        if (published == null || published.get("outboxId") == null) {
            throw new IllegalStateException("[AI_EVENT_PUBLISH_FAILED] 事件骨干未返回 Outbox 记录");
        }
        Map<String, Object> marker = new LinkedHashMap<>();
        marker.put("eventType", "AiCapabilityWriteSucceeded");
        marker.put("outboxId", published.get("outboxId"));
        marker.put("eventId", published.get("eventId"));
        marker.put("correlationId", published.get("correlationId"));
        delivered.put("_eventBackbone", marker);
    }

    private static List<String> stringList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof java.util.Collection<?> collection) {
            for (Object item : collection) {
                if (item != null) {
                    out.add(String.valueOf(item));
                }
            }
        }
        return out;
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