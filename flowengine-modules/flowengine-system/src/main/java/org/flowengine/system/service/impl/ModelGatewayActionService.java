package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.domain.SysModelDecision;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.domain.SysModelUsage;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationRequest;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationResult;
import org.flowengine.system.integration.ModelGatewaySecretResolver;
import org.flowengine.system.mapper.SysModelDecisionMapper;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.flowengine.workai.domain.error.WaChatException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** Model Gateway：多模型适配、能力/敏感数据路由、配额、降级、重试与租户/Agent/任务成本归集。 */
@Slf4j
@Service
@Transactional(rollbackFor = Exception.class)
public class ModelGatewayActionService implements ModelGatewayActionPort {
    private static final String DEFAULT_PROTOCOL = "OPENAI_COMPATIBLE";
    /** 慢模型注入的最大阻塞时长（毫秒）：防误配拖死请求线程。 */
    private static final long MAX_INJECTED_LATENCY_MS = 60_000L;
    private static final ObjectMapper DECISION_JSON = new ObjectMapper();

    private final SysModelEndpointMapper endpointMapper;
    private final SysModelUsageMapper usageMapper;
    private final ModelGatewayInvocationPort invocationPort;
    /** 审计事件落库（sys_ops_action_event）：持久化 promptAuditHash 与调用摘要，原始 prompt 不落库。 */
    private final SysOpsActionEventMapper auditMapper;
    /** 评测门禁（EvalOps）：模型端点进入可路由 ACTIVE 前必须通过 MODEL 评测，缺门禁一律 fail-closed。 */
    private final EvalOpsActionService evalOps;
    /**
     * 运行期懒解析 EvalOps：EvalOpsActionService 反向字段注入 ModelGatewayActionPort，
     * 若在构造函数里 getIfAvailable() 会构成构造期循环依赖（BeanCurrentlyInCreationException）。
     */
    private final ObjectProvider<EvalOpsActionService> evalOpsProvider;
    /** 模型决策留痕（sys_model_decision）：缺 mapper 的单测/降级上下文跳过，落库失败不阻断主链路。 */
    private final SysModelDecisionMapper decisionMapper;
    /** 故障注入（GS-02 WP-6）：可选依赖，未装配或未开启时行为与改动前完全一致。 */
    private FaultInjectionService faultInjection;

