package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysPolicyDecisionLog;
import org.flowengine.system.domain.SysPolicyDefinition;
import org.flowengine.system.mapper.SysPolicyDecisionLogMapper;
import org.flowengine.system.mapper.SysPolicyDefinitionMapper;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Policy Kernel：确定性 DSL 求值、双人审批、冲突检测、决策日志与能力令牌。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class PolicyKernelActionService implements PolicyKernelActionPort {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long CACHE_MS = 30_000L;
    private static final Set<String> MASKABLE = Set.of("phone", "idCard", "bankCard", "salary", "email", "address");
    private final SysPolicyDefinitionMapper policyMapper;
    private final SysPolicyDecisionLogMapper logMapper;
    private final ObjectMapper objectMapper;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    @Override
    public Map<String, Object> createDraft(String code, String version, Integer priority, String effect,
                                           Map<String, Object> dsl) {
        LoginUser user = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (code == null || code.isBlank() || version == null || !version.matches("^\\d+\\.\\d+\\.\\d+$")) {
            throw new ServiceException("[POLICY_VERSION_INVALID] code/version 非法");
        }
        if (!"ALLOW".equals(effect) && !"DENY".equals(effect)) {
            throw new ServiceException("[POLICY_EFFECT_INVALID] effect 必须为 ALLOW/DENY");
        }
        Long exists = policyMapper.selectCount(new LambdaQueryWrapper<SysPolicyDefinition>()
            .eq(SysPolicyDefinition::getTenantId, tenantId)
            .eq(SysPolicyDefinition::getCode, code)
            .eq(SysPolicyDefinition::getVersion, version));
        if (exists != null && exists > 0) throw new ServiceException("[POLICY_VERSION_EXISTS]");
        validateDsl(dsl);
        SysPolicyDefinition p = new SysPolicyDefinition();
        p.setTenantId(tenantId);
        p.setCode(code);
        p.setVersion(version);
        p.setPriority(priority == null ? 100 : priority);
        p.setEffect(effect);
        try {
            String json = objectMapper.writeValueAsString(dsl);
            p.setDslJson(json);
            p.setChecksum(sha256(json));
        } catch (Exception e) {
            throw new ServiceException("[POLICY_DSL_INVALID]");
        }
        p.setStatus("DRAFT");
        p.setCreatedBy(user.getUserId());
        p.setCreatedAt(LocalDateTime.now());
        policyMapper.insert(p);
        return toMap(p);
    }

    @Override
    public Map<String, Object> submit(String code, String version) {
        requireWrite();
        SysPolicyDefinition p = requirePolicy(code, version);
        if (!"DRAFT".equals(p.getStatus())) throw new ServiceException("[POLICY_STATE_INVALID] 仅 DRAFT 可提交");
        p.setStatus("PENDING_APPROVAL");
        policyMapper.updateById(p);
        return toMap(p);
    }

    @Override
    public Map<String, Object> approve(String code, String version) {
        LoginUser user = requireWrite();
        SysPolicyDefinition p = requirePolicy(code, version);
        if (!"PENDING_APPROVAL".equals(p.getStatus())) {
            throw new ServiceException("[POLICY_STATE_INVALID] 仅 PENDING_APPROVAL 可审批");
        }
        Long uid = user.getUserId();
        if (Objects.equals(uid, p.getCreatedBy()) || Objects.equals(uid, p.getApprovedBy1()) || Objects.equals(uid, p.getApprovedBy2())) {
            throw new ServiceException("[POLICY_DUAL_APPROVAL_REQUIRED] 需两名不同审批人且不能自审");
        }
        if (p.getApprovedBy1() == null) {
            p.setApprovedBy1(uid);
            policyMapper.updateById(p);
            Map<String, Object> out = toMap(p);
            out.put("pendingApprovals", 1);
            return out;
        }
        p.setApprovedBy2(uid);
        activate(p);
        Map<String, Object> out = toMap(p);
        out.put("pendingApprovals", 0);
        return out;
    }

    @Override
    public Map<String, Object> rollback(String code, String version) {
        requireWrite();
        SysPolicyDefinition target = requirePolicy(code, version);
        if ("DRAFT".equals(target.getStatus()) || "PENDING_APPROVAL".equals(target.getStatus())) {
            throw new ServiceException("[POLICY_ROLLBACK_FORBIDDEN] 未审批版本不可回滚");
        }
        List<SysPolicyDefinition> actives = activePolicies(target.getTenantId(), code);
        for (SysPolicyDefinition old : actives) {
            if (!Objects.equals(old.getPolicyId(), target.getPolicyId())) {
                old.setStatus("DEPRECATED");
                policyMapper.updateById(old);
            }
        }
        activate(target);
        return toMap(target);
    }

    @Override
    public List<Map<String, Object>> conflicts() {
        requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<SysPolicyDefinition> actives = policyMapper.selectList(new LambdaQueryWrapper<SysPolicyDefinition>()
            .eq(SysPolicyDefinition::getTenantId, tenantId).eq(SysPolicyDefinition::getStatus, "ACTIVE"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < actives.size(); i++) {
            for (int j = i + 1; j < actives.size(); j++) {
                SysPolicyDefinition a = actives.get(i), b = actives.get(j);
                if (a.getEffect().equals(b.getEffect())) continue;
                if (!Objects.equals(a.getPriority(), b.getPriority())) continue;
                Set<String> aa = new LinkedHashSet<>(actions(parse(a.getDslJson())));
                aa.retainAll(actions(parse(b.getDslJson())));
                if (!aa.isEmpty()) {
                    Map<String, Object> c = new LinkedHashMap<>();
                    c.put("action", aa);
                    c.put("left", a.getCode() + "@" + a.getVersion() + ":" + a.getEffect());
                    c.put("right", b.getCode() + "@" + b.getVersion() + ":" + b.getEffect());
                    c.put("priority", a.getPriority());
                    c.put("type", "EFFECT_CONFLICT");
                    out.add(c);
                }
            }
        }
        return out;
    }

    @Override
    public Map<String, Object> test(String code, String version, Map<String, Object> facts) {
        requireRead();
        SysPolicyDefinition p = requirePolicy(code, version);
        Map<String, Object> dsl = parse(p.getDslJson());
        boolean matched = conditionsMatch(dsl, facts == null ? Map.of() : facts);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", code);
        out.put("version", version);
        out.put("effect", p.getEffect());
        out.put("matched", matched);
        out.put("decision", matched ? p.getEffect() : "NO_MATCH");
        return out;
    }

    @Override
    public Map<String, Object> decide(Map<String, Object> request) {
        LoginUser user = requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        long start = System.nanoTime();
        String action = str(request.get("action"));
        if (action == null) throw new ServiceException("[POLICY_ACTION_REQUIRED]");
        String resourceType = str(request.get("resourceType"));
        String resourceId = str(request.get("resourceId"));
        String correlationId = str(request.get("correlationId"));
        if (correlationId == null) correlationId = UUID.randomUUID().toString();
        Map<String, Object> facts = new LinkedHashMap<>();
        if (request.get("facts") instanceof Map<?, ?> fm) {
            fm.forEach((k, v) -> facts.put(String.valueOf(k), v));
        }
        facts.putIfAbsent("user.id", user.getUserId());
        facts.putIfAbsent("user.deptId", user.getDeptId());
        facts.putIfAbsent("tenantId", tenantId);
        facts.putIfAbsent("roles", user.getRolePermission() == null ? List.of() : user.getRolePermission());
        List<SysPolicyDefinition> active = cachedActive(tenantId);
        List<SysPolicyDefinition> candidates = active.stream()
            .filter(p -> actions(parse(p.getDslJson())).contains(action))
            .sorted(Comparator.comparing((SysPolicyDefinition p) -> p.getPriority() == null ? 0 : p.getPriority()).reversed())
            .toList();
        String decision = null, reason = null, policyCode = null, policyVersion = null;
        Map<String, Object> obligations = new LinkedHashMap<>();
        if (!candidates.isEmpty()) {
            for (SysPolicyDefinition p : candidates) {
                Map<String, Object> dsl = parse(p.getDslJson());
                if (!conditionsMatch(dsl, facts)) continue;
                if ("DENY".equals(p.getEffect())) {
                    decision = "DENY"; reason = "policy denied"; policyCode = p.getCode(); policyVersion = p.getVersion();
                    break;
                }
                if (decision == null) {
                    decision = "ALLOW"; reason = "policy matched"; policyCode = p.getCode(); policyVersion = p.getVersion();
                    if (dsl.get("obligations") instanceof Map<?, ?> om) {
                        om.forEach((k, v) -> obligations.put(String.valueOf(k), v));
                    }
                }
            }
            if (decision == null) {
                decision = "DENY"; reason = "policy conditions not matched";
            }
        } else {
            // D1-05-02 legacy RBAC compatibility fallback
            String permission = str(request.get("permission"));
            boolean legacy = legacyAllow(user, permission == null ? action : permission);
            decision = legacy ? "ALLOW" : "DENY";
            reason = legacy ? "legacy_rbac_allow" : "legacy_rbac_deny";
            policyCode = "legacy.rbac";
            policyVersion = "1.0.0";
        }
        if (!"DENY".equals(decision)) {
            obligations.putIfAbsent("dataScope", LoginHelper.isSuperAdmin(user.getUserId()) ? "ALL" : "DEPT");
            obligations.putIfAbsent("maskFields", List.of());
            obligations.putIfAbsent("requireHitl", false);
        }
        String token = null;
        LocalDateTime expiresAt = null;
        if ("ALLOW".equals(decision)) {
            byte[] bytes = new byte[20];
            RANDOM.nextBytes(bytes);
            token = "cap_" + HexFormat.of().formatHex(bytes);
            expiresAt = LocalDateTime.now().plusMinutes(5);
        }
        long latencyUs = (System.nanoTime() - start) / 1000;
        SysPolicyDecisionLog log = new SysPolicyDecisionLog();
        log.setTenantId(tenantId);
        log.setAction(action);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        log.setSubjectId(user.getUserId());
        log.setDecision(decision);
        log.setReason(reason);
        try { log.setObligations(objectMapper.writeValueAsString(obligations)); }
        catch (Exception e) { log.setObligations("{}"); }
        log.setPolicyCode(policyCode);
        log.setPolicyVersion(policyVersion);
        log.setCapabilityToken(token);
        log.setTokenExpiresAt(expiresAt);
        log.setCorrelationId(correlationId);
        log.setLatencyUs(latencyUs);
        log.setDecidedAt(LocalDateTime.now());
        logMapper.insert(log);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("decisionId", log.getDecisionId());
        out.put("decision", decision);
        out.put("reason", reason);
        out.put("policy", policyCode == null ? null : policyCode + "@" + policyVersion);
        out.put("obligations", obligations);
        out.put("capabilityToken", token);
        out.put("tokenExpiresAt", expiresAt);
        out.put("correlationId", correlationId);
        out.put("latencyUs", latencyUs);
        return out;
    }

    @Override
    public List<Map<String, Object>> decisions(String action, Long subjectId) {
        requireRead();
        LambdaQueryWrapper<SysPolicyDecisionLog> q = new LambdaQueryWrapper<SysPolicyDecisionLog>()
            .eq(SysPolicyDecisionLog::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByDesc(SysPolicyDecisionLog::getDecisionId).last("limit 100");
        if (action != null && !action.isBlank()) q.eq(SysPolicyDecisionLog::getAction, action);
        if (subjectId != null) q.eq(SysPolicyDecisionLog::getSubjectId, subjectId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysPolicyDecisionLog d : logMapper.selectList(q)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("decisionId", d.getDecisionId());
            m.put("action", d.getAction());
            m.put("subjectId", d.getSubjectId());
            m.put("decision", d.getDecision());
            m.put("reason", d.getReason());
            m.put("policy", d.getPolicyCode() == null ? null : d.getPolicyCode() + "@" + d.getPolicyVersion());
            m.put("obligations", parse(d.getObligations()));
            m.put("correlationId", d.getCorrelationId());
            m.put("latencyUs", d.getLatencyUs());
            m.put("decidedAt", d.getDecidedAt());
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> verifyToken(String token, String action, String resourceId) {
        requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysPolicyDecisionLog log = logMapper.selectOne(new LambdaQueryWrapper<SysPolicyDecisionLog>()
            .eq(SysPolicyDecisionLog::getTenantId, tenantId)
            .eq(SysPolicyDecisionLog::getCapabilityToken, token).last("limit 1"));
        Map<String, Object> out = new LinkedHashMap<>();
        boolean valid = log != null && "ALLOW".equals(log.getDecision())
            && (log.getTokenExpiresAt() == null || log.getTokenExpiresAt().isAfter(LocalDateTime.now()))
            && Objects.equals(log.getAction(), action)
            && (resourceId == null || Objects.equals(log.getResourceId(), resourceId));
        out.put("valid", valid);
        out.put("reason", valid ? "ok" : log == null ? "not_found" : "expired_or_scope_mismatch");
        if (valid) {
            out.put("action", log.getAction());
            out.put("resourceId", log.getResourceId());
            out.put("obligations", parse(log.getObligations()));
            out.put("expiresAt", log.getTokenExpiresAt());
        }
        return out;
    }

    @Override
    public Map<String, Object> rbacCheck(String permission, Map<String, Object> resource) {
        LoginUser user = requireRead();
        boolean allowed = legacyAllow(user, permission);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("permission", permission);
        out.put("allowed", allowed);
        out.put("dataScope", LoginHelper.isSuperAdmin(user.getUserId()) ? "ALL" : "DEPT");
        out.put("deptId", user.getDeptId());
        out.put("roles", user.getRolePermission());
        out.put("frontendHiddenNotBoundary", true);
        return out;
    }

    @Override
    public Map<String, Object> fieldMask(List<String> fields) {
        LoginUser user = requireRead();
        boolean admin = LoginHelper.isSuperAdmin(user.getUserId());
        Map<String, Object> values = new LinkedHashMap<>();
        List<String> masked = new ArrayList<>();
        if (fields != null) {
            for (String f : fields) {
                if (MASKABLE.contains(f) && !admin) {
                    values.put(f, "***");
                    masked.add(f);
                } else {
                    values.put(f, "<authorized>");
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fields", values);
        out.put("maskedFields", masked);
        out.put("masked", !masked.isEmpty());
        return out;
    }

    private void activate(SysPolicyDefinition p) {
        for (SysPolicyDefinition old : activePolicies(p.getTenantId(), p.getCode())) {
            if (!Objects.equals(old.getPolicyId(), p.getPolicyId())) {
                old.setStatus("DEPRECATED");
                policyMapper.updateById(old);
            }
        }
        p.setStatus("ACTIVE");
        p.setActivatedAt(LocalDateTime.now());
        policyMapper.updateById(p);
        cache.remove(p.getTenantId());
    }

    private List<SysPolicyDefinition> activePolicies(String tenantId, String code) {
        return policyMapper.selectList(new LambdaQueryWrapper<SysPolicyDefinition>()
            .eq(SysPolicyDefinition::getTenantId, tenantId)
            .eq(SysPolicyDefinition::getCode, code)
            .eq(SysPolicyDefinition::getStatus, "ACTIVE"));
    }

    private List<SysPolicyDefinition> cachedActive(String tenantId) {
        long now = System.currentTimeMillis();
        Cached c = cache.get(tenantId);
        if (c != null && now - c.at < CACHE_MS) return c.rows;
        List<SysPolicyDefinition> rows = policyMapper.selectList(new LambdaQueryWrapper<SysPolicyDefinition>()
            .eq(SysPolicyDefinition::getTenantId, tenantId).eq(SysPolicyDefinition::getStatus, "ACTIVE"));
        cache.put(tenantId, new Cached(rows, now));
        return rows;
    }

    private void validateDsl(Map<String, Object> dsl) {
        if (dsl == null || !(dsl.get("actions") instanceof List<?> acts) || acts.isEmpty()) {
            throw new ServiceException("[POLICY_DSL_INVALID] dsl.actions 必填");
        }
        if (dsl.get("conditions") != null && !(dsl.get("conditions") instanceof List<?>)) {
            throw new ServiceException("[POLICY_DSL_INVALID] dsl.conditions 必须为数组");
        }
    }

    private boolean conditionsMatch(Map<String, Object> dsl, Map<String, Object> facts) {
        Object conds = dsl.get("conditions");
        if (!(conds instanceof List<?> list)) return true;
        for (Object c : list) {
            if (!(c instanceof Map<?, ?> cm)) return false;
            String fact = str(cm.get("fact"));
            String op = str(cm.get("op"));
            Object expected = cm.get("value");
            Object actual = facts.get(fact);
            if (actual == null && fact != null && fact.startsWith("user.")) {
                actual = facts.get(fact.substring(5));
            }
            final String actualValue = String.valueOf(actual);
            boolean ok = switch (op == null ? "EQ" : op) {
                case "EQ" -> Objects.equals(actualValue, String.valueOf(expected));
                case "NE" -> !Objects.equals(actualValue, String.valueOf(expected));
                case "EXISTS" -> actual != null;
                case "IN", "NOT_IN" -> {
                    Collection<?> set = expected instanceof Collection<?> col ? col
                        : expected == null ? List.of() : List.of(expected);
                    boolean in = set.stream().map(String::valueOf).anyMatch(x -> x.equals(actualValue));
                    yield "IN".equals(op) ? in : !in;
                }
                case "CONTAINS" -> actualValue.contains(String.valueOf(expected));
                case "GTE", "LTE" -> {
                    try {
                        double a = Double.parseDouble(actualValue);
                        double e = Double.parseDouble(String.valueOf(expected));
                        yield "GTE".equals(op) ? a >= e : a <= e;
                    } catch (Exception ex) { yield false; }
                }
                default -> false;
            };
            if (!ok) return false;
        }
        return true;
    }

    private boolean legacyAllow(LoginUser user, String permission) {
        if (LoginHelper.isSuperAdmin(user.getUserId())) return true;
        String p = permission == null ? "" : permission;
        Set<String> menu = user.getMenuPermission() == null ? Set.of() : user.getMenuPermission();
        Set<String> role = user.getRolePermission() == null ? Set.of() : user.getRolePermission();
        return menu.contains(p) || menu.contains("*:*:*") || role.contains(p);
    }

    private SysPolicyDefinition requirePolicy(String code, String version) {
        SysPolicyDefinition p = policyMapper.selectOne(new LambdaQueryWrapper<SysPolicyDefinition>()
            .eq(SysPolicyDefinition::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysPolicyDefinition::getCode, code)
            .eq(SysPolicyDefinition::getVersion, version));
        if (p == null) throw new ServiceException("[POLICY_NOT_FOUND]");
        return p;
    }

    private LoginUser requireRead() {
        return require("system:config:list");
    }

    private LoginUser requireWrite() {
        return require("system:config:edit");
    }

    private LoginUser require(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) throw new ServiceException("[POLICY_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[POLICY_FORBIDDEN] 缺少权限: " + permission);
        }
        TenantIsolationGuard.requireTenantId();
        return user;
    }

    private Map<String, Object> toMap(SysPolicyDefinition p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("policyId", p.getPolicyId());
        m.put("code", p.getCode());
        m.put("version", p.getVersion());
        m.put("priority", p.getPriority());
        m.put("effect", p.getEffect());
        m.put("status", p.getStatus());
        m.put("checksum", p.getChecksum());
        m.put("approvedBy1", p.getApprovedBy1());
        m.put("approvedBy2", p.getApprovedBy2());
        m.put("activatedAt", p.getActivatedAt());
        return m;
    }

    private List<String> actions(Map<String, Object> dsl) {
        List<String> out = new ArrayList<>();
        if (dsl.get("actions") instanceof List<?> list) {
            for (Object a : list) out.add(String.valueOf(a));
        }
        return out;
    }

    private Map<String, Object> parse(String json) {
        if (json == null) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private String sha256(String json) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(json.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private record Cached(List<SysPolicyDefinition> rows, long at) {}
}