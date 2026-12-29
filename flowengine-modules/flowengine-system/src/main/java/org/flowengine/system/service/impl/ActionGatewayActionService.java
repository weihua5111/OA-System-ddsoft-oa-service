package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Action Manifest 网关（D1-03-01 / D1-03-02）。
 * 契约唯一来源为 spec/actions/*.json 与 sys_action_definition 激活版本；
 * 统一承担注册/发现/版本/Schema 校验/五级风险/HITL/幂等/补偿/审计，业务执行委派给领域服务。
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ActionGatewayActionService implements ActionGatewayActionPort {

    private static final Logger log = LoggerFactory.getLogger(ActionGatewayActionService.class);

    private static final Set<String> RISKS = Set.of("L0", "L1", "L2", "L3", "L4");
    private static final Set<String> CAPABILITY_TYPES = Set.of("QUERY", "DRAFT", "COMMAND");
    private static final Pattern CODE = Pattern.compile("^[a-z][a-z0-9._-]{1,127}$");
    private static final Pattern SEMVER = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");
    private static final long SPEC_CACHE_TTL_MS = 60_000L;
    private static final int HITL_TTL_HOURS = 24;
    private static final int DEFAULT_AUDIT_LIMIT = 50;
    /**
     * 输出 Schema 校验专用的纯 JSON 树 Mapper：不复用容器里的全局 ObjectMapper
     * （后者按项目契约把 Number 统一序列化为 String，见 JacksonConfig#jackson2JavaTimeModule，
     * 会导致 integer/number 字段被误判为 string）。
     */
    private static final ObjectMapper SCHEMA_OUTPUT_MAPPER = createSchemaOutputMapper();

    private static ObjectMapper createSchemaOutputMapper() {
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        om.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return om;
    }

    private static final AtomicLong CALLS = new AtomicLong();
    private static final AtomicLong SPENT_NS = new AtomicLong();
    private static final AtomicLong REPLAYED = new AtomicLong();
    private static final AtomicLong DENIED = new AtomicLong();

    private final SysActionDefinitionMapper definitionMapper;
    private final SysActionInvocationMapper invocationMapper;
    private final SysActionHitlMapper hitlMapper;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<ActionExecutorPort> executorProvider;
    private final ObjectProvider<PolicyKernelActionPort> policyKernelProvider;
    private final ObjectProvider<EventBackboneActionPort> eventBackboneProvider;
    private final Map<String, Map<String, Object>> specManifests = new ConcurrentHashMap<>();
    private volatile long specLoadedAt = 0L;
    /**
     * 契约解析缓存（tenant|code|version → manifest）。网关热路径每次调用都要解析契约，
     * 不缓存则每次多一次 DB 往返；任何定义写入（register/activate）都会整体失效，避免读到旧契约。
     */
    private final Map<String, Map<String, Object>> manifestCache = new ConcurrentHashMap<>();
    private final Map<String, Long> manifestCacheAt = new ConcurrentHashMap<>();
    private static final long MANIFEST_CACHE_TTL_MS = 30_000L;
    /** 输入 Schema 文件缓存（ref → schema），避免每次调用读盘解析。 */
    private final Map<String, Map<String, Object>> schemaCache = new ConcurrentHashMap<>();
    private final Map<String, Long> schemaCacheAt = new ConcurrentHashMap<>();
    private static final long SCHEMA_CACHE_TTL_MS = 60_000L;

    public ActionGatewayActionService(SysActionDefinitionMapper definitionMapper,
                                      SysActionInvocationMapper invocationMapper,
                                      SysActionHitlMapper hitlMapper,
                                      ObjectMapper objectMapper,
                                      ObjectProvider<ActionExecutorPort> executorProvider,
                                      ObjectProvider<PolicyKernelActionPort> policyKernelProvider,
                                      ObjectProvider<EventBackboneActionPort> eventBackboneProvider) {
        this.definitionMapper = definitionMapper;
        this.invocationMapper = invocationMapper;
        this.hitlMapper = hitlMapper;
        this.objectMapper = objectMapper;
        this.executorProvider = executorProvider;
        this.policyKernelProvider = policyKernelProvider;
        this.eventBackboneProvider = eventBackboneProvider;
    }

    /**
     * 自身代理引用：用于在独立事务（REQUIRES_NEW）中落失败审计。
     * 单测直接 new 本类时该字段为 null，调用处回退到 this（无事务语义），不影响既有断言。
     */
    @Autowired(required = false)
    @Lazy
    private ActionGatewayActionService self;

    /**
     * 20261227-chenweihua：OA 六模块 AI 原生写入分级 / 灰度 / 一键关闭门禁（v5 9.5）。
     * 字段注入保持既有构造签名不变，单测直接 new 本类时为空即不启用治理。
     */
    @Autowired(required = false)
    private OaAiNativeGovernanceService oaAiNativeGovernance;

    /**
     * AI 原生审计账本（§9.3）：与业务事务同提交/同回滚；单测直接 new 本类时为空，不写审计表。
     */
    @Autowired(required = false)
    private D3AuditTrailService auditTrail;

    /** 非 Spring 装配（真实 PG 集成测试）时注入审计账本。 */
    public void setAuditTrail(D3AuditTrailService auditTrail) {
        this.auditTrail = auditTrail;
    }

    /** Agent Run 服务端确认台帐校验端口（§9.2）：单测直接 new 时为空，仅 invokeRunConfirmed 路径要求非空。 */
    @Autowired(required = false)
    private org.flowengine.workai.domain.port.WaRunConfirmationPort runConfirmationPort;

    public void setRunConfirmationPort(org.flowengine.workai.domain.port.WaRunConfirmationPort runConfirmationPort) {
        this.runConfirmationPort = runConfirmationPort;
    }

    /** Agent Run 确认记录上下文：非空时表示走 invokeRunConfirmed 路径，跳过 sys_action_hitl 闸门。 */
    private record RunConfirmation(String runCode, String stepId, String proposalId, String idempotencyKey) {
    }

    /**
     * 内核执行失败后的审计落库：必须走独立事务。
     *
     * <p>内核领域服务与本网关同处一个事务（REQUIRED），内核抛异常会把共享事务标记为 rollback-only。
     * 若在原事务里写 FAILED 调用单，它会随业务一起回滚（失败调用无审计）；若写完再正常返回，
     * 提交阶段会抛 {@code UnexpectedRollbackException}，把真实拒绝原因掩盖成服务端错误。
     * 因此失败审计必须在独立事务中落库，随后由调用方抛出异常让业务事务整体回滚。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordFailedInvocationInNewTransaction(String tenantId, String key, String code, String version,
                                                       String risk, String caller, boolean agent,
                                                       String paramsDigest, String error, long durationMs,
                                                       SysActionInvocation existing, String traceId) {
        SysActionInvocation row = recordInvocation(tenantId, key, code, version, risk, caller, agent,
            paramsDigest, "", "FAILED", error, durationMs, existing, traceId);
        if (auditTrail != null) {
            try {
                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("actionVersion", version);
                detail.put("risk", risk);
                detail.put("requestKey", key);
                detail.put("outcome", "FAILED");
                // 失败审计的 errorCode 优先取异常/错误前缀 [ACTION_...]（如 ACTION_OUTPUT_INVALID），
                // 未声明前缀时保持既有 ACTION_EXECUTION_FAILED 口径。
                String auditCode = "ACTION_EXECUTION_FAILED";
                if (error != null && error.startsWith("[")) {
                    int end = error.indexOf(']');
                    if (end > 1) {
                        auditCode = error.substring(1, end);
                    }
                }
                auditTrail.record(tenantId, code, traceId == null ? key : traceId, safeUserId(), agent ? "AGENT" : caller,
                    caller, row.getInvocationId(), null, null, paramsDigest, "", false,
                    (int) Math.min(Integer.MAX_VALUE, durationMs), auditCode, error,
                    false, detail);
            } catch (RuntimeException ignored) {
                // 失败审计写失败不得覆盖原始失败原因；调用单已落 FAILED
            }
        }
    }

    private void recordFailedInvocation(String tenantId, String key, String code, String version,
                                        String risk, String caller, boolean agent,
                                        String paramsDigest, String error, long durationMs,
                                        SysActionInvocation existing, String traceId) {
        ActionGatewayActionService proxy = self == null ? this : self;
        proxy.recordFailedInvocationInNewTransaction(tenantId, key, code, version, risk, caller, agent,
            paramsDigest, error, durationMs, existing, traceId);
    }

    /**
     * 同日 request_key 并发防重：在独立事务插入 EXECUTING 占位并立即提交（唯一约束 (tenant_id, request_key)）。
     * 并发冲突时唯一键报错由调用方捕获并转重放/ACTION_IN_PROGRESS，绝不双执行。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public SysActionInvocation claimNewInvocationInNewTransaction(String tenantId, String key, String code,
                                                                  String version, String risk, String caller,
                                                                  boolean agent, String paramsDigest, String traceId) {
        SysActionInvocation inv = new SysActionInvocation();
        inv.setTenantId(tenantId);
        inv.setRequestKey(key);
        inv.setActionCode(code);
        inv.setVersion(version);
        inv.setRisk(risk);
        inv.setCaller(caller == null ? "classic" : caller);
        inv.setAgentAllowed(agent);
        inv.setStatus("EXECUTING");
        inv.setParamsDigest(paramsDigest);
        inv.setResultDigest("");
        inv.setDurationMs(0);
        inv.setErrorMessage(null);
        inv.setTraceId(traceId == null ? key : traceId);
        inv.setCreatedAt(LocalDateTime.now());
        invocationMapper.insert(inv);
        return inv;
    }

    private SysActionInvocation claimNewInvocation(String tenantId, String key, String code, String version,
                                                   String risk, String caller, boolean agent,
                                                   String paramsDigest, String traceId) {
        ActionGatewayActionService proxy = self == null ? this : self;
        return proxy.claimNewInvocationInNewTransaction(tenantId, key, code, version, risk, caller, agent,
            paramsDigest, traceId);
    }

    /** 待确认单凭有效确认码执行前，条件更新 PENDING_CONFIRMATION -> EXECUTING，独立事务提交防并发双执行。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean claimPendingInvocationInNewTransaction(String tenantId, Long invocationId, String traceId) {
        int updated = invocationMapper.update(null, new LambdaUpdateWrapper<SysActionInvocation>()
            .eq(SysActionInvocation::getTenantId, tenantId)
            .eq(SysActionInvocation::getInvocationId, invocationId)
            .eq(SysActionInvocation::getStatus, "PENDING_CONFIRMATION")
            .set(SysActionInvocation::getStatus, "EXECUTING")
            .set(SysActionInvocation::getTraceId, traceId));
        return updated == 1;
    }

    private boolean claimPendingInvocation(String tenantId, Long invocationId, String traceId) {
        ActionGatewayActionService proxy = self == null ? this : self;
        return proxy.claimPendingInvocationInNewTransaction(tenantId, invocationId, traceId);
    }

    /**
     * 确认单超时升级（ESCALATED）必须走独立事务落库。
     *
     * <p>confirm() 过期分支在置 ESCALATED 后立刻抛 {@code ACTION_CONFIRM_EXPIRED}，而本类类级
     * {@code @Transactional(rollbackFor = Exception.class)} 会把同一事务里的 updateById 一并回滚，
     * 导致库里状态仍是 WAIT_CONFIRM（升级记录丢失）。这里用 REQUIRES_NEW 提交这次状态更新，
     * 使「过期确认码被拒」与「升级人工处理已留痕」同时成立。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void escalateHitlInNewTransaction(Long hitlId, LocalDateTime now) {
        SysActionHitl fresh = hitlMapper.selectById(hitlId);
        if (fresh == null) {
            return;
        }
        fresh.setState("ESCALATED");
        fresh.setUpdatedAt(now);
        hitlMapper.updateById(fresh);
    }

    /** 单测直接 new 本类时 self 为 null，回退到 this（无事务语义），与 recordFailedInvocation 同一约定。 */
    private void escalateHitl(Long hitlId, LocalDateTime now) {
        ActionGatewayActionService proxy = self == null ? this : self;
        proxy.escalateHitlInNewTransaction(hitlId, now);
    }

    @Override
    public Map<String, Object> register(String actionCode, String version, Map<String, Object> manifest) {
        requirePermission("system:config:edit");
        String code = requireCode(actionCode);
        String ver = requireVersion(version);
        if (manifest == null || manifest.isEmpty()) {
            throw new ServiceException("[ACTION_MANIFEST_REQUIRED] Manifest 不能为空");
        }
        validateManifest(code, ver, manifest);
        String tenantId = TenantIsolationGuard.requireTenantId();
        Long exists = definitionMapper.selectCount(new LambdaQueryWrapper<SysActionDefinition>()
            .eq(SysActionDefinition::getTenantId, tenantId)
            .eq(SysActionDefinition::getActionCode, code)
            .eq(SysActionDefinition::getVersion, ver));
        if (exists != null && exists > 0) {
            throw new ServiceException("[ACTION_VERSION_EXISTS] 版本已存在: " + code + "@" + ver);
        }
        String json = toJson(manifest);
        SysActionDefinition def = new SysActionDefinition();
        def.setTenantId(tenantId);
        def.setActionCode(code);
        def.setVersion(ver);
        def.setObjectType(text(manifest.get("object_type")));
        def.setDisplayName(text(manifest.get("display_name")));
        def.setRisk(text(manifest.get("risk")));
        def.setManifestJson(json);
        def.setChecksum(sha256(json));
        def.setStatus("ACTIVE");
        def.setCreatedBy(safeUserId());
        def.setCreatedAt(LocalDateTime.now());
        def.setActivatedAt(LocalDateTime.now());
        // 同一 action 仅保留一个 ACTIVE 版本
        List<SysActionDefinition> actives = definitionMapper.selectList(new LambdaQueryWrapper<SysActionDefinition>()
            .eq(SysActionDefinition::getTenantId, tenantId)
            .eq(SysActionDefinition::getActionCode, code)
            .eq(SysActionDefinition::getStatus, "ACTIVE"));
        for (SysActionDefinition old : actives) {
            old.setStatus("INACTIVE");
            definitionMapper.updateById(old);
        }
        definitionMapper.insert(def);
        invalidateManifestCache();
        return describe(def, manifest);
    }

    @Override
    public Map<String, Object> activate(String actionCode, String version) {
        requirePermission("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysActionDefinition target = oneDefinition(tenantId, requireCode(actionCode), requireVersion(version));
        List<SysActionDefinition> actives = definitionMapper.selectList(new LambdaQueryWrapper<SysActionDefinition>()
            .eq(SysActionDefinition::getTenantId, tenantId)
            .eq(SysActionDefinition::getActionCode, target.getActionCode())
            .eq(SysActionDefinition::getStatus, "ACTIVE"));
        for (SysActionDefinition old : actives) {
            old.setStatus("INACTIVE");
            definitionMapper.updateById(old);
        }
        target.setStatus("ACTIVE");
        target.setActivatedAt(LocalDateTime.now());
        definitionMapper.updateById(target);
        invalidateManifestCache();
        return describe(target, parseManifest(target.getManifestJson()));
    }

    @Override
    public Map<String, Object> discover(String agentAllowed, String risk, String capabilityType) {
        requireLogin();
        String tenantId = TenantIsolationGuard.requireTenantId();
        reloadSpecs();
        Map<String, Map<String, Object>> all = new LinkedHashMap<>(specManifests);
        // 数据库激活版本优先覆盖同名契约（支持运行时版本化注册）
        for (SysActionDefinition def : definitionMapper.selectList(new LambdaQueryWrapper<SysActionDefinition>()
                .eq(SysActionDefinition::getTenantId, tenantId)
                .eq(SysActionDefinition::getStatus, "ACTIVE"))) {
            all.put(def.getActionCode(), parseManifest(def.getManifestJson()));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> m : all.values()) {
            if (agentAllowed != null && !agentAllowed.isBlank()
                    && !agentAllowed.equalsIgnoreCase(String.valueOf(m.get("agent_allowed")))) {
                continue;
            }
            if (risk != null && !risk.isBlank() && !RISKS.contains(risk.trim().toUpperCase())) {
                throw new ServiceException("[ACTION_RISK_INVALID] 风险等级非法: " + risk);
            }
            if (risk != null && !risk.isBlank() && !risk.trim().equalsIgnoreCase(text(m.get("risk")))) {
                continue;
            }
            if (capabilityType != null && !capabilityType.isBlank()
                    && !capabilityType.trim().equalsIgnoreCase(text(m.get("capability_type")))) {
                continue;
            }
            out.add(m);
        }
        out.sort(Comparator.comparing(m -> text(m.get("action"))));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", out.size());
        result.put("sourceOfTruth", "spec/actions + sys_action_definition(ACTIVE)");
        result.put("actions", out);
        return result;
    }

    @Override
    public Map<String, Object> manifest(String actionCode, String version) {
        requireLogin();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = requireCode(actionCode);
        Map<String, Object> m = resolveManifest(tenantId, code, version);
        if (m == null) {
            // 规范 §11.3：未注册/未启用/版本不匹配统一 ACTION_NOT_FOUND（404），不得自造近义词
            throw new ServiceException("[ACTION_NOT_FOUND] 未注册 Action: " + code);
        }
        return m;
    }

    @Override
    public Map<String, Object> invoke(String actionCode, String version, Map<String, Object> args,
                                      String requestKey, String caller, boolean agent,
                                      String confirmCode, Boolean dryRun) {
        String code = requireCode(actionCode);
        String key = requireRequestKey(requestKey);
        // traceId 与 request_key 对齐（D1-12-03 既有口径：sys_action_invocation.trace_id == request_key），
        // 同时作为 Outbox correlationId 与审计账本 biz_code 的串联键。
        String traceId = key;
        Map<String, Object> out = invokeFlow(code, key, version, args, caller, agent, confirmCode, dryRun, traceId,
            null);
        out.putIfAbsent("traceId", traceId);
        if (!out.containsKey("auditId")) {
            String auditId = recordOutcomeAudit(traceId, code, version, args, caller, agent, out, 0L);
            if (auditId != null) {
                out.put("auditId", auditId);
            }
        }
        return out;
    }

    @Override
    public Map<String, Object> invokeRunConfirmed(String actionCode, String version, Map<String, Object> args,
                                                  String requestKey, String caller, boolean agent,
                                                  String runCode, String stepId, String proposalId,
                                                  String idempotencyKey, Boolean dryRun) {
        String code = requireCode(actionCode);
        String key = requireRequestKey(requestKey);
        String traceId = key;
        Map<String, Object> out = invokeFlow(code, key, version, args, caller, agent, null, dryRun, traceId,
            new RunConfirmation(runCode, stepId, proposalId, idempotencyKey));
        out.putIfAbsent("traceId", traceId);
        if (!out.containsKey("auditId")) {
            String auditId = recordOutcomeAudit(traceId, code, version, args, caller, agent, out, 0L);
            if (auditId != null) {
                out.put("auditId", auditId);
            }
        }
        return out;
    }

    private Map<String, Object> invokeFlow(String code, String key, String version, Map<String, Object> args,
                                           String caller, boolean agent, String confirmCode, Boolean dryRun,
                                           String traceId, RunConfirmation runConfirmation) {
        long start = System.nanoTime();
        CALLS.incrementAndGet();
        try {
            LoginUser user = requireLogin();
            String tenantId = TenantIsolationGuard.requireTenantId();
            boolean dry = Boolean.TRUE.equals(dryRun);
            Map<String, Object> m = resolveManifest(tenantId, code, version);
            if (m == null) {
                return deny("ACTION_NOT_FOUND", "未注册 Action: " + code);
            }
            String risk = text(m.get("risk"));

            // 1) 权限校验（Manifest 声明的权限码，超管放行）+ D1-05-01 Policy Kernel 决策门禁：
            //    传统 RBAC 与 Policy 判定必须一致，任一不一致都显式拒绝而不是放行。
            boolean rbacAllowed = hasAnyPermission(user, stringList(m.get("permissions")));
            PolicyOutcome policy = evaluatePolicy(user, tenantId, code, key, risk, m, args, rbacAllowed);
            if (!policy.allowed()) {
                return deny(policy.code(), policy.message());
            }
            // 2) Agent 放行校验：agent_allowed=false 或 L4 禁止 Agent 自动执行
            boolean agentAllowed = Boolean.TRUE.equals(m.get("agent_allowed"));
            if (agent && (!agentAllowed || "L4".equals(risk))) {
                return deny("ACTION_AGENT_FORBIDDEN", "L4 或 agent_allowed=false 的能力禁止 Agent 自动执行: " + code);
            }
            // 2.5) OA 六模块 AI 原生写入分级 / 灰度 / 一键关闭（v5 9.5 G0～G2）：
            //      只作用于六模块已登记 Action；经典 REST 不经过本网关，关闭后不受影响。
            if (oaAiNativeGovernance != null) {
                OaAiNativeGovernanceService.Decision gate = oaAiNativeGovernance.check(code,
                        text(m.get("capability_type")), risk, dry, agent, tenantId, user);
                if (!gate.allowed()) {
                    return deny(gate.code(), gate.message());
                }
            }
            // 3) 参数 Schema 校验（规范 §11.3：入参 Schema/格式错误统一返回 ACTION_INPUT_INVALID 422，零副作用）
            String schemaErr = validateInput(m, args);
            if (schemaErr != null) {
                return deny("ACTION_INPUT_INVALID", schemaErr);
            }
            String paramsDigest = sha256(toJson(args == null ? Map.of() : args));

            // 4) dry-run：只做校验与影响预览，不落幂等记录、不写业务表/Outbox；先于幂等判断。
            if (dry) {
                if (!Boolean.TRUE.equals(m.get("dry_run"))) {
                    return deny("ACTION_DRY_RUN_UNSUPPORTED", "Action 契约未声明支持 dry_run: " + code);
                }
                Map<String, Object> dryOut = dryRunResult(m, code, risk, paramsDigest, agent);
                dryOut.put("traceId", traceId);
                return dryOut;
            }

            // 5) 幂等：同 (tenant, requestKey) 重复调用不产生重复业务结果
            SysActionInvocation existing = invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
                .eq(SysActionInvocation::getTenantId, tenantId)
                .eq(SysActionInvocation::getRequestKey, key));
            SysActionInvocation pendingInv = null;
            if (existing != null) {
                if (!paramsDigest.equals(existing.getParamsDigest())) {
                    return deny("ACTION_IDEMPOTENCY_CONFLICT", "request_key 复用且参数摘要不一致");
                }
                if ("SUCCESS".equals(existing.getStatus())) {
                    REPLAYED.incrementAndGet();
                    return replay(existing, m);
                }
                if ("EXECUTING".equals(existing.getStatus())) {
                    SysActionInvocation settled = awaitInvocationSettled(tenantId, key, 1500L);
                    if (settled != null && "SUCCESS".equals(settled.getStatus())) {
                        REPLAYED.incrementAndGet();
                        return replay(settled, m);
                    }
                    return deny("ACTION_IN_PROGRESS", "同一 request_key 正在执行中，请稍后重试");
                }
                if ("PENDING_CONFIRMATION".equals(existing.getStatus())) {
                    // 已生成确认单：允许凭确认码再次驱动同一 request_key，不重复建单（唯一键约束）。
                    pendingInv = existing;
                } else {
                    return deny("ACTION_IN_PROGRESS", "同一 request_key 正在处理中或已确认待执行");
                }
            }

            // 6) 五级风险 / HITL 闸门：
            //    - 原路径（runConfirmation == null）：走网关自身 sys_action_hitl 确认单，行为不变；
            //    - Agent Run 路径（runConfirmation != null）：以服务端确认台帐（fe_ai_approval）取代，
            //      端口未装配或记录不匹配一律 fail-closed 拒绝（§9.2）。
            if (runConfirmation != null) {
                if (runConfirmationPort == null) {
                    return deny("ACTION_APPROVAL_REQUIRED", "服务端确认校验端口未装配，拒绝执行写动作: " + code);
                }
                boolean confirmed;
                try {
                    confirmed = runConfirmationPort.isConfirmed(tenantId, runConfirmation.runCode(),
                            runConfirmation.stepId(), runConfirmation.proposalId(),
                            runConfirmation.idempotencyKey(), code, args == null ? Map.of() : args);
                } catch (RuntimeException e) {
                    return deny("ACTION_APPROVAL_REQUIRED", "服务端确认记录校验失败，拒绝执行: " + code);
                }
                if (!confirmed) {
                    return deny("ACTION_APPROVAL_REQUIRED", "缺少有效的服务端确认/审批记录，拒绝执行: " + code);
                }
            } else {
                String hitlDecision = hitlGate(tenantId, code, m, risk, confirmCode, user.getUserId());
                if (!"ALLOW".equals(hitlDecision)) {
                    return pendingOrDeny(hitlDecision, tenantId, code, risk, paramsDigest, key,
                        caller, agent, args, m, user.getUserId(), pendingInv, traceId);
                }
            }

            // D1-04-01：写 Action 声明的事件必须走 Event Backbone 事务 Outbox，不允许绕开
            List<String> declaredEvents = stringList(m.get("events"));
            boolean writeAction = !"QUERY".equalsIgnoreCase(text(m.get("capability_type"))) || !"L0".equals(risk);
            EventBackboneActionPort eventBackbone = null;
            if (writeAction && !declaredEvents.isEmpty()) {
                eventBackbone = eventBackboneProvider == null ? null : eventBackboneProvider.getIfAvailable();
                if (eventBackbone == null) {
                    return deny("ACTION_EVENT_BACKBONE_UNAVAILABLE",
                        "Event Backbone 未装配，写 Action 拒绝绕开事件发布: " + code);
                }
            }
            // 7) 执行委派给确定性领域服务
            ActionExecutorPort executor = executorProvider.getIfAvailable();
            if (executor == null) {
                return deny("ACTION_EXECUTOR_UNAVAILABLE", "Action 执行器未装配: " + code);
            }
            // 7.5) 并发幂等占位：先提交 EXECUTING 占位再执行业务，同 key 并发仅一个成功执行。
            SysActionInvocation claimed;
            if (pendingInv != null) {
                boolean won = claimPendingInvocation(tenantId, pendingInv.getInvocationId(), traceId);
                if (!won) {
                    SysActionInvocation settled = awaitInvocationSettled(tenantId, key, 1500L);
                    if (settled != null && "SUCCESS".equals(settled.getStatus())) {
                        REPLAYED.incrementAndGet();
                        return replay(settled, m);
                    }
                    return deny("ACTION_IN_PROGRESS", "同一 request_key 已被并发执行");
                }
                pendingInv.setStatus("EXECUTING");
                pendingInv.setTraceId(traceId);
                claimed = pendingInv;
            } else {
                try {
                    claimed = claimNewInvocation(tenantId, key, code, text(m.get("version")), risk,
                        caller, agent, paramsDigest, traceId);
                } catch (RuntimeException e) {
                    if (!isDuplicateKey(e)) {
                        throw e;
                    }
                    SysActionInvocation settled = awaitInvocationSettled(tenantId, key, 1500L);
                    if (settled == null) {
                        settled = findInvocation(tenantId, key);
                    }
                    if (settled != null && !paramsDigest.equals(settled.getParamsDigest())) {
                        return deny("ACTION_IDEMPOTENCY_CONFLICT", "request_key 复用且参数摘要不一致");
                    }
                    if (settled != null && "SUCCESS".equals(settled.getStatus())) {
                        REPLAYED.incrementAndGet();
                        return replay(settled, m);
                    }
                    return deny("ACTION_IN_PROGRESS", "同一 request_key 并发处理中");
                }
            }
            long execStart = System.nanoTime();
            Map<String, Object> business;
            // 领域服务在网关执行期间申报的真实事件暂存于此，由网关经 Event Backbone 统一发布一次（避免 Outbox 双写）。
            ActionGatewayExecutionScope.Scope captureScope = ActionGatewayExecutionScope.open();
            try {
                business = executor.execute(code, args == null ? Map.of() : args, tenantId, user.getUserId());
            } catch (Exception e) {
                String msg = safeMessage(e);
                // 内核失败已把共享事务标记 rollback-only：失败审计走独立事务落库，
                // 随后抛出异常让业务事务整体回滚（不得在此返回 deny 后再提交，那会抛 UnexpectedRollbackException）。
                recordFailedInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                    paramsDigest, msg, (System.nanoTime() - start) / 1_000_000L, claimed, traceId);
                // G-03：权限类异常保留 403 语义（控制器把 [ACTION_FORBIDDEN] 映射为 HTTP 403），
                // 不再与普通执行失败一起统一包成 [ACTION_EXECUTION_FAILED]→422；其余失败维持 422。
                throw new ServiceException(classifyExecutionFailure(e, msg));
            } finally {
                captureScope.close();
            }
            List<ActionGatewayExecutionScope.CapturedEvent> capturedEvents = captureScope.events();
            // 规范 §6.3 / §7.2 步骤 12 / B-03：运行态按 output_schema 强校验领域输出；
            // 不符即视为实现缺陷：独立事务落 FAILED 调用单与失败审计、告警日志，并抛出异常让主事务（业务写入/Outbox/审计）整体回滚。
            String outputErr = validateOutput(m, business);
            if (outputErr != null) {
                String msg = "输出不符合 Schema: " + outputErr;
                recordFailedInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                    paramsDigest, "[ACTION_OUTPUT_INVALID] " + msg,
                    (System.nanoTime() - start) / 1_000_000L, claimed, traceId);
                log.error("[ACTION_OUTPUT_INVALID] action={} traceId={} error={}", code, traceId, outputErr);
                throw new ServiceException("[ACTION_OUTPUT_INVALID] " + msg);
            }
            Map<String, Object> delivered = business;
            List<String> maskedFields = List.of();
            if (!policy.maskFields().isEmpty()) {
                PolicyKernelActionPort kernel = policyKernelProvider.getIfAvailable();
                Map<String, Object> maskResult = kernel.fieldMaskRuntime(policy.maskFields());
                maskedFields = stringList(maskResult == null ? null : maskResult.get("maskedFields"));
                delivered = maskFields(business, new java.util.HashSet<>(maskedFields));
            }
            String resultJson = toJson(delivered);
            String resultDigest = sha256(resultJson);
            List<String> eventIds = new ArrayList<>();
            if (!capturedEvents.isEmpty()) {
                // 领域服务申报的事件必须是本 Action 契约声明事件的子集（禁止契约外多余事件）；
                // 声明事件为分支并集（如 d30102.decide）时只发布本次真实发生的那一条。
                Set<String> declaredSet = new HashSet<>(declaredEvents);
                List<String> undeclared = capturedEvents.stream()
                    .map(ActionGatewayExecutionScope.CapturedEvent::eventType)
                    .filter(t -> !declaredSet.contains(t)).distinct().toList();
                if (!undeclared.isEmpty()) {
                    String msg = "领域事件未在 Action 契约声明: " + undeclared;
                    recordFailedInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                        paramsDigest, msg, (System.nanoTime() - start) / 1_000_000L, claimed, traceId);
                    throw new ServiceException("[ACTION_EVENT_UNDECLARED] " + msg);
                }
                if (eventBackbone == null) {
                    eventBackbone = eventBackboneProvider == null ? null : eventBackboneProvider.getIfAvailable();
                }
                if (eventBackbone == null) {
                    String msg = "Event Backbone 未装配，无法发布领域事件: " + code;
                    recordFailedInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                        paramsDigest, msg, (System.nanoTime() - start) / 1_000_000L, claimed, traceId);
                    throw new ServiceException("[ACTION_EVENT_BACKBONE_UNAVAILABLE] " + msg);
                }
            }
            if (eventBackbone != null) {
                try {
                    if (!capturedEvents.isEmpty()) {
                        eventIds = publishCapturedEvents(eventBackbone, capturedEvents, m, code, risk, key, caller, agent,
                            user.getUserId(), tenantId, args, delivered, paramsDigest, resultDigest, traceId);
                    } else {
                        eventIds = publishActionEvents(eventBackbone, declaredEvents, m, code, risk, key, caller, agent,
                            user.getUserId(), tenantId, args, delivered, paramsDigest, resultDigest, traceId);
                    }
                } catch (RuntimeException e) {
                    recordFailedInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                        paramsDigest, safeMessage(e), (System.nanoTime() - start) / 1_000_000L, claimed, traceId);
                    throw e;
                }
            }
            long elapsedMs = Math.max(0L, (System.nanoTime() - start) / 1_000_000L);
            // 先写审计（同事务），成功后再将调用单由 EXECUTING 置 SUCCESS：
            // 若审计写失败，主事务尚未锁定调用单行，失败审计 REQUIRES_NEW 不会与主事务互相等待。
            String auditId;
            try {
                auditId = recordSuccessAudit(tenantId, traceId, code, text(m.get("version")), risk,
                    text(m.get("capability_type")), caller, agent, user.getUserId(), key, paramsDigest,
                    resultDigest, elapsedMs, declaredEvents, eventIds, args, maskedFields, delivered,
                    confirmCode, claimed.getInvocationId());
            } catch (RuntimeException e) {
                recordFailedInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                    paramsDigest, safeMessage(e), elapsedMs, claimed, traceId);
                throw e;
            }
            SysActionInvocation inv = recordInvocation(tenantId, key, code, text(m.get("version")), risk,
                caller, agent, paramsDigest, resultDigest, "SUCCESS", null, elapsedMs, claimed, traceId);
            SPENT_NS.addAndGet(System.nanoTime() - execStart);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "SUCCESS");
            out.put("invocationId", inv.getInvocationId());
            out.put("action", code);
            out.put("version", m.get("version"));
            out.put("risk", risk);
            out.put("idempotentReplay", false);
            out.put("traceId", traceId);
            if (auditId != null) {
                out.put("auditId", auditId);
            }
            out.put("confirmation", requiresConfirmation(risk, m) ? "CONFIRMED" : "NOT_REQUIRED");
            out.put("result", delivered);
            if (!maskedFields.isEmpty()) {
                out.put("maskedFields", maskedFields);
            }
            if (policy.decisionId() != null) {
                out.put("policyDecisionId", policy.decisionId());
            }
            if (policy.policyVersion() != null) {
                out.put("policy", policy.policyVersion());
            }
            if (!policy.obligations().isEmpty()) {
                out.put("obligations", policy.obligations());
            }
            if (eventBackbone != null) {
                out.put("eventsPublished", declaredEvents);
            }
            return out;
        } catch (ServiceException e) {
            DENIED.incrementAndGet();
            throw e;
        }
    }

    @Override
    public Map<String, Object> confirm(Long hitlId, String decision, Long approverId, boolean dualReview) {
        LoginUser operator = requireLogin();
        if (!hasPermission(operator, "system:config:edit")
                && !classicRestSelfConfirmEligible(operator, hitlId, decision, approverId)) {
            // 20261227-chenweihua：保留原缺权限失败语义与文案，仅对受限经典 REST 本人自确认放行。
            throw new ServiceException("[ACTION_FORBIDDEN] 缺少权限: system:config:edit");
        }
        TenantIsolationGuard.requireTenantId();
        if (hitlId == null) {
            throw new ServiceException("[ACTION_HITL_REQUIRED] 缺少确认单号");
        }
        String d = decision == null ? "" : decision.trim().toUpperCase();
        if (!List.of("APPROVE", "REJECT", "ESCALATE").contains(d)) {
            throw new ServiceException("[ACTION_DECISION_INVALID] decision 仅支持 APPROVE / REJECT / ESCALATE");
        }
        SysActionHitl h = hitlMapper.selectById(hitlId);
        if (h == null) {
            throw new ServiceException("[ACTION_HITL_NOT_FOUND] 确认单不存在");
        }
        Long effectiveApproverId = approverId != null ? approverId : safeUserId();
        LocalDateTime now = LocalDateTime.now();
        if ("WAIT_CONFIRM".equals(h.getState()) || "WAIT_DUAL_REVIEW".equals(h.getState())) {
            if (h.getExpireTime() != null && now.isAfter(h.getExpireTime())) {
                // 独立事务落 ESCALATED：下面抛出的 ServiceException 会回滚本方法事务，
                // 写在当前事务里的 updateById 会随之丢失（见 escalateHitlInNewTransaction 注释）。
                escalateHitl(h.getHitlId(), now);
                h.setState("ESCALATED");
                h.setUpdatedAt(now);
                throw new ServiceException("[ACTION_CONFIRM_EXPIRED] 确认已超时并升级人工处理");
            }
        }
        if ("APPROVE".equals(d)) {
            Map<String, Object> manifest = resolveManifest(h.getTenantId(), h.getActionCode(), null);
            boolean highRisk = "L4".equals(h.getRisk())
                || (manifest != null && Boolean.TRUE.equals(manifest.get("requires_human_approval")));
            // P0-1 安全加固：是否双人复核必须由服务端按确认单风险等级与契约判定。
            // 入参 dualReview 完全由调用方/客户端可控，保留在签名中仅为接口兼容，不参与任何分支，
            // 防止 L4 动作被 dualReview=false 降级为单人批准直接执行。
            boolean dualRequired = highRisk;
            if (effectiveApproverId != null && h.getFirstApproverId() != null
                    && effectiveApproverId.equals(h.getFirstApproverId())) {
                throw new ServiceException("[ACTION_DUAL_REVIEW_REQUIRED] 双人复核不得由同一审批人完成");
            }
            if (dualRequired && "WAIT_CONFIRM".equals(h.getState())) {
                h.setFirstApproverId(effectiveApproverId);
                h.setApprove1At(now);
                h.setState("WAIT_DUAL_REVIEW");
            } else if (dualRequired && "WAIT_DUAL_REVIEW".equals(h.getState())) {
                h.setSecondApproverId(effectiveApproverId);
                h.setApprove2At(now);
                h.setState("APPROVED");
            } else {
                h.setFirstApproverId(effectiveApproverId);
                h.setApprove1At(now);
                h.setState("APPROVED");
            }
        } else if ("REJECT".equals(d)) {
            h.setState("REJECTED");
        } else {
            h.setState("ESCALATED");
        }
        h.setUpdatedAt(now);
        hitlMapper.updateById(h);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hitlId", h.getHitlId());
        out.put("action", h.getActionCode());
        out.put("state", h.getState());
        out.put("risk", h.getRisk());
        return out;
    }

    @Override
    public Map<String, Object> compensate(Long invocationId, Map<String, Object> args) {
        requirePermission("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (invocationId == null) {
            throw new ServiceException("[ACTION_INVOCATION_REQUIRED] 缺少调用单号");
        }
        SysActionInvocation inv = invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
            .eq(SysActionInvocation::getTenantId, tenantId)
            .eq(SysActionInvocation::getInvocationId, invocationId));
        if (inv == null) {
            throw new ServiceException("[ACTION_INVOCATION_NOT_FOUND] 调用记录不存在");
        }
        if (!"SUCCESS".equals(inv.getStatus())) {
            throw new ServiceException("[ACTION_COMPENSATE_INVALID] 仅成功调用可补偿");
        }
        // 版本解析兜底：调用单记录的是执行时的版本号，定义表可能已无该精确版本行（契约来自 spec/actions）。
        // 精确版本找不到时回退到 ACTIVE 定义/契约，并如实标注版本回退，绝不因版本行缺失让补偿不可用。
        Map<String, Object> m = resolveManifestLenient(tenantId, inv.getActionCode(), inv.getVersion());
        if (m == null) {
            throw new ServiceException("[ACTION_MANIFEST_NOT_FOUND] 未找到 Action 契约: " + inv.getActionCode());
        }
        String compensation = text(m.get("compensation"));
        if (compensation.isEmpty()) {
            throw new ServiceException("[ACTION_COMPENSATION_MISSING] 该 Action 未声明补偿能力: " + inv.getActionCode());
        }
        // 调用单只存参数摘要、不落 PII 原文：补偿必须由调用方回传原入参，并经摘要校验，
        // 防止用另一组参数冒充原调用发起补偿。
        Map<String, Object> callArgs = args == null ? Map.of() : args;
        if (callArgs.isEmpty()) {
            throw new ServiceException("[ACTION_COMPENSATION_ARGS_REQUIRED] 调用单只存参数摘要不存原文（不落 PII），"
                + "补偿须回传原调用入参并通过摘要校验");
        }
        boolean digestOk = inv.getParamsDigest() != null && (inv.getParamsDigest().equals(sha256(toJson(callArgs)))
            || inv.getParamsDigest().equals(sha256(canonicalJson(callArgs))));
        if (!digestOk) {
            throw new ServiceException("[ACTION_COMPENSATION_ARGS_MISMATCH] 回传参数与原调用摘要不一致，拒绝补偿");
        }
        ActionExecutorPort executor = executorProvider.getIfAvailable();
        if (executor == null) {
            throw new ServiceException("[ACTION_EXECUTOR_UNAVAILABLE] Action 执行器未装配");
        }
        Map<String, Object> execArgs = new LinkedHashMap<>(callArgs);
        execArgs.put("invocationId", invocationId);
        execArgs.put("action", inv.getActionCode());
        Map<String, Object> result = executor.compensate(compensation, execArgs, tenantId, safeUserId());
        inv.setStatus("COMPENSATED");
        invocationMapper.updateById(inv);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("invocationId", invocationId);
        out.put("action", inv.getActionCode());
        out.put("compensation", compensation);
        out.put("status", "COMPENSATED");
        out.put("argsDigestVerified", true);
        out.put("result", result);
        return out;
    }

    @Override
    public Map<String, Object> audit(String actionCode, Integer limit) {
        requirePermission("system:config:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        LambdaQueryWrapper<SysActionInvocation> q = new LambdaQueryWrapper<SysActionInvocation>()
            .eq(SysActionInvocation::getTenantId, tenantId)
            .orderByDesc(SysActionInvocation::getInvocationId)
            .last("LIMIT " + Math.max(1, Math.min(limit == null ? DEFAULT_AUDIT_LIMIT : limit, 200)));
        if (actionCode != null && !actionCode.isBlank()) {
            q.eq(SysActionInvocation::getActionCode, actionCode.trim());
        }
        List<SysActionInvocation> rows = invocationMapper.selectList(q);
        List<Map<String, Object>> items = new ArrayList<>();
        for (SysActionInvocation r : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("invocationId", r.getInvocationId());
            item.put("action", r.getActionCode());
            item.put("version", r.getVersion());
            item.put("risk", r.getRisk());
            item.put("caller", r.getCaller());
            item.put("agentAllowed", r.getAgentAllowed());
            item.put("status", r.getStatus());
            item.put("paramsDigest", r.getParamsDigest());
            item.put("resultDigest", r.getResultDigest());
            item.put("durationMs", r.getDurationMs());
            item.put("traceId", r.getTraceId());
            item.put("createdAt", r.getCreatedAt());
            items.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", items.size());
        out.put("piiStored", false);
        out.put("items", items);
        return out;
    }

    @Override
    public Map<String, Object> stats() {
        requireLogin();
        TenantIsolationGuard.requireTenantId();
        long calls = CALLS.get();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("calls", calls);
        out.put("replays", REPLAYED.get());
        out.put("denied", DENIED.get());
        out.put("avgGatewayOverheadMs", calls == 0 ? 0.0
            : Math.round(10000.0 * (SPENT_NS.get() / 1_000_000.0) / calls) / 10000.0);
        out.put("budgetOverheadRatio", 0.10);
        out.put("specManifestCount", specManifests.size());
        return out;
    }

    // ---------------- D1-05-01 Policy Kernel 决策门禁 / D1-04-01 Event Backbone ----------------

    private record PolicyOutcome(boolean allowed, String code, String message, String decisionId,
                                 String policyVersion, Map<String, Object> obligations, List<String> maskFields) {
    }

    /**
     * 调用 Policy Kernel 实时决策并写入决策日志；同时调用 rbacCheck 做传统 RBAC 一致性核对。
     * 传统 RBAC / Kernel RBAC / Policy 三者不一致时显式拒绝；Policy 内核不可用时 fail-closed。
     */
    private PolicyOutcome evaluatePolicy(LoginUser user, String tenantId, String code, String key, String risk,
                                         Map<String, Object> m, Map<String, Object> args, boolean rbacAllowed) {
        PolicyKernelActionPort kernel = policyKernelProvider == null ? null : policyKernelProvider.getIfAvailable();
        if (kernel == null) {
            return new PolicyOutcome(false, "ACTION_POLICY_UNAVAILABLE",
                "Policy Kernel 未装配，拒绝放行 Action: " + code, null, null, Map.of(), List.of());
        }
        List<String> permissions = stringList(m.get("permissions"));
        if (permissions.isEmpty()) {
            permissions = List.of(code);
        }
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("action", code);
        request.put("resourceType", text(m.get("object_type")));
        request.put("resourceId", resourceId(args));
        request.put("correlationId", key);
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("action.risk", risk);
        facts.put("agent", m.get("agent_allowed"));
        facts.put("rbac.allowed", rbacAllowed);
        request.put("facts", facts);
        Map<String, Object> decision;
        boolean kernelRbacAllowed = false;
        try {
            // P1-3：manifest 声明多个权限码时与传统 hasAnyPermission 保持一致，采用 any-of 语义：
            // 逐个调用 rbacCheckRuntime 核对（去重），命中首个即停止；记录用户实际拥有的权限码。
            String matchedPermission = null;
            for (String perm : new LinkedHashSet<>(permissions)) {
                Map<String, Object> rbacCheck = kernel.rbacCheckRuntime(perm, Map.of("action", code), user);
                if (rbacCheck != null && Boolean.TRUE.equals(rbacCheck.get("allowed"))) {
                    kernelRbacAllowed = true;
                    matchedPermission = perm;
                    break;
                }
            }
            // request.permission 传用户实际命中的权限码（均未命中回退首个），
            // 使 kernel 无激活策略时的 legacy RBAC 回退与 rbacAllowed 一致；decideRuntime 只调用一次、只写一条决策日志。
            request.put("permission", matchedPermission != null ? matchedPermission : permissions.get(0));
            decision = kernel.decideRuntime(request, user);
        } catch (Exception e) {
            return new PolicyOutcome(false, "ACTION_POLICY_ERROR",
                "Policy Kernel 决策失败: " + safeMessage(e), null, null, Map.of(), List.of());
        }
        String decisionValue = decision == null ? "DENY" : text(decision.get("decision"));
        String policyReason = decision == null ? "no_decision" : text(decision.get("reason"));
        String decisionId = decision == null || decision.get("decisionId") == null
            ? null : String.valueOf(decision.get("decisionId"));
        String policyVersion = decision == null || decision.get("policy") == null
            ? null : String.valueOf(decision.get("policy"));
        Map<String, Object> obligations = obligationsOf(decision);
        List<String> maskFields = stringList(obligations.get("maskFields"));
        boolean policyAllowed = "ALLOW".equalsIgnoreCase(decisionValue);
        if (rbacAllowed != kernelRbacAllowed) {
            return new PolicyOutcome(false, "ACTION_POLICY_RBAC_MISMATCH",
                "传统 RBAC 与 Policy Kernel rbacCheck 结果不一致，已显式拒绝 Action: " + code
                    + " (rbac=" + rbacAllowed + ", kernel=" + kernelRbacAllowed + ")",
                decisionId, policyVersion, obligations, maskFields);
        }
        if (rbacAllowed != policyAllowed) {
            return new PolicyOutcome(false, "ACTION_POLICY_RBAC_MISMATCH",
                "Policy 判定与传统 RBAC 结果不一致，已显式拒绝 Action: " + code
                    + " (rbac=" + rbacAllowed + ", policy=" + decisionValue + ", reason=" + policyReason + ")",
                decisionId, policyVersion, obligations, maskFields);
        }
        if (!policyAllowed) {
            return new PolicyOutcome(false, "ACTION_FORBIDDEN",
                "无权调用 Action: " + code + "（Policy: " + policyReason + "）",
                decisionId, policyVersion, obligations, maskFields);
        }
        return new PolicyOutcome(true, null, null, decisionId, policyVersion, obligations, maskFields);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obligationsOf(Map<String, Object> decision) {
        if (decision == null || !(decision.get("obligations") instanceof Map<?, ?> raw)) {
            return Map.of();
        }
        return (Map<String, Object>) raw;
    }

    private static String resourceId(Map<String, Object> args) {
        if (args == null) {
            return null;
        }
        for (String k : List.of("id", "taskId", "meetingId", "fileId", "formId", "projectId")) {
            Object v = args.get(k);
            if (v != null) {
                return String.valueOf(v);
            }
        }
        for (Map.Entry<String, Object> e : args.entrySet()) {
            if (e.getValue() != null && e.getKey().toLowerCase().endsWith("id")) {
                return String.valueOf(e.getValue());
            }
        }
        return null;
    }

    private static String aggregateId(Map<String, Object> args, Map<String, Object> business) {
        if (business != null) {
            for (String k : List.of("id", "instId", "taskId", "meetingId", "fileId", "formId", "projectId", "requestId")) {
                Object v = business.get(k);
                if (v != null) {
                    return String.valueOf(v);
                }
            }
        }
        return resourceId(args);
    }

    /**
     * 发布领域服务在本次网关执行中真实申报的事件（每类恰一条）：payload 在网关审计元数据之上携带领域事件 body，
     * 由 Event Backbone 统一补齐 EventEnvelope、做 Schema 校验并落事务 Outbox。
     */
    private List<String> publishCapturedEvents(EventBackboneActionPort backbone,
                                               List<ActionGatewayExecutionScope.CapturedEvent> captured,
                                               Map<String, Object> m, String code, String risk, String key,
                                               String caller, boolean agent, Long userId, String tenantId,
                                               Map<String, Object> args, Map<String, Object> business,
                                               String paramsDigest, String resultDigest, String traceId) {
        String defaultAggregateType = text(m.get("object_type"));
        if (defaultAggregateType.isEmpty()) {
            defaultAggregateType = "Action";
        }
        Map<String, Object> basePayload = new LinkedHashMap<>();
        basePayload.put("action", code);
        basePayload.put("version", text(m.get("version")));
        basePayload.put("risk", risk);
        basePayload.put("tenantId", tenantId);
        basePayload.put("actorId", userId);
        basePayload.put("caller", caller == null ? "classic" : caller);
        basePayload.put("agent", agent);
        basePayload.put("requestKey", key);
        basePayload.put("traceId", traceId);
        basePayload.put("paramsDigest", paramsDigest);
        basePayload.put("resultDigest", resultDigest);
        List<String> eventIds = new ArrayList<>();
        for (ActionGatewayExecutionScope.CapturedEvent event : captured) {
            try {
                Map<String, Object> payload = new LinkedHashMap<>(basePayload);
                if (event.body() != null && !event.body().isEmpty()) {
                    payload.put("body", event.body());
                }
                String aggregateType = event.aggregateType() == null || event.aggregateType().isBlank()
                    ? defaultAggregateType : event.aggregateType();
                String aggregateId = event.aggregateId() == null || event.aggregateId().isBlank()
                    ? aggregateId(args, business) : event.aggregateId();
                Map<String, Object> published = backbone.publishRuntime(event.eventType(), "1.0.0", aggregateType,
                    aggregateId, payload, key);
                if (published != null && published.get("eventId") != null) {
                    eventIds.add(String.valueOf(published.get("eventId")));
                }
            } catch (Exception e) {
                throw new ServiceException("[ACTION_EVENT_PUBLISH_FAILED] 事件发布失败 " + event.eventType() + ": "
                    + safeMessage(e));
            }
        }
        return eventIds;
    }

    private List<String> publishActionEvents(EventBackboneActionPort backbone, List<String> events, Map<String, Object> m,
                                             String code, String risk, String key, String caller, boolean agent,
                                             Long userId, String tenantId, Map<String, Object> args,
                                             Map<String, Object> business, String paramsDigest, String resultDigest,
                                             String traceId) {
        String aggregateType = text(m.get("object_type"));
        if (aggregateType.isEmpty()) {
            aggregateType = "Action";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("action", code);
        payload.put("version", text(m.get("version")));
        payload.put("risk", risk);
        payload.put("tenantId", tenantId);
        payload.put("actorId", userId);
        payload.put("caller", caller == null ? "classic" : caller);
        payload.put("agent", agent);
        payload.put("requestKey", key);
        payload.put("traceId", traceId);
        payload.put("paramsDigest", paramsDigest);
        payload.put("resultDigest", resultDigest);
        List<String> eventIds = new ArrayList<>();
        for (String eventType : events) {
            try {
                Map<String, Object> published = backbone.publishRuntime(eventType, "1.0.0", aggregateType,
                    aggregateId(args, business), payload, key);
                if (published != null && published.get("eventId") != null) {
                    eventIds.add(String.valueOf(published.get("eventId")));
                }
            } catch (Exception e) {
                throw new ServiceException("[ACTION_EVENT_PUBLISH_FAILED] 事件发布失败 " + eventType + ": "
                    + safeMessage(e));
            }
        }
        return eventIds;
    }

    private static Map<String, Object> maskFields(Map<String, Object> business, Set<String> fields) {
        if (business == null || fields.isEmpty()) {
            return business;
        }
        Object masked = maskValue(business, fields);
        if (masked instanceof Map<?, ?> raw) {
            @SuppressWarnings("unchecked")
            Map<String, Object> out = (Map<String, Object>) raw;
            return out;
        }
        return business;
    }

    private static Object maskValue(Object value, Set<String> fields) {
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : raw.entrySet()) {
                String k = String.valueOf(e.getKey());
                out.put(k, fields.contains(k) ? "***" : maskValue(e.getValue(), fields));
            }
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object item : list) {
                out.add(maskValue(item, fields));
            }
            return out;
        }
        return value;
    }

    // ---------------- 五级风险 / HITL ----------------

    /** 返回 ALLOW / PENDING / DENIED_*，由调用方生成确认卡或拒绝结果。 */
    String hitlGate(String tenantId, String code, Map<String, Object> m, String risk,
                    String confirmCode, Long userId) {
        if (!requiresConfirmation(risk, m)) {
            return "ALLOW";
        }
        // 已存在等待中的确认单，且 confirmCode 匹配且已 APPROVED → 放行
        if (confirmCode != null && !confirmCode.isBlank()) {
            SysActionHitl h = hitlMapper.selectOne(new LambdaQueryWrapper<SysActionHitl>()
                .eq(SysActionHitl::getTenantId, tenantId)
                .eq(SysActionHitl::getActionCode, code)
                .eq(SysActionHitl::getConfirmCode, confirmCode.trim())
                .orderByDesc(SysActionHitl::getHitlId)
                .last("LIMIT 1"));
            if (h == null) {
                return "DENIED_CONFIRM_INVALID";
            }
            if ("APPROVED".equals(h.getState())) {
                return "ALLOW";
            }
            if ("REJECTED".equals(h.getState())) {
                return "DENIED_CONFIRM_REJECTED";
            }
            if (h.getExpireTime() != null && LocalDateTime.now().isAfter(h.getExpireTime())) {
                LocalDateTime now = LocalDateTime.now();
                // 与 confirm 过期分支一致：ESCALATED 走独立事务，不随后续业务事务结果丢失。
                escalateHitl(h.getHitlId(), now);
                h.setState("ESCALATED");
                h.setUpdatedAt(now);
                return "DENIED_CONFIRM_EXPIRED";
            }
            return "PENDING";
        }
        // 无确认码：L3/L4 必须创建确认卡，不得自动执行
        return "PENDING";
    }

    private Map<String, Object> pendingOrDeny(String decision, String tenantId, String code, String risk,
                                              String paramsDigest, String key, String caller, boolean agent,
                                              Map<String, Object> args, Map<String, Object> m, Long userId,
                                              SysActionInvocation pendingInv, String traceId) {
        if (decision.startsWith("DENIED_")) {
            DENIED.incrementAndGet();
            return deny(decision.substring("DENIED_".length()), "HITL 闸门拒绝: " + decision);
        }
        LocalDateTime now = LocalDateTime.now();
        // sys_action_hitl.invocation_id 为 NOT NULL：确认单必须挂在一条调用单上。
        // 待确认阶段先落一条 PENDING_CONFIRMATION 调用单；后续凭确认码再次驱动时复用同一行，避免唯一键冲突。
        SysActionInvocation inv = pendingInv;
        if (inv == null) {
            inv = recordInvocation(tenantId, key, code, text(m.get("version")), risk, caller, agent,
                paramsDigest, "", "PENDING_CONFIRMATION", null, 0L, null, traceId);
        } else {
            SysActionHitl old = hitlMapper.selectOne(new LambdaQueryWrapper<SysActionHitl>()
                .eq(SysActionHitl::getTenantId, tenantId)
                .eq(SysActionHitl::getInvocationId, inv.getInvocationId())
                .orderByDesc(SysActionHitl::getHitlId)
                .last("LIMIT 1"));
            if (old != null) {
                return pendingResult(old, m, args, risk);
            }
        }
        SysActionHitl h = new SysActionHitl();
        h.setTenantId(tenantId);
        h.setInvocationId(inv.getInvocationId());
        h.setActionCode(code);
        h.setRisk(risk);
        h.setConfirmCode("HITL-" + sha256(tenantId + ":" + key + ":" + paramsDigest).substring(0, 20));
        h.setState("WAIT_CONFIRM");
        h.setExpireTime(now.plusHours(HITL_TTL_HOURS));
        h.setCreatedAt(now);
        h.setUpdatedAt(now);
        hitlMapper.insert(h);
        return pendingResult(h, m, args, risk);
    }

    private Map<String, Object> pendingResult(SysActionHitl h, Map<String, Object> m, Map<String, Object> args, String risk) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "PENDING_CONFIRMATION");
        out.put("hitlId", h.getHitlId());
        out.put("invocationId", h.getInvocationId());
        out.put("confirmCode", h.getConfirmCode());
        out.put("action", h.getActionCode());
        out.put("risk", risk);
        out.put("state", h.getState());
        out.put("requiresHumanApproval", Boolean.TRUE.equals(m.get("requires_human_approval")));
        out.put("dualReviewRequired", "L4".equals(risk));
        out.put("expireTime", h.getExpireTime());
        out.put("confirmCard", confirmCard(m, args, risk));
        return out;
    }

    private Map<String, Object> confirmCard(Map<String, Object> m, Map<String, Object> args, String risk) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("displayName", m.get("display_name"));
        card.put("businessDefinition", m.get("business_definition"));
        card.put("risk", risk);
        card.put("parameters", args == null ? Map.of() : args);
        card.put("effects", m.get("effects"));
        card.put("preconditions", m.get("preconditions"));
        card.put("dryRunSupported", Boolean.TRUE.equals(m.get("dry_run")));
        return card;
    }

    static boolean requiresConfirmation(String risk, Map<String, Object> m) {
        if (Boolean.TRUE.equals(m.get("requires_confirmation"))) {
            return true;
        }
        return "L2".equals(risk) || "L3".equals(risk) || "L4".equals(risk);
    }

    private Map<String, Object> dryRunResult(Map<String, Object> m, String code, String risk,
                                             String paramsDigest, boolean agent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "DRY_RUN");
        out.put("action", code);
        out.put("risk", risk);
        out.put("paramsDigest", paramsDigest);
        out.put("sideEffects", false);
        out.put("idempotencyRecorded", false);
        out.put("agent", agent);
        out.put("effects", m.get("effects"));
        out.put("preconditions", m.get("preconditions"));
        return out;
    }

    private Map<String, Object> replay(SysActionInvocation inv, Map<String, Object> m) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "SUCCESS");
        out.put("invocationId", inv.getInvocationId());
        out.put("action", inv.getActionCode());
        out.put("version", inv.getVersion());
        out.put("risk", inv.getRisk());
        out.put("idempotentReplay", true);
        out.put("resultDigest", inv.getResultDigest());
        if (inv.getTraceId() != null && !inv.getTraceId().isBlank()) {
            out.put("traceId", inv.getTraceId());
            out.put("originalTraceId", inv.getTraceId());
        }
        out.put("message", "幂等重放：相同 request_key 不重复执行业务");
        return out;
    }

    // ---------------- Manifest 校验与加载 ----------------

    void validateManifest(String code, String version, Map<String, Object> m) {
        if (!code.equals(text(m.get("action")))) {
            throw new ServiceException("[ACTION_CODE_MISMATCH] manifest.action 与入参不一致");
        }
        String risk = text(m.get("risk"));
        if (!RISKS.contains(risk)) {
            throw new ServiceException("[ACTION_RISK_INVALID] risk 必须为 L0~L4");
        }
        String cap = text(m.get("capability_type"));
        if (!CAPABILITY_TYPES.contains(cap)) {
            throw new ServiceException("[ACTION_CAPABILITY_INVALID] capability_type 必须为 QUERY/DRAFT/COMMAND");
        }
        if (text(m.get("business_definition")).isEmpty()) {
            throw new ServiceException("[ACTION_BUSINESS_DEFINITION_REQUIRED] 缺少业务口径");
        }
        if (("L3".equals(risk) || "L4".equals(risk)) && !Boolean.TRUE.equals(m.get("requires_confirmation"))) {
            throw new ServiceException("[ACTION_CONFIRM_REQUIRED] L3/L4 必须 requires_confirmation=true");
        }
        if ("L4".equals(risk) && (!Boolean.TRUE.equals(m.get("requires_human_approval"))
                || Boolean.TRUE.equals(m.get("agent_allowed")))) {
            throw new ServiceException("[ACTION_L4_POLICY_INVALID] L4 必须人工审批且禁止 Agent 自动执行");
        }
        boolean write = !"QUERY".equals(cap) || !"L0".equals(risk);
        if (write && !(m.get("idempotency") instanceof Map<?, ?> idem)
                && !"QUERY".equals(cap)) {
            throw new ServiceException("[ACTION_IDEMPOTENCY_REQUIRED] 写 Action 必须有幂等策略");
        }
        if ("COMMAND".equals(cap) && (!(m.get("preconditions") instanceof List<?>)
                || !(m.get("effects") instanceof List<?>))) {
            throw new ServiceException("[ACTION_CONTRACT_INCOMPLETE] COMMAND 必须声明 preconditions 与 effects");
        }
        for (String k : List.of("input_schema", "output_schema")) {
            String ref = text(m.get(k));
            if (ref.isEmpty() || !Files.isRegularFile(Path.of(ref))) {
                throw new ServiceException("[ACTION_SCHEMA_MISSING] 缺少 " + k + ": " + ref);
            }
        }
    }

    /**
     * 轻量 JSON Schema 子集校验：required / type(含联合类型) / enum /
     * minLength / maxLength / minimum / maximum / pattern / additionalProperties（对象递归）。
     */
    String validateInput(Map<String, Object> m, Map<String, Object> args) {
        String ref = text(m.get("input_schema"));
        if (ref.isEmpty()) {
            return "缺少 input_schema 声明";
        }
        Map<String, Object> schema = loadSchema(ref);
        if (schema == null) {
            return "无法加载 input_schema: " + ref;
        }
        return validateAgainstSchema(schema, args == null ? Map.of() : args, "");
    }

    /**
     * 出参 JSON Schema 运行态校验（规范 §6.3 / §7.2 步骤 12 / B-03）：
     * 领域执行器返回的业务数据必须符合 manifest 声明的 output_schema。
     */
    String validateOutput(Map<String, Object> m, Map<String, Object> data) {
        String ref = m == null ? "" : text(m.get("output_schema"));
        if (ref.isEmpty()) {
            return "缺少 output_schema 声明";
        }
        Map<String, Object> schema = loadSchema(ref);
        if (schema == null) {
            return "无法加载 output_schema: " + ref;
        }
        Map<String, Object> raw = data == null ? Map.of() : data;
        // 输出将被 JSON 序列化后返回给调用方，因此统一按 JSON 树形态校验：
        // 领域侧返回的实体/VO/记录列表先经 Jackson 归一化（POJO→Map、枚举/时间→字符串等），
        // 避免 matchesJsonType("object") 仅认 Map 而误判对象数组。转换失败时回退原 data。
        Map<String, Object> normalized;
        try {
            normalized = SCHEMA_OUTPUT_MAPPER.convertValue(raw,
                new TypeReference<LinkedHashMap<String, Object>>() {
                });
        } catch (IllegalArgumentException e) {
            normalized = raw;
        }
        return validateAgainstSchema(schema, normalized == null ? raw : normalized, "");
    }

    /** 按 JSON Schema 子集校验对象字段（入参/出参校验复用；返回首个错误信息，通过返回 null）。 */
    private String validateAgainstSchema(Map<String, Object> schema, Map<String, Object> data, String prefix) {
        Object req = schema.get("required");
        if (req instanceof List<?> list) {
            for (Object field : list) {
                if (!data.containsKey(String.valueOf(field))) {
                    return "缺少必填参数: " + prefix + field;
                }
            }
        }
        Boolean additional = schema.get("additionalProperties") instanceof Boolean b ? b : null;
        Object propsObj = schema.get("properties");
        Map<String, Object> props = propsObj instanceof Map<?, ?> pm ? stringMap(pm) : Map.of();
        if (Boolean.FALSE.equals(additional)) {
            for (String key : data.keySet()) {
                if (!props.containsKey(key)) {
                    return "包含未声明参数: " + prefix + key;
                }
            }
        }
        for (Map.Entry<String, Object> e : data.entrySet()) {
            Object rule = props.get(e.getKey());
            if (!(rule instanceof Map<?, ?> rm) || e.getValue() == null) {
                continue;
            }
            String err = validateFieldValue(stringMap(rm), e.getValue(), prefix + e.getKey());
            if (err != null) {
                return err;
            }
        }
        return null;
    }

    private String validateFieldValue(Map<String, Object> r, Object v, String field) {
        Object typeSpec = r.get("type");
        if (typeSpec instanceof String ts) {
            if (!matchesJsonType(v, ts)) {
                return "参数类型错误: " + field + " 应为 " + ts;
            }
        } else if (typeSpec instanceof List<?> tl && !tl.isEmpty()) {
            boolean ok = false;
            for (Object t : tl) {
                if (matchesJsonType(v, String.valueOf(t))) {
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                return "参数类型错误: " + field + " 应为 " + tl + " 之一";
            }
        }
        if (r.get("enum") instanceof List<?> en && !en.contains(v)) {
            return "参数取值不在允许集合: " + field;
        }
        if (v instanceof String s) {
            if (r.get("minLength") instanceof Number mn && s.length() < mn.intValue()) {
                return "参数长度不足: " + field;
            }
            if (r.get("maxLength") instanceof Number mx && s.length() > mx.intValue()) {
                return "参数长度超限: " + field + " 最大 " + mx.intValue();
            }
            if (r.get("pattern") instanceof String p && !p.isEmpty()
                    && !Pattern.compile(p).matcher(s).matches()) {
                return "参数格式不合法: " + field;
            }
        }
        if (v instanceof Number n) {
            if (r.get("minimum") instanceof Number min && n.doubleValue() < min.doubleValue()) {
                return "参数低于最小值: " + field;
            }
            if (r.get("maximum") instanceof Number max && n.doubleValue() > max.doubleValue()) {
                return "参数高于最大值: " + field;
            }
        }
        if (v instanceof List<?> items && r.get("items") instanceof Map<?, ?> im) {
            Map<String, Object> itemRule = stringMap(im);
            for (int i = 0; i < items.size(); i++) {
                Object item = items.get(i);
                if (item == null) {
                    continue;
                }
                String err = validateFieldValue(itemRule, item, field + "[" + i + "]");
                if (err != null) {
                    return err;
                }
            }
        }
        if (v instanceof Map<?, ?> sub && r.get("properties") instanceof Map<?, ?> sp) {
            Map<String, Object> subData = new LinkedHashMap<>();
            for (Map.Entry<?, ?> en : sub.entrySet()) {
                subData.put(String.valueOf(en.getKey()), en.getValue());
            }
            Map<String, Object> subSchema = new LinkedHashMap<>();
            subSchema.put("required", r.get("required"));
            subSchema.put("properties", sp);
            subSchema.put("additionalProperties", r.get("additionalProperties"));
            return validateAgainstSchema(subSchema, subData, field + ".");
        }
        return null;
    }

    private static boolean matchesJsonType(Object v, String type) {
        return switch (type) {
            case "string" -> v instanceof String;
            case "integer" -> v instanceof Integer || v instanceof Long || v instanceof Short
                || v instanceof Byte || v instanceof java.math.BigInteger;
            case "number" -> v instanceof Number;
            case "boolean" -> v instanceof Boolean;
            case "object" -> v instanceof Map<?, ?>;
            case "array" -> v instanceof List<?>;
            case "null" -> v == null;
            default -> true;
        };
    }

    private Map<String, Object> loadSchema(String ref) {
        Map<String, Object> cached = schemaCache.get(ref);
        Long at = schemaCacheAt.get(ref);
        if (cached != null && at != null && System.currentTimeMillis() - at < SCHEMA_CACHE_TTL_MS) {
            return cached;
        }
        Map<String, Object> loaded = loadSchemaUncached(ref);
        if (loaded != null) {
            schemaCache.put(ref, loaded);
            schemaCacheAt.put(ref, System.currentTimeMillis());
        }
        return loaded;
    }

    private Map<String, Object> loadSchemaUncached(String ref) {
        for (String base : List.of("", "../", "../../", "../../../")) {
            try {
                Path p = Path.of(base + ref);
                if (Files.isRegularFile(p)) {
                    return objectMapper.readValue(p.toFile(),
                        new TypeReference<LinkedHashMap<String, Object>>() {
                        });
                }
            } catch (Exception ignored) {
                // 尝试下一个候选根目录
            }
        }
        return null;
    }

    private void invalidateManifestCache() {
        manifestCache.clear();
        manifestCacheAt.clear();
    }

    private Map<String, Object> resolveManifest(String tenantId, String code, String version) {
        String cacheKey = tenantId + "|" + code + "|" + (version == null ? "" : version);
        Map<String, Object> cached = manifestCache.get(cacheKey);
        Long at = manifestCacheAt.get(cacheKey);
        if (cached != null && at != null && System.currentTimeMillis() - at < MANIFEST_CACHE_TTL_MS) {
            return cached;
        }
        Map<String, Object> resolved = resolveManifestUncached(tenantId, code, version);
        if (resolved != null) {
            manifestCache.put(cacheKey, resolved);
            manifestCacheAt.put(cacheKey, System.currentTimeMillis());
        }
        return resolved;
    }

    private Map<String, Object> resolveManifestUncached(String tenantId, String code, String version) {
        if (version != null && !version.isBlank()) {
            String requested = version.trim();
            SysActionDefinition exact = definitionMapper.selectOne(new LambdaQueryWrapper<SysActionDefinition>()
                .eq(SysActionDefinition::getTenantId, tenantId)
                .eq(SysActionDefinition::getActionCode, code)
                .eq(SysActionDefinition::getVersion, requested));
            if (exact != null) {
                return parseManifest(exact.getManifestJson());
            }
            // 定义表无该版本行时回退到 spec/actions 契约文件（与不带版本号的分支同源）。
            // 仅当契约声明的 version 与请求版本完全一致才返回；不一致仍按版本不存在拒绝，
            // 不得让显式版本请求悄悄落到别的版本。
            reloadSpecs();
            Map<String, Object> spec = specManifests.get(code);
            if (spec != null && requested.equals(text(spec.get("version")))) {
                return spec;
            }
            throw new ServiceException("[ACTION_NOT_FOUND] 未找到版本: " + code + "@" + requested);
        }
        SysActionDefinition active = definitionMapper.selectOne(new LambdaQueryWrapper<SysActionDefinition>()
            .eq(SysActionDefinition::getTenantId, tenantId)
            .eq(SysActionDefinition::getActionCode, code)
            .eq(SysActionDefinition::getStatus, "ACTIVE")
            .orderByDesc(SysActionDefinition::getDefinitionId)
            .last("LIMIT 1"));
        if (active != null) {
            return parseManifest(active.getManifestJson());
        }
        reloadSpecs();
        return specManifests.get(code);
    }

    /**
     * 补偿用契约解析：精确版本行缺失时回退到 ACTIVE 定义 / spec 契约。
     * 调用单记录的是执行时的版本号，定义表可能没有该精确版本行（契约来自 spec/actions），
     * 若直接抛 ACTION_NOT_FOUND 会让「可补偿的调用」变成不可补偿。
     */
    private Map<String, Object> resolveManifestLenient(String tenantId, String code, String version) {
        if (version != null && !version.isBlank()) {
            SysActionDefinition exact = definitionMapper.selectOne(new LambdaQueryWrapper<SysActionDefinition>()
                .eq(SysActionDefinition::getTenantId, tenantId)
                .eq(SysActionDefinition::getActionCode, code)
                .eq(SysActionDefinition::getVersion, version.trim()));
            if (exact != null) {
                return parseManifest(exact.getManifestJson());
            }
        }
        return resolveManifest(tenantId, code, null);
    }

    /** 键序无关的 JSON（用于补偿参数摘要的宽松比对）；序列化失败时回退原口径。 */
    private String canonicalJson(Map<String, Object> args) {
        try {
            ObjectMapper om = objectMapper.copy()
                .configure(com.fasterxml.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
            return om.writeValueAsString(new java.util.TreeMap<>(args == null ? Map.of() : args));
        } catch (Exception e) {
            return toJson(args);
        }
    }

    private void reloadSpecs() {
        long now = System.currentTimeMillis();
        if (now - specLoadedAt < SPEC_CACHE_TTL_MS && !specManifests.isEmpty()) {
            return;
        }
        for (Path dir : List.of(Path.of("spec/actions"), Path.of("../spec/actions"))) {
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (var paths = Files.list(dir)) {
                paths.filter(p -> p.toString().endsWith(".json")).forEach(p -> {
                    try {
                        Map<String, Object> data = objectMapper.readValue(p.toFile(),
                            new TypeReference<LinkedHashMap<String, Object>>() {
                            });
                        Object action = data.get("action");
                        if (action != null) {
                            specManifests.put(String.valueOf(action), data);
                        }
                    } catch (Exception ignored) {
                        // 非法契约由 spec-lint 报告
                    }
                });
                if (!specManifests.isEmpty()) {
                    specLoadedAt = now;
                    return;
                }
            } catch (Exception ignored) {
                // 契约目录不可读时依赖运行时注册表
            }
        }
        specLoadedAt = now;
    }

    // ---------------- 审计与工具 ----------------

    private SysActionInvocation recordInvocation(String tenantId, String key, String code, String version,
                                                 String risk, String caller, boolean agent,
                                                 String paramsDigest, String resultDigest, String status,
                                                 String error, long durationMs) {
        return recordInvocation(tenantId, key, code, version, risk, caller, agent, paramsDigest,
            resultDigest, status, error, durationMs, null, key);
    }

    /**
     * 落调用单。existing 非空表示该 request_key 已有调用单（占位/待确认），此时更新同一行而不是插入新行。
     */
    private SysActionInvocation recordInvocation(String tenantId, String key, String code, String version,
                                                 String risk, String caller, boolean agent,
                                                 String paramsDigest, String resultDigest, String status,
                                                 String error, long durationMs, SysActionInvocation existing,
                                                 String traceId) {
        SysActionInvocation inv = existing == null ? new SysActionInvocation() : existing;
        inv.setTenantId(tenantId);
        inv.setRequestKey(key);
        inv.setActionCode(code);
        inv.setVersion(version);
        inv.setRisk(risk);
        inv.setCaller(caller == null ? "classic" : caller);
        inv.setAgentAllowed(agent);
        inv.setStatus(status);
        inv.setParamsDigest(paramsDigest);
        inv.setResultDigest(resultDigest);
        inv.setDurationMs((int) Math.min(Integer.MAX_VALUE, durationMs));
        inv.setErrorMessage(error);
        inv.setTraceId(traceId == null || traceId.isBlank() ? key : traceId);
        if (existing == null) {
            inv.setCreatedAt(LocalDateTime.now());
            invocationMapper.insert(inv);
        } else {
            invocationMapper.updateById(inv);
        }
        return inv;
    }

    private SysActionInvocation findInvocation(String tenantId, String key) {
        return invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
            .eq(SysActionInvocation::getTenantId, tenantId)
            .eq(SysActionInvocation::getRequestKey, key));
    }

    /** 并发同 key 时短轮询等待首个执行者落定（SUCCESS/FAILED/PENDING），超时由调用方返回 ACTION_IN_PROGRESS。 */
    private SysActionInvocation awaitInvocationSettled(String tenantId, String key, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        SysActionInvocation last = null;
        while (true) {
            last = findInvocation(tenantId, key);
            if (last == null || !"EXECUTING".equals(last.getStatus())) {
                return last;
            }
            if (System.currentTimeMillis() >= deadline) {
                return last;
            }
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return last;
            }
        }
    }

    private static boolean isDuplicateKey(Throwable e) {
        Throwable cur = e;
        while (cur != null) {
            if (cur instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())) {
                return true;
            }
            String msg = cur.getMessage();
            if (msg != null && (msg.contains("23505") || msg.toLowerCase().contains("duplicate key")
                    || msg.toLowerCase().contains("unique constraint"))) {
                return true;
            }
            cur = cur.getCause() == cur ? null : cur.getCause();
        }
        return false;
    }

    private String recordSuccessAudit(String tenantId, String traceId, String code, String version, String risk,
                                      String capabilityType, String caller, boolean agent, Long userId,
                                      String key, String paramsDigest, String resultDigest, long elapsedMs,
                                      List<String> declaredEvents, List<String> eventIds, Map<String, Object> args,
                                      List<String> maskedFields, Map<String, Object> delivered,
                                      String confirmCode, Long invocationId) {
        if (auditTrail == null) {
            return null;
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("actionVersion", version);
        detail.put("capabilityType", capabilityType);
        detail.put("risk", risk);
        detail.put("requestKey", key);
        detail.put("outcome", "SUCCESS");
        detail.put("actorRole", caller);
        detail.put("input", maskedFields.isEmpty() || args == null
            ? args : maskFields(args, new java.util.HashSet<>(maskedFields)));
        detail.put("before", null);
        detail.put("after", delivered);
        detail.put("diff", List.of());
        detail.put("eventIds", eventIds);
        detail.put("outboxEventIds", eventIds);
        detail.put("eventsDeclared", declaredEvents);
        detail.put("preconditionsResult", "PASSED");
        Map<String, Object> confirmation = new LinkedHashMap<>();
        confirmation.put("confirmCodeProvided", confirmCode != null && !confirmCode.isBlank());
        detail.put("confirmation", confirmation);
        Map<String, Object> approval = new LinkedHashMap<>();
        approval.put("status", confirmCode != null && !confirmCode.isBlank() ? "APPROVED" : "NOT_REQUIRED");
        detail.put("approval", approval);
        return auditTrail.record(tenantId, code, traceId, userId, agent ? "AGENT" : caller, caller,
            invocationId, null, null, paramsDigest, resultDigest, true,
            (int) Math.min(Integer.MAX_VALUE, elapsedMs), null, null, false, detail);
    }

    private String recordOutcomeAudit(String traceId, String code, String version, Map<String, Object> args,
                                      String caller, boolean agent, Map<String, Object> out, long elapsedMs) {
        if (auditTrail == null) {
            return null;
        }
        LoginUser user = null;
        String tenantId = null;
        try {
            user = LoginHelper.getLoginUser();
            tenantId = TenantIsolationGuard.requireTenantId();
        } catch (RuntimeException ignored) {
            // 无登录/租户上下文时不写审计（鉴权层已拒绝）
        }
        if (tenantId == null || tenantId.isBlank()) {
            return null;
        }
        String status = text(out.get("status"));
        String errCode = out.get("code") == null ? null : String.valueOf(out.get("code"));
        String errMsg = out.get("message") == null ? null : String.valueOf(out.get("message"));
        boolean replay = Boolean.TRUE.equals(out.get("idempotentReplay"));
        boolean success = !"FAILED".equals(status);
        Long invocationId = out.get("invocationId") instanceof Number n ? n.longValue() : null;
        String effectiveTrace = out.get("traceId") == null || String.valueOf(out.get("traceId")).isBlank()
            ? traceId : String.valueOf(out.get("traceId"));
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("actionVersion", version);
        detail.put("risk", out.get("risk"));
        detail.put("requestKey", effectiveTrace);
        detail.put("outcome", status.isEmpty() ? (success ? "SUCCESS" : "FAILED") : status);
        detail.put("actorRole", caller);
        detail.put("input", args);
        detail.put("before", null);
        detail.put("after", out.get("result"));
        detail.put("diff", List.of());
        detail.put("eventIds", List.of());
        detail.put("outboxEventIds", List.of());
        String resultDigest = out.get("resultDigest") == null ? "" : String.valueOf(out.get("resultDigest"));
        String paramsDigest = sha256(toJson(args == null ? Map.of() : args));
        return auditTrail.record(tenantId, code, effectiveTrace,
            user == null ? null : user.getUserId(), agent ? "AGENT" : caller, caller, invocationId,
            null, null, paramsDigest, resultDigest, success,
            (int) Math.min(Integer.MAX_VALUE, elapsedMs), errCode, errMsg, replay, detail);
    }

    private Map<String, Object> deny(String code, String message) {
        DENIED.incrementAndGet();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "FAILED");
        out.put("code", code);
        out.put("message", message);
        return out;
    }

    private SysActionDefinition oneDefinition(String tenantId, String code, String version) {
        SysActionDefinition def = definitionMapper.selectOne(new LambdaQueryWrapper<SysActionDefinition>()
            .eq(SysActionDefinition::getTenantId, tenantId)
            .eq(SysActionDefinition::getActionCode, code)
            .eq(SysActionDefinition::getVersion, version));
        if (def == null) {
            throw new ServiceException("[ACTION_NOT_FOUND] 未找到版本: " + code + "@" + version);
        }
        return def;
    }

    private Map<String, Object> describe(SysActionDefinition d, Map<String, Object> m) {
        Map<String, Object> out = new LinkedHashMap<>(m);
        out.put("definitionId", d.getDefinitionId());
        out.put("status", d.getStatus());
        out.put("checksum", d.getChecksum());
        return out;
    }

    private Map<String, Object> parseManifest(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new ServiceException("[ACTION_SERIALIZE_FAILED]");
        }
    }

    private static String requireCode(String actionCode) {
        if (actionCode == null || !CODE.matcher(actionCode.trim()).matches()) {
            throw new ServiceException("[ACTION_CODE_INVALID] Action 编码格式非法");
        }
        return actionCode.trim();
    }

    private static String requireVersion(String version) {
        if (version == null || !SEMVER.matcher(version.trim()).matches()) {
            throw new ServiceException("[ACTION_VERSION_INVALID] version 必须为 SemVer");
        }
        return version.trim();
    }

    private static String requireRequestKey(String key) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw new ServiceException("[ACTION_REQUEST_KEY_REQUIRED] 写操作必须提供 request_key（幂等键）");
        }
        return key.trim();
    }

    private static boolean hasAnyPermission(LoginUser user, List<String> required) {
        if (LoginHelper.isSuperAdmin(user.getUserId())) {
            return true;
        }
        Collection<String> owned = user.getMenuPermission();
        if (owned == null || required.isEmpty()) {
            return false;
        }
        for (String code : required) {
            if (owned.contains(code)) {
                return true;
            }
        }
        return false;
    }

    private LoginUser requireLogin() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[ACTION_FORBIDDEN] 未登录");
        }
        return user;
    }

    private void requirePermission(String code) {
        LoginUser user = requireLogin();
        if (!LoginHelper.isSuperAdmin(user.getUserId())) {
            Collection<String> owned = user.getMenuPermission();
            if (owned == null || !owned.contains(code)) {
                throw new ServiceException("[ACTION_FORBIDDEN] 缺少权限: " + code);
            }
        }
    }

    private static boolean hasPermission(LoginUser user, String code) {
        if (user == null || user.getUserId() == null) {
            return false;
        }
        if (LoginHelper.isSuperAdmin(user.getUserId())) {
            return true;
        }
        Collection<String> owned = user.getMenuPermission();
        return owned != null && owned.contains(code);
    }

    /**
     * 20261227-chenweihua：受限的「经典 REST 本人自确认」判定（仅在操作者无 system:config:edit 时尝试）。
     * <p>
     * 必须同时满足：当前登录用户 id == effectiveApproverId；decision 仅 APPROVE；确认单存在且属于当前租户、
     * 状态 WAIT_CONFIRM（过期仍由后续统一分支升级并拒绝）；非 L4 且 manifest 未声明 requires_human_approval；
     * 对应调用单为本人经典 REST 待确认单：幂等键以 {@code studio-rest:<当前用户id>:} 开头（经典 REST
     * 适配器生成的归属标识）、caller 为 studio-rest 系（网关固定写 studio-rest）、agentAllowed=false、
     * 状态 PENDING_CONFIRMATION。任一条件不满足返回 false，由 confirm 入口按原缺权限语义拒绝。
     */
    private boolean classicRestSelfConfirmEligible(LoginUser operator, Long hitlId, String decision,
                                                   Long approverId) {
        try {
            if (operator == null || operator.getUserId() == null || hitlId == null) {
                return false;
            }
            String d = decision == null ? "" : decision.trim().toUpperCase();
            if (!"APPROVE".equals(d)) {
                return false;
            }
            Long effectiveApproverId = approverId != null ? approverId : safeUserId();
            if (!operator.getUserId().equals(effectiveApproverId)) {
                return false;
            }
            String tenantId = TenantIsolationGuard.requireTenantId();
            SysActionHitl h = hitlMapper.selectById(hitlId);
            if (h == null || !tenantId.equals(h.getTenantId()) || !"WAIT_CONFIRM".equals(h.getState())) {
                return false;
            }
            if ("L4".equals(h.getRisk()) || h.getInvocationId() == null) {
                return false;
            }
            SysActionInvocation inv = invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
                .eq(SysActionInvocation::getTenantId, tenantId)
                .eq(SysActionInvocation::getInvocationId, h.getInvocationId()));
            if (inv == null || !Boolean.FALSE.equals(inv.getAgentAllowed())
                    || !"PENDING_CONFIRMATION".equals(inv.getStatus())) {
                return false;
            }
            String userPrefix = "studio-rest:" + operator.getUserId() + ":";
            String requestKey = inv.getRequestKey();
            if (requestKey == null || !requestKey.startsWith(userPrefix)) {
                return false;
            }
            String caller = inv.getCaller();
            if (caller == null || !("studio-rest".equals(caller) || caller.startsWith(userPrefix))) {
                return false;
            }
            Map<String, Object> m = resolveManifest(tenantId, h.getActionCode(), null);
            return m != null && !Boolean.TRUE.equals(m.get("requires_human_approval"));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static Long safeUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private static String safeMessage(Exception e) {
        String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return msg.length() > 480 ? msg.substring(0, 480) : msg;
    }

    /**
     * G-03：执行期异常的对外错误码分类。
     * 权限/越权类保留 {@code [ACTION_FORBIDDEN]} 语义（控制器映射 HTTP 403），
     * 其余领域执行失败统一 {@code [ACTION_EXECUTION_FAILED]}（HTTP 422），行为不回退。
     */
    static String classifyExecutionFailure(Exception e, String msg) {
        if (isForbiddenFailure(e, msg)) {
            return "[ACTION_FORBIDDEN] " + msg;
        }
        return "[ACTION_EXECUTION_FAILED] " + msg;
    }

    private static boolean isForbiddenFailure(Exception e, String msg) {
        // flowengine-system 不直接依赖 spring-security-access，按异常类名识别，避免新增模块依赖。
        for (Throwable t = e; t != null; t = t.getCause()) {
            String type = t.getClass().getName();
            if (type.equals("org.springframework.security.access.AccessDeniedException")
                    || type.endsWith(".AccessDeniedException")) {
                return true;
            }
            if (t instanceof ServiceException se && se.getCode() != null && se.getCode() == 403) {
                return true;
            }
            String m = t.getMessage();
            if (m != null && containsForbiddenMarker(m)) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return msg != null && containsForbiddenMarker(msg);
    }

    private static boolean containsForbiddenMarker(String text) {
        String upper = text.toUpperCase(java.util.Locale.ROOT);
        return upper.contains("[WORKFLOW_FORBIDDEN]")
                || upper.contains("[ACTION_FORBIDDEN]")
                || upper.contains("FORBIDDEN")
                || text.contains("无权")
                || text.contains("权限不足")
                || text.contains("没有权限")
                || text.contains("越权")
                || text.contains("访问被拒绝");
    }

    private static String text(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static List<String> stringList(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    out.add(String.valueOf(item));
                }
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> stringMap(Map<?, ?> raw) {
        return (Map<String, Object>) raw;
    }

    private static String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
