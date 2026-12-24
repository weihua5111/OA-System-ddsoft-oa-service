package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.domain.SysModelUsage;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/** Model Gateway：多模型适配、能力/敏感数据路由、配额、降级、重试与租户/Agent/任务成本归集。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class ModelGatewayActionService implements ModelGatewayActionPort {
    private final SysModelEndpointMapper endpointMapper;
    private final SysModelUsageMapper usageMapper;

    @Override
    public Map<String, Object> registerEndpoint(Map<String, Object> body) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = str(body.get("code")), provider = str(body.get("provider")), model = str(body.get("model"));
        if (code == null || provider == null || model == null) throw new ServiceException("[MODEL_FIELDS_REQUIRED]");
        String keyRef = str(body.get("apiKeyRef"));
        if (keyRef != null && (keyRef.startsWith("sk-") || keyRef.length() > 12 && !keyRef.startsWith("secret://") && !keyRef.startsWith("env://"))) {
            throw new ServiceException("[MODEL_SECRET_REF_ONLY] apiKeyRef 只能使用 secret:// 或 env:// 引用，禁止明文密钥");
        }
        List<String> caps = list(body.get("capabilities"));
        if (caps.isEmpty()) throw new ServiceException("[MODEL_CAPABILITY_REQUIRED]");
        SysModelEndpoint old = findEndpoint(tenantId, code);
        SysModelEndpoint e = old == null ? new SysModelEndpoint() : old;
        e.setTenantId(tenantId); e.setCode(code); e.setProvider(provider); e.setModel(model);
        e.setCapabilities(write(caps)); e.setPriority(body.get("priority") == null ? 100 : Integer.parseInt(String.valueOf(body.get("priority"))));
        e.setStatus(str(body.get("status")) == null ? "ACTIVE" : str(body.get("status")));
        e.setApiKeyRef(keyRef == null ? "env://" + code.toUpperCase().replace('-', '_') + "_KEY" : keyRef);
        e.setDataRegion(str(body.get("dataRegion")) == null ? "CN" : str(body.get("dataRegion")));
        e.setQuotaTokens(body.get("quotaTokens") == null ? 1_000_000 : Integer.parseInt(String.valueOf(body.get("quotaTokens"))));
        e.setCostPer1k(body.get("costPer1k") == null ? new BigDecimal("0.01") : new BigDecimal(String.valueOf(body.get("costPer1k"))));
        if (old == null) { e.setCreatedAt(LocalDateTime.now()); endpointMapper.insert(e); } else endpointMapper.updateById(e);
        return endpointView(e);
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
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String capability = str(body.get("capability")) == null ? "chat" : str(body.get("capability"));
        String prompt = str(body.get("prompt")) == null ? "" : str(body.get("prompt"));
        String agentCode = str(body.get("agentCode")) == null ? "unspecified" : str(body.get("agentCode"));
        Long taskId = body.get("taskId") == null ? null : Long.valueOf(String.valueOf(body.get("taskId")));
        boolean sensitive = Boolean.TRUE.equals(body.get("sensitiveData"));
        String requiredRegion = sensitive ? "CN" : str(body.get("requiredRegion"));
        String forcedFail = str(body.get("failCode"));
        List<String> attempts = new ArrayList<>();
        for (SysModelEndpoint e : candidates(capability, sensitive, requiredRegion, null)) {
            int promptTokens = Math.max(1, prompt.length() / 2), completionTokens = 80 + (prompt.length() % 120);
            int estimated = promptTokens + completionTokens;
            if (usedTokens(tenantId, e.getCode()) + estimated > e.getQuotaTokens()) {
                attempts.add(e.getCode() + ":QUOTA_EXCEEDED");
                continue;
            }
            boolean failed = e.getCode().equals(forcedFail) || Boolean.TRUE.equals(body.get("simulateFailure"));
            BigDecimal cost = BigDecimal.valueOf(estimated).multiply(e.getCostPer1k()).divide(new BigDecimal("1000"), 6, RoundingMode.HALF_UP);
            LocalDateTime now = LocalDateTime.now();
            if (failed) {
                record(tenantId, e.getCode(), agentCode, taskId, 0, 0, BigDecimal.ZERO, "FAILED", 50L, str(body.get("correlationId")));
                attempts.add(e.getCode() + ":FAILED");
                continue;
            }
            record(tenantId, e.getCode(), agentCode, taskId, promptTokens, completionTokens, cost, "OK", 120L + prompt.length() % 80, str(body.get("correlationId")));
            attempts.add(e.getCode() + ":OK");
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("endpoint", e.getCode()); out.put("provider", e.getProvider()); out.put("model", e.getModel());
            out.put("output", "[" + e.getModel() + "] " + (prompt.length() > 160 ? prompt.substring(0, 160) : prompt));
            out.put("promptTokens", promptTokens); out.put("completionTokens", completionTokens);
            out.put("cost", cost); out.put("degraded", false); out.put("attempts", attempts);
            out.put("apiKeyMasked", true); out.put("dataRegion", e.getDataRegion());
            out.put("promptAuditHash", Integer.toHexString(Objects.hash(prompt, u.getUserId(), agentCode)));
            return out;
        }
        // 全部模型不可用/超限：确定性本地降级，不中断业务。
        record(tenantId, "local-fallback", agentCode, taskId, 0, 0, BigDecimal.ZERO, "DEGRADED", 5L, str(body.get("correlationId")));
        attempts.add("local-fallback:DEGRADED");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("endpoint", "local-fallback"); out.put("provider", "builtin"); out.put("model", "rules-v1");
        out.put("output", "local-fallback: " + (prompt.length() > 120 ? prompt.substring(0, 120) : prompt));
        out.put("promptTokens", 0); out.put("completionTokens", 0); out.put("cost", BigDecimal.ZERO);
        out.put("degraded", true); out.put("attempts", attempts); out.put("reason", "all_endpoints_unavailable_or_quota_exceeded");
        return out;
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
        int totalTokens = 0; BigDecimal totalCost = BigDecimal.ZERO; int degraded = 0;
        for (SysModelUsage r : rows) {
            int tok = (r.getPromptTokens() == null ? 0 : r.getPromptTokens()) + (r.getCompletionTokens() == null ? 0 : r.getCompletionTokens());
            totalTokens += tok; totalCost = totalCost.add(r.getCost() == null ? BigDecimal.ZERO : r.getCost());
            if (!"OK".equals(r.getStatus())) degraded++;
            Map<String, Object> x = byEndpoint.computeIfAbsent(r.getEndpointCode(), k -> {
                Map<String, Object> m = new LinkedHashMap<>(); m.put("tokens", 0); m.put("cost", BigDecimal.ZERO); m.put("calls", 0); return m;
            });
            x.put("tokens", (Integer) x.get("tokens") + tok);
            x.put("cost", ((BigDecimal) x.get("cost")).add(r.getCost() == null ? BigDecimal.ZERO : r.getCost()));
            x.put("calls", (Integer) x.get("calls") + 1);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenantId); out.put("agentCode", agentCode); out.put("taskId", taskId);
        out.put("calls", rows.size()); out.put("totalTokens", totalTokens); out.put("totalCost", totalCost);
        out.put("degradedOrFailedCalls", degraded); out.put("byEndpoint", byEndpoint);
        return out;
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

    private int usedTokens(String tenantId, String endpointCode) {
        int sum = 0;
        for (SysModelUsage u : usageMapper.selectList(new LambdaQueryWrapper<SysModelUsage>()
            .eq(SysModelUsage::getTenantId, tenantId).eq(SysModelUsage::getEndpointCode, endpointCode))) {
            if ("OK".equals(u.getStatus())) sum += (u.getPromptTokens() == null ? 0 : u.getPromptTokens()) + (u.getCompletionTokens() == null ? 0 : u.getCompletionTokens());
        }
        return sum;
    }

    private void record(String tenantId, String endpoint, String agent, Long taskId, int pt, int ct, BigDecimal cost, String status, long latency, String corr) {
        SysModelUsage u = new SysModelUsage();
        u.setTenantId(tenantId); u.setEndpointCode(endpoint); u.setAgentCode(agent); u.setTaskId(taskId);
        u.setPromptTokens(pt); u.setCompletionTokens(ct); u.setCost(cost); u.setStatus(status);
        u.setLatencyMs(latency); u.setCorrelationId(corr); u.setCreatedAt(LocalDateTime.now());
        usageMapper.insert(u);
    }

    private SysModelEndpoint findEndpoint(String tenantId, String code) {
        return endpointMapper.selectOne(new LambdaQueryWrapper<SysModelEndpoint>()
            .eq(SysModelEndpoint::getTenantId, tenantId).eq(SysModelEndpoint::getCode, code).last("limit 1"));
    }

    private Map<String, Object> endpointView(SysModelEndpoint e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", e.getCode()); m.put("provider", e.getProvider()); m.put("model", e.getModel());
        m.put("capabilities", parseList(e.getCapabilities())); m.put("priority", e.getPriority()); m.put("status", e.getStatus());
        m.put("apiKeyRef", e.getApiKeyRef() == null ? null : e.getApiKeyRef().replaceAll("[A-Za-z0-9]{8,}", "****"));
        m.put("apiKeyMasked", true); m.put("dataRegion", e.getDataRegion()); m.put("quotaTokens", e.getQuotaTokens());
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