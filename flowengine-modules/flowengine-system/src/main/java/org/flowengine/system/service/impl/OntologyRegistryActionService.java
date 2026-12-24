package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysOntologyDefinition;
import org.flowengine.system.mapper.SysOntologyDefinitionMapper;
import org.flowengine.system.service.OntologyRegistryActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** 本体元模型注册中心：严格校验、版本化、激活与影响分析。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class OntologyRegistryActionService implements OntologyRegistryActionPort {

    private static final Set<String> KINDS = Set.of("OBJECT", "ACTION", "EVENT", "POLICY", "METRIC", "GLOSSARY", "RULE");
    private static final Pattern CODE = Pattern.compile("^[A-Za-z][A-Za-z0-9._-]{1,127}$");
    private static final Pattern SEMVER = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");
    private final SysOntologyDefinitionMapper mapper;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> register(String kind, String code, String version, Map<String, Object> payload) {
        requirePermission("system:config:edit");
        String k = upper(kind);
        if (!KINDS.contains(k)) {
            throw new ServiceException("[ONTOLOGY_KIND_INVALID] 不支持的元模型类型: " + kind);
        }
        if (code == null || !CODE.matcher(code).matches()) {
            throw new ServiceException("[ONTOLOGY_CODE_INVALID] code 格式非法");
        }
        if (version == null || !SEMVER.matcher(version).matches()) {
            throw new ServiceException("[ONTOLOGY_VERSION_INVALID] version 必须为 SemVer");
        }
        if (payload == null) {
            throw new ServiceException("[ONTOLOGY_PAYLOAD_REQUIRED] payload 不能为空");
        }
        validate(k, code, version, payload);
        String tenantId = TenantIsolationGuard.requireTenantId();
        Long exists = mapper.selectCount(new LambdaQueryWrapper<SysOntologyDefinition>()
            .eq(SysOntologyDefinition::getTenantId, tenantId)
            .eq(SysOntologyDefinition::getKind, k)
            .eq(SysOntologyDefinition::getCode, code)
            .eq(SysOntologyDefinition::getVersion, version));
        if (exists != null && exists > 0) {
            throw new ServiceException("[ONTOLOGY_VERSION_EXISTS] 版本已存在");
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new ServiceException("[ONTOLOGY_PAYLOAD_INVALID] JSON 序列化失败");
        }
        SysOntologyDefinition d = new SysOntologyDefinition();
        d.setTenantId(tenantId);
        d.setKind(k);
        d.setCode(code);
        d.setVersion(version);
        d.setDisplayName(text(payload.get("display_name")));
        d.setStatus("DRAFT");
        d.setSchemaJson(json);
        d.setChecksum(sha256(json));
        d.setCreatedBy(safeUserId());
        d.setCreatedAt(LocalDateTime.now());
        mapper.insert(d);
        return toMap(d, payload);
    }

    @Override
    public Map<String, Object> activate(String kind, String code, String version) {
        requirePermission("system:config:edit");
        SysOntologyDefinition target = requireOne(upper(kind), code, version);
        List<SysOntologyDefinition> actives = mapper.selectList(new LambdaQueryWrapper<SysOntologyDefinition>()
            .eq(SysOntologyDefinition::getTenantId, target.getTenantId())
            .eq(SysOntologyDefinition::getKind, target.getKind())
            .eq(SysOntologyDefinition::getCode, target.getCode())
            .eq(SysOntologyDefinition::getStatus, "ACTIVE"));
        for (SysOntologyDefinition old : actives) {
            if (!Objects.equals(old.getDefinitionId(), target.getDefinitionId())) {
                old.setStatus("DEPRECATED");
                mapper.updateById(old);
            }
        }
        target.setStatus("ACTIVE");
        target.setActivatedAt(LocalDateTime.now());
        mapper.updateById(target);
        return toMap(target, parse(target.getSchemaJson()));
    }

    @Override
    public List<Map<String, Object>> list(String kind, String code, String status) {
        requirePermission("system:config:list");
        LambdaQueryWrapper<SysOntologyDefinition> q = new LambdaQueryWrapper<SysOntologyDefinition>()
            .eq(SysOntologyDefinition::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByAsc(SysOntologyDefinition::getKind)
            .orderByAsc(SysOntologyDefinition::getCode)
            .orderByDesc(SysOntologyDefinition::getDefinitionId);
        if (kind != null && !kind.isBlank()) q.eq(SysOntologyDefinition::getKind, upper(kind));
        if (code != null && !code.isBlank()) q.eq(SysOntologyDefinition::getCode, code);
        if (status != null && !status.isBlank()) q.eq(SysOntologyDefinition::getStatus, status.toUpperCase());
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysOntologyDefinition d : mapper.selectList(q)) {
            Map<String, Object> m = toMap(d, null);
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> get(String kind, String code, String version) {
        requirePermission("system:config:list");
        return toMap(requireOne(upper(kind), code, version), null);
    }

    @Override
    public Map<String, Object> diff(String kind, String code, String fromVersion, String toVersion) {
        requirePermission("system:config:list");
        SysOntologyDefinition a = requireOne(upper(kind), code, fromVersion);
        SysOntologyDefinition b = requireOne(upper(kind), code, toVersion);
        Map<String, Object> left = flatten(parse(a.getSchemaJson()));
        Map<String, Object> right = flatten(parse(b.getSchemaJson()));
        List<Map<String, Object>> changes = new ArrayList<>();
        Set<String> keys = new LinkedHashSet<>(left.keySet());
        keys.addAll(right.keySet());
        for (String key : keys) {
            Object x = left.get(key), y = right.get(key);
            if (!Objects.equals(x, y)) {
                Map<String, Object> c = new LinkedHashMap<>();
                c.put("path", key);
                c.put("from", x);
                c.put("to", y);
                changes.add(c);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kind", a.getKind());
        out.put("code", code);
        out.put("fromVersion", fromVersion);
        out.put("toVersion", toVersion);
        out.put("changeCount", changes.size());
        out.put("changes", changes);
        return out;
    }

    @Override
    public Map<String, Object> impact(String kind, String code) {
        requirePermission("system:config:list");
        String k = upper(kind);
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<SysOntologyDefinition> all = mapper.selectList(new LambdaQueryWrapper<SysOntologyDefinition>()
            .eq(SysOntologyDefinition::getTenantId, tenantId));
        List<Map<String, Object>> refs = new ArrayList<>();
        for (SysOntologyDefinition d : all) {
            if (k.equals(d.getKind()) && code.equals(d.getCode())) continue;
            if (d.getSchemaJson() != null && d.getSchemaJson().contains("\"" + code + "\"")) {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("kind", d.getKind());
                r.put("code", d.getCode());
                r.put("version", d.getVersion());
                r.put("status", d.getStatus());
                refs.add(r);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kind", k);
        out.put("code", code);
        out.put("impactedCount", refs.size());
        out.put("impacted", refs);
        out.put("risk", refs.isEmpty() ? "LOW" : refs.size() <= 3 ? "MEDIUM" : "HIGH");
        return out;
    }

    private void validate(String kind, String code, String version, Map<String, Object> p) {
        switch (kind) {
            case "OBJECT" -> validateObject(code, version, p);
            case "METRIC" -> validateMetric(code, version, p);
            case "GLOSSARY" -> validateGlossary(code, version, p);
            case "RULE" -> validateRule(code, version, p);
            default -> {
                if (!code.equals(text(p.get("action"))) && !code.equals(text(p.get("event")))
                        && !code.equals(text(p.get("policy"))) && !code.equals(text(p.get("code")))) {
                    throw new ServiceException("[ONTOLOGY_CODE_MISMATCH] payload 标识与 code 不一致");
                }
            }
        }
        if (!version.equals(text(p.get("version")))) {
            throw new ServiceException("[ONTOLOGY_VERSION_MISMATCH] payload.version 与路径版本不一致");
        }
    }

    private void validateObject(String code, String version, Map<String, Object> p) {
        if (!code.equals(text(p.get("object_type")))) {
            throw new ServiceException("[ONTOLOGY_CODE_MISMATCH] object_type 与 code 不一致");
        }
        for (String key : List.of("display_name", "module", "primary_key", "sensitive_level", "owner")) {
            requireText(p, key);
        }
        if (!(p.get("tenant_scoped") instanceof Boolean)) {
            throw new ServiceException("[ONTOLOGY_FIELD_INVALID] tenant_scoped 必须为 boolean");
        }
        if (!(p.get("properties") instanceof List<?> props) || props.isEmpty()) {
            throw new ServiceException("[ONTOLOGY_PROPERTIES_REQUIRED] properties 不能为空");
        }
        Set<String> propNames = new LinkedHashSet<>();
        for (Object o : props) {
            if (!(o instanceof Map<?, ?> prop)) {
                throw new ServiceException("[ONTOLOGY_PROPERTY_INVALID] property 必须为对象");
            }
            String name = text(prop.get("name"));
            String type = text(prop.get("type"));
            if (name == null || type == null || !(prop.get("required") instanceof Boolean)) {
                throw new ServiceException("[ONTOLOGY_PROPERTY_INVALID] property 缺少 name/type/required");
            }
            if (!propNames.add(name)) {
                throw new ServiceException("[ONTOLOGY_PROPERTY_DUPLICATE] 属性重复: " + name);
            }
        }
        if (!propNames.contains(text(p.get("primary_key")))) {
            throw new ServiceException("[ONTOLOGY_PK_MISSING] primary_key 未在 properties 中声明");
        }
        List<String> states = strings(p.get("states"));
        if (states.isEmpty()) {
            throw new ServiceException("[ONTOLOGY_STATES_REQUIRED] states 不能为空");
        }
        Set<String> actions = new LinkedHashSet<>(strings(p.get("actions")));
        if (actions.isEmpty() || !(p.get("events") instanceof List<?>)) {
            throw new ServiceException("[ONTOLOGY_ACTIONS_EVENTS_REQUIRED] actions/events 必填");
        }
        if (!(p.get("transitions") instanceof List<?> transitions)) {
            throw new ServiceException("[ONTOLOGY_TRANSITIONS_REQUIRED] transitions 必填");
        }
        Set<String> stateSet = new LinkedHashSet<>(states);
        for (Object o : transitions) {
            if (!(o instanceof Map<?, ?> t)) {
                throw new ServiceException("[ONTOLOGY_TRANSITION_INVALID] transition 必须为对象");
            }
            String from = text(t.get("from"));
            String to = text(t.get("to"));
            String action = text(t.get("action"));
            if (from == null || to == null || action == null
                    || !stateSet.contains(from) || !stateSet.contains(to)) {
                throw new ServiceException("[ONTOLOGY_TRANSITION_INVALID] transition 状态未声明");
            }
            if (!actions.contains(action)) {
                throw new ServiceException("[ONTOLOGY_TRANSITION_ACTION_MISSING] transition action 未注册: " + action);
            }
        }
    }

    private void validateMetric(String code, String version, Map<String, Object> p) {
        if (!code.equals(text(p.get("metric")))) {
            throw new ServiceException("[ONTOLOGY_CODE_MISMATCH] metric 与 code 不一致");
        }
        for (String key : List.of("display_name", "business_definition", "formula", "owner")) {
            requireText(p, key);
        }
        if (!(p.get("grain") instanceof List<?> g) || g.isEmpty()) {
            throw new ServiceException("[ONTOLOGY_METRIC_GRAIN_REQUIRED] grain 不能为空");
        }
        if (!(p.get("source") instanceof Map<?, ?> source) || text(source.get("service")) == null) {
            throw new ServiceException("[ONTOLOGY_METRIC_SOURCE_REQUIRED] source.service 必填");
        }
        if (!(p.get("test_cases") instanceof List<?> tc) || tc.isEmpty()) {
            throw new ServiceException("[ONTOLOGY_METRIC_TEST_REQUIRED] 至少一个 test_cases 校验用例");
        }
        if (!(p.get("authoritative") instanceof Boolean)) {
            throw new ServiceException("[ONTOLOGY_FIELD_INVALID] authoritative 必须为 boolean");
        }
    }

    private void validateGlossary(String code, String version, Map<String, Object> p) {
        if (!code.equals(text(p.get("term")))) {
            throw new ServiceException("[ONTOLOGY_CODE_MISMATCH] term 与 code 不一致");
        }
        for (String key : List.of("display_name", "definition", "owner")) {
            requireText(p, key);
        }
    }

    private void validateRule(String code, String version, Map<String, Object> p) {
        if (!code.equals(text(p.get("rule")))) {
            throw new ServiceException("[ONTOLOGY_CODE_MISMATCH] rule 与 code 不一致");
        }
        for (String key : List.of("display_name", "condition", "owner", "kind")) {
            requireText(p, key);
        }
        if (!(p.get("scope") instanceof Map<?, ?>) || !(p.get("consequences") instanceof List<?> c) || c.isEmpty()
                || !(p.get("tests") instanceof List<?> t) || t.isEmpty()
                || !(p.get("rollback") instanceof Map<?, ?>)) {
            throw new ServiceException("[ONTOLOGY_RULE_INCOMPLETE] scope/consequences/tests/rollback 必填");
        }
        if (!(p.get("priority") instanceof Number)) {
            throw new ServiceException("[ONTOLOGY_FIELD_INVALID] priority 必须为数字");
        }
    }

    private SysOntologyDefinition requireOne(String kind, String code, String version) {
        SysOntologyDefinition d = mapper.selectOne(new LambdaQueryWrapper<SysOntologyDefinition>()
            .eq(SysOntologyDefinition::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysOntologyDefinition::getKind, kind)
            .eq(SysOntologyDefinition::getCode, code)
            .eq(SysOntologyDefinition::getVersion, version));
        if (d == null) {
            throw new ServiceException("[ONTOLOGY_NOT_FOUND] 定义不存在");
        }
        return d;
    }

    private void requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[ONTOLOGY_FORBIDDEN] 未登录");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[ONTOLOGY_FORBIDDEN] 缺少权限: " + permission);
        }
        TenantIsolationGuard.requireTenantId();
    }

    private void requireText(Map<String, Object> p, String key) {
        if (text(p.get(key)) == null) {
            throw new ServiceException("[ONTOLOGY_FIELD_REQUIRED] 缺少字段: " + key);
        }
    }

    private List<String> strings(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object x : list) {
                if (x != null) out.add(String.valueOf(x));
            }
        }
        return out;
    }

    private Map<String, Object> parse(String json) {
        try {
            return objectMapper.readValue(json, LinkedHashMap.class);
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private Map<String, Object> flatten(Map<String, Object> source) {
        Map<String, Object> out = new LinkedHashMap<>();
        flatten("", source, out);
        return out;
    }

    private void flatten(String prefix, Object value, Map<String, Object> out) {
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                String key = prefix.isEmpty() ? String.valueOf(e.getKey()) : prefix + "." + e.getKey();
                flatten(key, e.getValue(), out);
            }
        } else if (value instanceof List<?> list) {
            out.put(prefix + ".length", list.size());
            for (int i = 0; i < list.size(); i++) {
                flatten(prefix + "[" + i + "]", list.get(i), out);
            }
        } else {
            out.put(prefix, value);
        }
    }

    private Map<String, Object> toMap(SysOntologyDefinition d, Map<String, Object> payload) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("definitionId", d.getDefinitionId());
        m.put("kind", d.getKind());
        m.put("code", d.getCode());
        m.put("version", d.getVersion());
        m.put("displayName", d.getDisplayName());
        m.put("status", d.getStatus());
        m.put("checksum", d.getChecksum());
        m.put("createdAt", d.getCreatedAt());
        m.put("activatedAt", d.getActivatedAt());
        m.put("schema", payload == null ? parse(d.getSchemaJson()) : payload);
        return m;
    }

    private Long safeUserId() {
        try { return LoginHelper.getUserId(); } catch (Exception e) { return null; }
    }

    private String upper(String s) {
        return s == null ? "" : s.trim().toUpperCase();
    }

    private String text(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    private String sha256(String json) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(json.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}