    @Autowired
    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ObjectProvider<ModelGatewayInvocationPort> invocationPortProvider,
                                     ObjectProvider<SysOpsActionEventMapper> auditMapperProvider,
                                     ObjectProvider<EvalOpsActionService> evalOpsProvider,
                                     ObjectProvider<SysModelDecisionMapper> decisionMapperProvider) {
        this(endpointMapper, usageMapper,
             invocationPortProvider == null ? null : invocationPortProvider.getIfAvailable(),
             auditMapperProvider == null ? null : auditMapperProvider.getIfAvailable(),
             null, evalOpsProvider,
             decisionMapperProvider == null ? null : decisionMapperProvider.getIfAvailable());
    }

    @Autowired(required = false)
    public void setFaultInjection(FaultInjectionService faultInjection) {
        this.faultInjection = faultInjection;
    }

    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ModelGatewayInvocationPort invocationPort) {
        this(endpointMapper, usageMapper, invocationPort, null, null, null, null);
    }

    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ModelGatewayInvocationPort invocationPort, SysOpsActionEventMapper auditMapper) {
        this(endpointMapper, usageMapper, invocationPort, auditMapper, null, null, null);
    }

    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ModelGatewayInvocationPort invocationPort, SysOpsActionEventMapper auditMapper,
                                     EvalOpsActionService evalOps) {
        this(endpointMapper, usageMapper, invocationPort, auditMapper, evalOps, null, null);
    }

    /** GS-02 WP-2：单测/窄上下文构造，注入决策留痕 mapper。 */
    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ModelGatewayInvocationPort invocationPort, SysOpsActionEventMapper auditMapper,
                                     EvalOpsActionService evalOps, SysModelDecisionMapper decisionMapper) {
        this(endpointMapper, usageMapper, invocationPort, auditMapper, evalOps, null, decisionMapper);
    }

    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ModelGatewayInvocationPort invocationPort, SysOpsActionEventMapper auditMapper,
                                     EvalOpsActionService evalOps, ObjectProvider<EvalOpsActionService> evalOpsProvider) {
        this(endpointMapper, usageMapper, invocationPort, auditMapper, evalOps, evalOpsProvider, null);
    }

    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper,
                                     ModelGatewayInvocationPort invocationPort, SysOpsActionEventMapper auditMapper,
                                     EvalOpsActionService evalOps, ObjectProvider<EvalOpsActionService> evalOpsProvider,
                                     SysModelDecisionMapper decisionMapper) {
        this.endpointMapper = endpointMapper;
        this.usageMapper = usageMapper;
        this.invocationPort = invocationPort;
        this.auditMapper = auditMapper;
        this.evalOps = evalOps;
        this.evalOpsProvider = evalOpsProvider;
        this.decisionMapper = decisionMapper;
    }

    /** 兼容旧单测/无网关上下文场景：真实模式未接网关时明确失败并降级，绝不回显伪成功。 */
    public ModelGatewayActionService(SysModelEndpointMapper endpointMapper, SysModelUsageMapper usageMapper) {
        this(endpointMapper, usageMapper, (ModelGatewayInvocationPort) null, null, null, null, null);
    }

    @Override
    public Map<String, Object> registerEndpoint(Map<String, Object> body) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = str(body.get("code")), provider = str(body.get("provider")), model = str(body.get("model"));
        if (code == null || provider == null || model == null) throw new ServiceException("[MODEL_FIELDS_REQUIRED]");
        String rawKeyRef = str(body.get("apiKeyRef"));
        String keyRef = rawKeyRef == null ? null : rawKeyRef.trim();
        if (keyRef == null || keyRef.isEmpty()) {
            throw new ServiceException("[MODEL_SECRET_REF_ONLY] apiKeyRef 不能为空，且只能使用 secret:// 或 env:// 引用，禁止明文密钥");
        }
        if (!keyRef.startsWith("secret://") && !keyRef.startsWith("env://")) {
            throw new ServiceException("[MODEL_SECRET_REF_ONLY] apiKeyRef 只能使用 secret:// 或 env:// 引用，禁止明文密钥");
        }
        List<String> caps = list(body.get("capabilities"));
        if (caps.isEmpty()) throw new ServiceException("[MODEL_CAPABILITY_REQUIRED]");
        // 上线门禁：端点只有通过 MODEL 评测才允许进入可路由的 ACTIVE。
        // 显式要求 ACTIVE 且门禁未过 → 直接拒绝，不落任何变更；
        // 未指定状态时默认按门禁结果落库：未通过则落 GRAY（不可路由），并如实回传门禁明细。
        String baseUrl = str(body.get("baseUrl"));
        if (baseUrl != null && !baseUrl.isBlank()) {
            baseUrl = baseUrl.trim();
            if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
                throw new ServiceException("[MODEL_BASE_URL_INVALID] baseUrl 必须以 http:// 或 https:// 开头");
            }
        } else {
            baseUrl = null;
        }
        String requestedStatus = str(body.get("status"));
        String targetVersion = str(body.get("modelVersion")) == null ? model : str(body.get("modelVersion"));
        String suiteCode = str(body.get("evalSuite"));
        Map<String, Object> gate = evalGate(targetVersion, suiteCode);
        boolean gateAllowed = Boolean.TRUE.equals(gate.get("allowed"));
        String effectiveStatus;
        if (requestedStatus == null || requestedStatus.isBlank()) {
            effectiveStatus = gateAllowed ? "ACTIVE" : "GRAY";
        } else {
            if ("ACTIVE".equalsIgnoreCase(requestedStatus) && !gateAllowed) {
                throw new ServiceException("[MODEL_EVAL_GATE_FAILED] 模型端点未通过评测门禁，不得上线: " + gate.get("reason"));
            }
            effectiveStatus = requestedStatus;
        }
        SysModelEndpoint old = findEndpoint(tenantId, code);
        SysModelEndpoint e = old == null ? new SysModelEndpoint() : old;
        e.setTenantId(tenantId); e.setCode(code); e.setProvider(provider); e.setModel(model);
        e.setCapabilities(write(caps)); e.setPriority(body.get("priority") == null ? 100 : Integer.parseInt(String.valueOf(body.get("priority"))));
        // 20261225-chenweihua：同优先级端点按权重平滑轮转，缺省 100
        int weight = body.get("weight") == null ? 100 : Integer.parseInt(String.valueOf(body.get("weight")));
        e.setWeight(Math.max(1, Math.min(100, weight)));
        e.setStatus(effectiveStatus);
        e.setApiKeyRef(keyRef);
        if (baseUrl != null) e.setBaseUrl(baseUrl);
        e.setDataRegion(str(body.get("dataRegion")) == null ? "CN" : str(body.get("dataRegion")));
        e.setQuotaTokens(body.get("quotaTokens") == null ? 1_000_000 : Integer.parseInt(String.valueOf(body.get("quotaTokens"))));
        e.setCostPer1k(body.get("costPer1k") == null ? new BigDecimal("0.01") : new BigDecimal(String.valueOf(body.get("costPer1k"))));
        if (old == null) { e.setCreatedAt(LocalDateTime.now()); endpointMapper.insert(e); } else endpointMapper.updateById(e);
        Map<String, Object> out = endpointView(e);
        out.put("evalGate", gate);
        out.put("statusDowngraded", (requestedStatus == null || requestedStatus.isBlank()) && !gateAllowed);
        out.put("routable", "ACTIVE".equals(e.getStatus()));
        return out;
    }

    /** 模型上线门禁：EvalOps 不可用时一律 fail-closed，绝不放行未评测端点进入路由。 */
    private Map<String, Object> evalGate(String targetVersion, String suiteCode) {
        EvalOpsActionService ops = evalOps != null ? evalOps
            : (evalOpsProvider == null ? null : evalOpsProvider.getIfAvailable());
        if (ops == null) {
            Map<String, Object> unavailable = new LinkedHashMap<>();
            unavailable.put("targetType", "MODEL"); unavailable.put("targetVersion", targetVersion);
            unavailable.put("allowed", false); unavailable.put("runId", null);
            unavailable.put("reason", "eval_gate_unavailable");
            return unavailable;
        }
        return ops.ciGate("MODEL", targetVersion, suiteCode);
    }

    @Override
    public List<Map<String, Object>> endpoints() {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysModelEndpoint e : endpointMapper.selectList(new LambdaQueryWrapper<SysModelEndpoint>()
            .eq(SysModelEndpoint::getTenantId, TenantIsolationGuard.requireTenantId()).orderByDesc(SysModelEndpoint::getPriority))) out.add(endpointView(e));
        return out;
    }

    @Override
    public Map<String, Object> route(String capability, boolean sensitiveData, String requiredRegion) {
        requireRead();
        List<SysModelEndpoint> candidates = candidates(capability, sensitiveData, requiredRegion, null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("capability", capability); out.put("sensitiveData", sensitiveData);
        out.put("requiredRegion", requiredRegion == null ? "CN" : requiredRegion);
        out.put("candidates", candidates.stream().map(SysModelEndpoint::getCode).toList());
        if (candidates.isEmpty()) {
            out.put("degraded", true); out.put("endpoint", null); out.put("fallback", "local-rules");
        } else {
            SysModelEndpoint pick = candidates.get(0);
            out.put("degraded", false); out.put("endpoint", endpointView(pick));
        }
        return out;
    }

    @Override
    public Map<String, Object> invoke(Map<String, Object> body) {
        return doInvoke(body, true);
    }

    /** 20261226-chenweihua：域内 Agent 复用同一路由/配额/成本/审计管线，但权限按业务入口校验。 */
    @Override
    public Map<String, Object> invokeForAgent(Map<String, Object> body) {
        return doInvoke(body, false);
    }

    private Map<String, Object> doInvoke(Map<String, Object> body, boolean configEditRequired) {
        LoginUser u = configEditRequired ? requireWrite() : require("portal:layout:query");
        String tenantId = TenantIsolationGuard.requireTenantId();
        String capability = str(body.get("capability")) == null ? "chat" : str(body.get("capability"));
        String prompt = str(body.get("prompt")) == null ? "" : str(body.get("prompt"));
        String agentCode = str(body.get("agentCode")) == null ? "unspecified" : str(body.get("agentCode"));
        Long taskId = body.get("taskId") == null ? null : Long.valueOf(String.valueOf(body.get("taskId")));
        boolean sensitive = Boolean.TRUE.equals(body.get("sensitiveData"));
        String requiredRegion = sensitive ? "CN" : str(body.get("requiredRegion"));
        String forcedFail = str(body.get("failCode"));
        String correlationId = str(body.get("correlationId"));
        String mode = str(body.get("mode"));
        boolean stubMode = "stub".equalsIgnoreCase(mode);
        int maxTokens = parseInt(body.get("maxTokens"), 0);
        double temperature = parseDouble(body.get("temperature"), 0.3d);
        String promptAuditHash = promptAuditHash(prompt, u.getUserId(), agentCode);
        List<String> attempts = new ArrayList<>();
        List<Map<String, Object>> errors = new ArrayList<>();
        String lastErrorCode = null;
        String lastErrorMessage = null;

        // 评测探测（probeModel/probeEndpoint）允许命中非 ACTIVE 端点：这是模型门禁冷启动的唯一通路；
        // 常规路由与默认 invoke 仍只选 ACTIVE，门禁语义不变。
        List<SysModelEndpoint> probe = probeCandidates(body, capability, sensitive, requiredRegion);
        boolean probeMode = probe != null;
        List<SysModelEndpoint> pool = probeMode ? probe : candidates(capability, sensitive, requiredRegion, null);
        // 20261225-chenweihua：多端点接入加权负载均衡与健康熔断排序，失败仍沿用下方逐个故障转移
        if (!stubMode && pool.size() > 1) {
            pool = rankPool(pool, body, capability, prompt, maxTokens, temperature);
        }
        for (SysModelEndpoint e : pool) {
            if (quotaExceeded(tenantId, e)) {
                attempts.add(e.getCode() + ":QUOTA_EXCEEDED");
                continue;
            }
            boolean forced = e.getCode().equals(forcedFail) || Boolean.TRUE.equals(body.get("simulateFailure"));
            if (forced) {
                long start = System.nanoTime();
                record(tenantId, e.getCode(), agentCode, taskId, 0, 0, BigDecimal.ZERO, "FAILED", elapsedMs(start), correlationId, promptAuditHash, u.getUserId());
                attempts.add(e.getCode() + ":FAILED");
                reportHealth(e.getCode(), false);
                continue;
            }
            if (stubMode) {
                long start = System.nanoTime();
                long latency = elapsedMs(start);
                record(tenantId, e.getCode(), agentCode, taskId, 0, 0, BigDecimal.ZERO, "STUB", latency, correlationId, promptAuditHash, u.getUserId());
                attempts.add(e.getCode() + ":STUB_OK");
                Map<String, Object> out = baseResult(e, agentCode, promptAuditHash, attempts, probeMode);
                String stubOutput = "[stub:" + e.getModel() + "] " + (prompt.length() > 160 ? prompt.substring(0, 160) : prompt);
                out.put("output", stubOutput);
                out.put("promptTokens", 0); out.put("completionTokens", 0); out.put("cost", BigDecimal.ZERO);
                out.put("degraded", false); out.put("mode", "stub"); out.put("stub", true);
                out.put("measured", false); out.put("measurementReason", "stub_mode_no_upstream_call");
                // GS-02 WP-2：stub 返回路径同样落决策留痕（不保存原始 prompt/输出原文，只存摘要）
                recordDecision(tenantId, e.getCode(), e.getProvider(), e.getModel(), "STUB", stubOutput, correlationId, promptAuditHash);
                out.put("latencyMs", latency);
                return out;
            }

            String apiKey;
            try {
                apiKey = ModelGatewaySecretResolver.resolve(e.getApiKeyRef());
            } catch (ServiceException ex) {
                long start = System.nanoTime();
                record(tenantId, e.getCode(), agentCode, taskId, 0, 0, BigDecimal.ZERO, "FAILED", elapsedMs(start), correlationId, promptAuditHash, u.getUserId());
                attempts.add(e.getCode() + ":KEY_RESOLVE_FAILED");
                lastErrorCode = errorCodeOf(ex);
                lastErrorMessage = safeMessage(ex);
                addError(errors, e.getCode(), lastErrorCode, lastErrorMessage);
                reportHealth(e.getCode(), false);
                continue;
            }

            String baseUrl;
            try {
                baseUrl = resolveBaseUrl(e, body);
            } catch (ServiceException ex) {
                long start = System.nanoTime();
                record(tenantId, e.getCode(), agentCode, taskId, 0, 0, BigDecimal.ZERO, "FAILED", elapsedMs(start), correlationId, promptAuditHash, u.getUserId());
                attempts.add(e.getCode() + ":BASE_URL_MISSING");
                lastErrorCode = errorCodeOf(ex);
                lastErrorMessage = safeMessage(ex);
                addError(errors, e.getCode(), lastErrorCode, lastErrorMessage);
                reportHealth(e.getCode(), false);
                continue;
            }

            String protocolType = resolveProtocol(e, body);
            long start = System.nanoTime();
            try {
                if (invocationPort == null) {
                    throw new ServiceException("[MODEL_GATEWAY_UNAVAILABLE] 未接入 OpenAI 兼容模型网关，拒绝回显伪成功");
                }
                applySlowModelFault();
                InvocationResult r = invocationPort.invoke(new InvocationRequest(
                        e.getEndpointId(), e.getCode(), e.getProvider(), e.getPriority() == null ? 0 : e.getPriority(),
                        e.getWeight() == null ? 100 : e.getWeight(),
                        baseUrl, protocolType, apiKey, e.getModel(), capability, prompt, maxTokens, temperature));
                long latency = elapsedMs(start);
                int promptTokens = Math.max(0, r.promptTokens());
                int completionTokens = Math.max(0, r.completionTokens());
                boolean measured = r.usageMeasured();
                BigDecimal cost = measured ? costOf(promptTokens + completionTokens, e.getCostPer1k()) : BigDecimal.ZERO;
                record(tenantId, e.getCode(), agentCode, taskId, promptTokens, completionTokens, cost, "OK", latency, correlationId, promptAuditHash, u.getUserId());
                attempts.add(e.getCode() + ":OK");
                reportHealth(e.getCode(), true);
                Map<String, Object> out = baseResult(e, agentCode, promptAuditHash, attempts, probeMode);
                out.put("output", r.content());
                if (r.reasoning() != null && !r.reasoning().isEmpty()) out.put("reasoning", r.reasoning());
                out.put("promptTokens", promptTokens); out.put("completionTokens", completionTokens);
                out.put("cost", cost); out.put("degraded", false);
                out.put("mode", "live"); out.put("stub", false);
                out.put("measured", measured);
                if (!measured) out.put("measurementReason", "upstream_usage_missing");
                out.put("latencyMs", latency);
                out.put("protocol", protocolType);
                if (r.finishReason() != null) out.put("finishReason", r.finishReason());
                recordDecision(tenantId, e.getCode(), e.getProvider(), e.getModel(), "OK", r.content(), correlationId, promptAuditHash);
                return out;
            } catch (RuntimeException ex) {
                long latency = elapsedMs(start);
                String failureLabel = classifyFailure(ex);
                String code = errorCodeOf(ex);
                String message = safeMessage(ex);
                record(tenantId, e.getCode(), agentCode, taskId, 0, 0, BigDecimal.ZERO, "FAILED", latency, correlationId, promptAuditHash, u.getUserId());
                attempts.add(e.getCode() + ":" + failureLabel);
                lastErrorCode = code;
                lastErrorMessage = message;
                addError(errors, e.getCode(), code, message);
                reportHealth(e.getCode(), false);
            }
        }

        // 全部模型不可用/超限/限流/超时：确定性本地降级，不中断业务。
        long start = System.nanoTime();
        long latency = elapsedMs(start);
        record(tenantId, "local-fallback", agentCode, taskId, 0, 0, BigDecimal.ZERO, "DEGRADED", latency, correlationId, promptAuditHash, u.getUserId());
        attempts.add("local-fallback:DEGRADED");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("endpoint", "local-fallback"); out.put("provider", "builtin"); out.put("model", "rules-v1");
        out.put("output", ""); out.put("promptTokens", 0); out.put("completionTokens", 0); out.put("cost", BigDecimal.ZERO);
        out.put("degraded", true); out.put("fallback", "local-rules");
        out.put("attempts", attempts); out.put("mode", stubMode ? "stub" : "live"); out.put("stub", stubMode);
        out.put("measured", false); out.put("measurementReason", "degraded_local_fallback");
        out.put("latencyMs", latency);
        out.put("reason", "all_endpoints_unavailable_or_quota_exceeded");
        if (!errors.isEmpty()) out.put("errors", errors);
        if (lastErrorCode != null) { out.put("errorCode", lastErrorCode); out.put("errorMessage", lastErrorMessage); }
        out.put("apiKeyMasked", true);
        out.put("promptAuditHash", promptAuditHash);
        if (probeMode) out.put("probe", true);
        // GS-02 WP-2：失败/降级返回路径同样落决策留痕
        recordDecision(tenantId, "local-fallback", "builtin", "rules-v1", "DEGRADED", out.get("output"), correlationId, promptAuditHash);
        return out;
    }

    /**
     * GS-02 WP-6 slow_model 注入：调用上游前按注入参数阻塞，超过 modelTimeoutMs 时按既有超时失败/降级路径处理。
     * 未装配 FaultInjectionService、开关关闭或未注入时立即返回（与改动前完全等价）。
     */
    private void applySlowModelFault() {
        FaultInjectionService fi = faultInjection;
        if (fi == null) {
            return;
        }
        FaultInjectionService.ActiveFault fault = fi.active(FaultInjectionService.TYPE_SLOW_MODEL);
        if (fault == null) {
            return;
        }
        long injectedMs = fault.longParam("injectedLatencyMs", 0L);
        if (injectedMs <= 0) {
            return;
        }
        long timeoutMs = fault.longParam("modelTimeoutMs", 0L);
        if (timeoutMs > 0 && injectedMs > timeoutMs) {
            // 注入延迟超过模型超时阈值：直接按超时快速失败 → classifyFailure=TIMEOUT → 既有降级路径
            throw new ServiceException("[AI_TIMEOUT] 注入慢模型延迟 " + injectedMs + "ms 超过模型超时阈值 " + timeoutMs + "ms");
        }
        long sleepMs = Math.min(injectedMs, MAX_INJECTED_LATENCY_MS);
        try {
            Thread.sleep(sleepMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new ServiceException("[AI_TIMEOUT] 慢模型注入等待被中断");
        }
    }

    /**
     * GS-02 WP-2：按 correlationId 只读回放模型决策留痕（不重调上游模型）。
     * 返回 {correlationId, endpoint, decision{intent, selectedAction, requiresHuman, outputDigest,
     * decisionDigest, status, createdAt}, matchable}；未命中抛 [MODEL_DECISION_NOT_FOUND]。
     */
    @Override
    public Map<String, Object> replayDecision(String correlationId) {
        requireRead();
        if (correlationId == null || correlationId.isBlank()) {
            throw new ServiceException("[MODEL_DECISION_NOT_FOUND] correlationId 不能为空");
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysModelDecision d = decisionMapper == null ? null : decisionMapper.selectOne(new LambdaQueryWrapper<SysModelDecision>()
            .eq(SysModelDecision::getTenantId, tenantId)
            .eq(SysModelDecision::getCorrelationId, correlationId.trim())
            .orderByDesc(SysModelDecision::getDecisionId)
            .last("limit 1"));
        if (d == null) {
            throw new ServiceException("[MODEL_DECISION_NOT_FOUND] 未找到模型决策留痕: " + correlationId);
        }
        Map<String, Object> decision = new LinkedHashMap<>();
        decision.put("intent", d.getIntent());
        decision.put("selectedAction", d.getSelectedAction());
        decision.put("requiresHuman", d.getRequiresHuman());
        decision.put("outputDigest", d.getOutputDigest());
        decision.put("decisionDigest", d.getDecisionDigest());
        decision.put("status", d.getStatus());
        decision.put("createdAt", d.getCreatedAt() == null ? null : d.getCreatedAt().toString());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("correlationId", d.getCorrelationId());
        out.put("endpoint", d.getEndpointCode());
        out.put("decision", decision);
        // matchable：摘要齐全（可拿 outputDigest/decisionDigest 与当轮实际输出比对）才可匹配
        out.put("matchable", d.getDecisionDigest() != null && !d.getDecisionDigest().isBlank()
                && d.getOutputDigest() != null && !d.getOutputDigest().isBlank());
        return out;
    }

    /**
     * GS-02 WP-2：模型决策留痕落库（sys_model_decision）。只保存结构化决策字段与摘要，不保存原始 prompt/输出。
     * 写入失败只记日志吞异常，不阻断模型调用主链路（与 recordAudit 同风格）；缺 mapper 的单测上下文跳过。
     */
    private void recordDecision(String tenantId, String endpointCode, String provider, String model, String status,
                                Object output, String correlationId, String promptAuditHash) {
        if (decisionMapper == null || correlationId == null || correlationId.isBlank()) {
            return;
        }
        try {
            String outputText = output == null ? "" : String.valueOf(output);
            String outputDigest = sha256Hex(outputText);
            String intent = null;
            String selectedAction = null;
            Boolean requiresHuman = null;
            List<String> slotKeys = new ArrayList<>();
            Map<String, Object> parsed = tryParseJsonObject(outputText);
            if (parsed != null) {
                intent = textOf(parsed.get("intent"));
                selectedAction = textOf(parsed.get("action"));
                if (selectedAction == null) {
                    selectedAction = textOf(parsed.get("selectedAction"));
                }
                requiresHuman = boolOf(parsed.get("requiresHuman"));
                if (requiresHuman == null) {
                    requiresHuman = boolOf(parsed.get("requires_human"));
                }
                Object slots = parsed.get("slots");
                if (slots instanceof Map<?, ?> sm) {
                    for (Object k : sm.keySet()) {
                        slotKeys.add(String.valueOf(k));
                    }
                    Collections.sort(slotKeys);
                }
            }
            String decisionDigest = decisionDigest(intent, selectedAction, requiresHuman, slotKeys, outputDigest);
            SysModelDecision d = new SysModelDecision();
            d.setTenantId(tenantId);
            d.setCorrelationId(truncate(correlationId, 128));
            d.setEndpointCode(truncate(endpointCode, 64));
            d.setProvider(truncate(provider, 64));
            d.setModel(truncate(model, 128));
            d.setStatus(truncate(status, 24));
            d.setIntent(truncate(intent, 64));
            d.setSelectedAction(truncate(selectedAction, 128));
            d.setRequiresHuman(requiresHuman);
            d.setOutputDigest(outputDigest);
            d.setDecisionDigest(decisionDigest);
            d.setPromptAuditHash(promptAuditHash);
            d.setCreatedAt(LocalDateTime.now());
            decisionMapper.insert(d);
        } catch (Throwable e) {
            log.warn("[model-decision] 决策留痕落库失败（不影响主调用链）: {}", e.toString());
        }
    }

    /**
     * 决策摘要：sha256(canonical({intent, selectedAction, requiresHuman, slotKeys, outputDigest}))。
     * canonical 规则固定为「键按字典序、紧凑 JSON、null 显式输出、slotKeys 升序」：
     * {"intent":...,"outputDigest":...,"requiresHuman":...,"selectedAction":...,"slotKeys":[...]}
     * 同输入同摘要、不同输入不同摘要。
     */
    static String decisionDigest(String intent, String selectedAction, Boolean requiresHuman, List<String> slotKeys, String outputDigest) {
        List<String> keys = new ArrayList<>();
        if (slotKeys != null) {
            for (String k : slotKeys) {
                if (k != null) {
                    keys.add(k);
                }
            }
        }
        Collections.sort(keys);
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"intent\":").append(jsonString(intent)).append(',');
        sb.append("\"outputDigest\":").append(jsonString(outputDigest)).append(',');
        sb.append("\"requiresHuman\":").append(requiresHuman == null ? "null" : requiresHuman.toString()).append(',');
        sb.append("\"selectedAction\":").append(jsonString(selectedAction)).append(',');
        sb.append("\"slotKeys\":[");
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(jsonString(keys.get(i)));
        }
        sb.append("]}");
        return sha256Hex(sb.toString());
    }

    private static String jsonString(String s) {
        if (s == null) {
            return "null";
        }
        try {
            return DECISION_JSON.writeValueAsString(s);
        } catch (Exception e) {
            return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
    }

    private static String sha256Hex(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((raw == null ? "" : raw).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "0".repeat(64);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> tryParseJsonObject(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (!trimmed.startsWith("{")) {
            return null;
        }
        try {
            Object value = DECISION_JSON.readValue(trimmed, Object.class);
            return value instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String textOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            String t = s.trim();
            return t.isEmpty() ? null : t;
        }
        if (value instanceof Map<?, ?> || value instanceof Collection<?>) {
            return null;
        }
        return String.valueOf(value);
    }

    private static Boolean boolOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(value).trim();
        if ("true".equalsIgnoreCase(s)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(s)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** 按权重与优先级排序候选端点，健康熔断端点后置；排序失败时保留原顺序 */
    private List<SysModelEndpoint> rankPool(List<SysModelEndpoint> pool, Map<String, Object> body,
                                            String capability, String prompt, int maxTokens, double temperature) {
        if (invocationPort == null) return pool;
        try {
            List<InvocationRequest> candidates = new ArrayList<>();
            for (SysModelEndpoint e : pool) {
                String baseUrl = e.getBaseUrl() == null ? "" : e.getBaseUrl();
                candidates.add(new InvocationRequest(e.getEndpointId(), e.getCode(), e.getProvider(),
                        e.getPriority() == null ? 0 : e.getPriority(),
                        e.getWeight() == null ? 100 : e.getWeight(),
                        baseUrl, resolveProtocol(e, body), "", e.getModel(),
                        capability, prompt, maxTokens, temperature));
            }
            List<String> order = invocationPort.rankEndpoints(candidates);
            if (order == null || order.isEmpty()) return pool;
            Map<String, SysModelEndpoint> byCode = new LinkedHashMap<>();
            for (SysModelEndpoint e : pool) byCode.put(e.getCode(), e);
            List<SysModelEndpoint> out = new ArrayList<>(pool.size());
            for (String code : order) {
                SysModelEndpoint e = byCode.remove(code);
                if (e != null) out.add(e);
            }
            out.addAll(byCode.values());
            return out;
        } catch (RuntimeException ignored) {
            return pool;
        }
    }

    private void reportHealth(String endpointCode, boolean success) {
        if (invocationPort == null || endpointCode == null) return;
        try {
            invocationPort.reportEndpointHealth(endpointCode, success);
        } catch (RuntimeException ignored) {
            // 健康上报为增强能力，异常不影响主调用结果
        }
    }

    private Map<String, Object> baseResult(SysModelEndpoint e, String agentCode, String promptAuditHash, List<String> attempts, boolean probe) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("endpoint", e.getCode()); out.put("provider", e.getProvider()); out.put("model", e.getModel());
        out.put("degraded", false); out.put("attempts", attempts);
        if (probe) out.put("probe", true);
        out.put("apiKeyMasked", true); out.put("dataRegion", e.getDataRegion());
        out.put("promptAuditHash", promptAuditHash);
        return out;
    }

    /** prompt 审计哈希：SHA-256(prompt + userId + agentCode)，原始 prompt 不落库、不回显。 */
    private String promptAuditHash(String prompt, Long userId, String agentCode) {
        try {
            String raw = (prompt == null ? "" : prompt) + "\u0000" + (userId == null ? "" : userId) + "\u0000"
                    + (agentCode == null ? "" : agentCode);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "0";
        }
    }

    private boolean quotaExceeded(String tenantId, SysModelEndpoint e) {
        int quota = e.getQuotaTokens() == null ? Integer.MAX_VALUE : e.getQuotaTokens();
        return usedTokens(tenantId, e.getCode()) >= quota;
    }

    private String resolveBaseUrl(SysModelEndpoint e, Map<String, Object> body) {
        String direct = str(body.get("baseUrl"));
        if (direct != null && !direct.isBlank()) return direct.trim();
        if (e.getBaseUrl() != null && !e.getBaseUrl().isBlank()) return e.getBaseUrl().trim();
        String code = e.getCode() == null ? "" : e.getCode().trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (String key : List.of("MODEL_ENDPOINT_" + code + "_BASE_URL", code + "_BASE_URL")) {
            String value = System.getenv(key);
            if (value != null && !value.isBlank()) return value.trim();
        }
        throw new ServiceException("[MODEL_BASE_URL_MISSING] 端点缺少上游地址：请在请求中提供 baseUrl 或配置环境变量 MODEL_ENDPOINT_"
                + code + "_BASE_URL");
    }

    private String resolveProtocol(SysModelEndpoint e, Map<String, Object> body) {
        String protocol = str(body.get("protocol"));
        if (protocol == null || protocol.isBlank()) protocol = str(body.get("protocolType"));
        if (protocol == null || protocol.isBlank()) {
            String code = e.getCode() == null ? "" : e.getCode().trim().toUpperCase(Locale.ROOT).replace('-', '_');
            protocol = System.getenv("MODEL_ENDPOINT_" + code + "_PROTOCOL");
        }
        return protocol == null || protocol.isBlank() ? DEFAULT_PROTOCOL : protocol.trim();
    }

    private BigDecimal costOf(int totalTokens, BigDecimal costPer1k) {
        if (costPer1k == null || totalTokens <= 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(totalTokens).multiply(costPer1k).divide(new BigDecimal("1000"), 6, RoundingMode.HALF_UP);
    }

    private String classifyFailure(RuntimeException ex) {
        String code = errorCodeOf(ex);
        if ("AI_BUSY".equals(code)) return "RATE_LIMITED";
        if ("AI_TIMEOUT".equals(code)) return "TIMEOUT";
        if ("AI_PROVIDER_UNCONFIGURED".equals(code)) {
            String message = ex.getMessage() == null ? "" : ex.getMessage();
            return message.contains("协议") ? "PROTOCOL_UNSUPPORTED" : "CONFIG_ERROR";
        }
        if ("MODEL_GATEWAY_UNAVAILABLE".equals(code)) return "GATEWAY_UNAVAILABLE";
        return "FAILED";
    }

    private String errorCodeOf(RuntimeException ex) {
        if (ex instanceof WaChatException w && w.code() != null) return w.code().name();
        if (ex instanceof ServiceException) {
            String message = ex.getMessage();
            if (message != null && message.startsWith("[")) {
                int end = message.indexOf(']');
                if (end > 1) return message.substring(1, end);
            }
        }
        return "MODEL_INVOKE_FAILED";
    }

    private String safeMessage(RuntimeException ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) return "模型调用失败";
        String cleaned = message.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****");
        return cleaned.length() > 240 ? cleaned.substring(0, 240) + "…" : cleaned;
    }

    private void addError(List<Map<String, Object>> errors, String endpoint, String code, String message) {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("endpoint", endpoint); err.put("code", code); err.put("message", message);
        errors.add(err);
    }

    private long elapsedMs(long startNanos) {
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }

    private int parseInt(Object value, int fallback) {
        if (value == null) return fallback;
        try { return Integer.parseInt(String.valueOf(value)); } catch (NumberFormatException e) { return fallback; }
    }

    private double parseDouble(Object value, double fallback) {
        if (value == null) return fallback;
        try { return Double.parseDouble(String.valueOf(value)); } catch (NumberFormatException e) { return fallback; }
    }

    @Override
    public Map<String, Object> usageSummary(String agentCode, Long taskId) {
        requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        LambdaQueryWrapper<SysModelUsage> q = new LambdaQueryWrapper<SysModelUsage>().eq(SysModelUsage::getTenantId, tenantId);
        if (agentCode != null && !agentCode.isBlank()) q.eq(SysModelUsage::getAgentCode, agentCode);
        if (taskId != null) q.eq(SysModelUsage::getTaskId, taskId);
        List<SysModelUsage> rows = usageMapper.selectList(q);
        Map<String, Map<String, Object>> byEndpoint = new LinkedHashMap<>();
        Map<String, Map<String, Object>> byAgent = new LinkedHashMap<>();
        Map<String, Map<String, Object>> byTask = new LinkedHashMap<>();
        int totalTokens = 0; BigDecimal totalCost = BigDecimal.ZERO; int degraded = 0;
        for (SysModelUsage r : rows) {
            int pt = r.getPromptTokens() == null ? 0 : r.getPromptTokens();
            int ct = r.getCompletionTokens() == null ? 0 : r.getCompletionTokens();
            int tok = pt + ct;
            BigDecimal cost = r.getCost() == null ? BigDecimal.ZERO : r.getCost();
            totalTokens += tok; totalCost = totalCost.add(cost);
            boolean ok = "OK".equals(r.getStatus());
            if (!ok) degraded++;
            accumulate(byEndpoint.computeIfAbsent(r.getEndpointCode() == null ? "unknown" : r.getEndpointCode(),
                    k -> newGroup()), pt, ct, tok, cost, ok);
            String agentKey = r.getAgentCode() == null || r.getAgentCode().isBlank() ? "unspecified" : r.getAgentCode();
            accumulate(byAgent.computeIfAbsent(agentKey, k -> newGroup()), pt, ct, tok, cost, ok);
            String taskKey = r.getTaskId() == null ? "unassigned" : String.valueOf(r.getTaskId());
            accumulate(byTask.computeIfAbsent(taskKey, k -> newGroup()), pt, ct, tok, cost, ok);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenantId); out.put("agentCode", agentCode); out.put("taskId", taskId);
        out.put("calls", rows.size()); out.put("totalTokens", totalTokens); out.put("totalCost", totalCost);
        out.put("degradedOrFailedCalls", degraded); out.put("byEndpoint", byEndpoint);
        out.put("byAgent", byAgent); out.put("byTask", byTask);
        out.put("promptAuditHashScope", "per-call sha256(prompt+userId+agentCode) returned by invoke and persisted to sys_ops_action_event(model.invoke); raw prompt not persisted");
        return out;
    }

    private Map<String, Object> newGroup() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tokens", 0); m.put("promptTokens", 0); m.put("completionTokens", 0);
        m.put("cost", BigDecimal.ZERO); m.put("calls", 0); m.put("degradedOrFailedCalls", 0);
        return m;
    }

    private void accumulate(Map<String, Object> group, int pt, int ct, int tok, BigDecimal cost, boolean ok) {
        group.put("tokens", (Integer) group.get("tokens") + tok);
        group.put("promptTokens", (Integer) group.get("promptTokens") + pt);
        group.put("completionTokens", (Integer) group.get("completionTokens") + ct);
        group.put("cost", ((BigDecimal) group.get("cost")).add(cost));
        group.put("calls", (Integer) group.get("calls") + 1);
        if (!ok) group.put("degradedOrFailedCalls", (Integer) group.get("degradedOrFailedCalls") + 1);
    }

    private List<SysModelEndpoint> candidates(String capability, boolean sensitive, String requiredRegion, String ignore) {
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<SysModelEndpoint> all = endpointMapper.selectList(new LambdaQueryWrapper<SysModelEndpoint>()
            .eq(SysModelEndpoint::getTenantId, tenantId).eq(SysModelEndpoint::getStatus, "ACTIVE").orderByDesc(SysModelEndpoint::getPriority));
        List<SysModelEndpoint> out = new ArrayList<>();
        for (SysModelEndpoint e : all) {
            if (!parseList(e.getCapabilities()).contains(capability == null ? "chat" : capability)) continue;
            if (sensitive && !"CN".equals(e.getDataRegion())) continue;
            if (requiredRegion != null && !requiredRegion.isBlank() && !requiredRegion.equals(e.getDataRegion())) continue;
            if (e.getEndpointId().equals(ignore)) continue;
            out.add(e);
        }
        return out;
    }

    /**
     * 评测探测候选：仅当请求显式带 probeModel / probeEndpoint 时生效，可命中非 ACTIVE 端点（评测门禁的执行器需要）。
     * 返回 null 表示普通调用，走 ACTIVE 路由。ACTIVE 端点优先，其次按优先级。
     */
    private List<SysModelEndpoint> probeCandidates(Map<String, Object> body, String capability, boolean sensitive, String requiredRegion) {
        String probeCode = str(body.get("probeEndpoint"));
        String probeModel = str(body.get("probeModel"));
        boolean hasCode = probeCode != null && !probeCode.isBlank();
        boolean hasModel = probeModel != null && !probeModel.isBlank();
        if (!hasCode && !hasModel) return null;
        String tenantId = TenantIsolationGuard.requireTenantId();
        LambdaQueryWrapper<SysModelEndpoint> q = new LambdaQueryWrapper<SysModelEndpoint>()
            .eq(SysModelEndpoint::getTenantId, tenantId);
        if (hasCode) q.eq(SysModelEndpoint::getCode, probeCode.trim());
        if (hasModel) q.eq(SysModelEndpoint::getModel, probeModel.trim());
        List<SysModelEndpoint> all = endpointMapper.selectList(q);
        List<SysModelEndpoint> out = new ArrayList<>();
        if (all == null) return out;
        List<SysModelEndpoint> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparing((SysModelEndpoint e) -> "ACTIVE".equals(e.getStatus()) ? 0 : 1)
            .thenComparing(e -> e.getPriority() == null ? Integer.MAX_VALUE : e.getPriority(), Comparator.reverseOrder()));
        for (SysModelEndpoint e : sorted) {
            if (!parseList(e.getCapabilities()).contains(capability == null ? "chat" : capability)) continue;
            if (sensitive && !"CN".equals(e.getDataRegion())) continue;
            if (requiredRegion != null && !requiredRegion.isBlank() && !requiredRegion.equals(e.getDataRegion())) continue;
            out.add(e);
        }
        return out;
    }

    private int usedTokens(String tenantId, String endpointCode) {
        int sum = 0;
        for (SysModelUsage u : usageMapper.selectList(new LambdaQueryWrapper<SysModelUsage>()
            .eq(SysModelUsage::getTenantId, tenantId).eq(SysModelUsage::getEndpointCode, endpointCode))) {
            if (endpointCode != null && u.getEndpointCode() != null && !endpointCode.equals(u.getEndpointCode())) continue;
            if ("OK".equals(u.getStatus())) sum += (u.getPromptTokens() == null ? 0 : u.getPromptTokens()) + (u.getCompletionTokens() == null ? 0 : u.getCompletionTokens());
        }
        return sum;
    }

    private void record(String tenantId, String endpoint, String agent, Long taskId, int pt, int ct, BigDecimal cost, String status, long latency, String corr, String promptAuditHash, Long actorId) {
        SysModelUsage u = new SysModelUsage();
        u.setTenantId(tenantId); u.setEndpointCode(endpoint); u.setAgentCode(agent); u.setTaskId(taskId);
        u.setPromptTokens(pt); u.setCompletionTokens(ct); u.setCost(cost); u.setStatus(status);
        u.setLatencyMs(latency); u.setCorrelationId(corr); u.setCreatedAt(LocalDateTime.now());
        usageMapper.insert(u);
        recordAudit(tenantId, actorId, endpoint, agent, taskId, status, latency, corr, promptAuditHash);
    }

    /**
     * prompt 审计哈希与调用摘要落库（sys_ops_action_event，detail 为 JSON，不含原始 prompt/PII）。
     * 审计写入失败不阻断模型调用与用量记账；缺 mapper 的单测/降级上下文跳过。
     */
    private void recordAudit(String tenantId, Long actorId, String endpoint, String agent, Long taskId,
                             String status, long latency, String corr, String promptAuditHash) {
        if (auditMapper == null) return;
        try {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("endpointCode", endpoint);
            detail.put("agentCode", agent);
            detail.put("taskId", taskId);
            detail.put("status", status);
            detail.put("latencyMs", latency);
            detail.put("correlationId", corr);
            detail.put("promptAuditHash", promptAuditHash);
            SysOpsActionEvent ev = new SysOpsActionEvent();
            ev.setTenantId(tenantId);
            ev.setAction("model.invoke");
            ev.setTarget(endpoint);
            ev.setActorId(actorId);
            ev.setResult(status);
            ev.setDetail(new ObjectMapper().writeValueAsString(detail));
            ev.setOccurredAt(LocalDateTime.now());
            auditMapper.insert(ev);
        } catch (Exception ignore) {
            // 审计异常不影响主调用链
        }
    }

    private SysModelEndpoint findEndpoint(String tenantId, String code) {
        return endpointMapper.selectOne(new LambdaQueryWrapper<SysModelEndpoint>()
            .eq(SysModelEndpoint::getTenantId, tenantId).eq(SysModelEndpoint::getCode, code).last("limit 1"));
    }

    private Map<String, Object> endpointView(SysModelEndpoint e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", e.getCode()); m.put("provider", e.getProvider()); m.put("model", e.getModel());
        m.put("capabilities", parseList(e.getCapabilities())); m.put("priority", e.getPriority());
        m.put("weight", e.getWeight() == null ? 100 : e.getWeight()); m.put("status", e.getStatus());
        m.put("apiKeyRef", e.getApiKeyRef() == null ? null : e.getApiKeyRef().replaceAll("[A-Za-z0-9]{8,}", "****"));
        m.put("apiKeyMasked", true); m.put("baseUrl", e.getBaseUrl()); m.put("dataRegion", e.getDataRegion()); m.put("quotaTokens", e.getQuotaTokens());
        m.put("costPer1k", e.getCostPer1k());
        return m;
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private List<String> list(Object o) { List<String> r = new ArrayList<>(); if (o instanceof List<?> l) for (Object x : l) r.add(String.valueOf(x)); return r; }
    private List<String> parseList(String json) { return json == null ? new ArrayList<>() : list(new com.fasterxml.jackson.databind.ObjectMapper().convertValue(safeArray(json), List.class)); }
    private Object safeArray(String json) { try { return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, List.class); } catch (Exception e) { return new ArrayList<>(); } }
    private String write(Object o) { try { return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(o); } catch (Exception e) { return "[]"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[MODEL_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p)))
            throw new ServiceException("[MODEL_FORBIDDEN] 缺少权限: " + p);
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}
