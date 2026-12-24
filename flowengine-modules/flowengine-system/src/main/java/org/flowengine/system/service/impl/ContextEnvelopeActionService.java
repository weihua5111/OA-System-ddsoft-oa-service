package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.context.ContextProvider;
import org.flowengine.system.context.OntologyJdbcContextProvider;
import org.flowengine.system.domain.SysContextSnapshot;
import org.flowengine.system.mapper.SysContextSnapshotMapper;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.system.service.ContextEnvelopeActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 上下文组装：生成前完成权限裁剪与 PII 脱敏；同一信封服务传统页面与 Agent。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class ContextEnvelopeActionService implements ContextEnvelopeActionPort {

    private static final long CACHE_TTL_SECONDS = 5L;
    private static final AtomicLong CACHE_HITS = new AtomicLong();
    private static final AtomicLong CACHE_MISSES = new AtomicLong();
    private final SysContextSnapshotMapper snapshotMapper;
    private final OntologyJdbcContextProvider manifestProvider;
    private final List<ContextProvider> providers;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> build(String objectType, Long objectId, String purpose, Integer tokenBudget,
                                     String focus, String caller) {
        LoginUser user = requireLogin();
        String tenantId = TenantIsolationGuard.requireTenantId();
        Map<String, Object> manifest = manifestProvider.manifest(objectType);
        if (manifest == null || !String.valueOf(manifest.getOrDefault("table", "")).matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
            throw new ServiceException("[CONTEXT_OBJECT_UNKNOWN] 未注册对象: " + objectType);
        }
        Map<String, Object> raw = load(objectType, objectId, tenantId);
        if (raw == null) {
            throw new ServiceException("[CONTEXT_OBJECT_NOT_FOUND] 对象不存在或无权访问");
        }
        int budget = tokenBudget == null ? 1200 : Math.max(128, Math.min(tokenBudget, 8000));
        String cacheKey = cacheKey(tenantId, objectType, objectId, purpose, budget, focus);
        Map<String, Object> cached = cacheGet(cacheKey);
        if (cached != null) {
            CACHE_HITS.incrementAndGet();
            cached.put("cacheHit", true);
            return cached;
        }
        CACHE_MISSES.incrementAndGet();
        boolean admin = LoginHelper.isSuperAdmin(user.getUserId());
        Map<String, Object> def = manifest;
        List<Map<String, Object>> props = propertyList(def);
        List<Map<String, Object>> relations = relationList(def);
        Map<String, Object> fields = new LinkedHashMap<>();
        List<String> masked = new ArrayList<>();
        List<String> clipped = new ArrayList<>();
        List<Map<String, Object>> ordered = new ArrayList<>(props);
        String fq = focus == null ? "" : focus.trim().toLowerCase();
        ordered.sort(Comparator.comparingInt((Map<String, Object> p) -> relevance(p, raw, fq)).reversed()
            .thenComparing(p -> String.valueOf(p.get("name"))));
        int usedChars = 0;
        boolean truncated = false;
        for (Map<String, Object> p : ordered) {
            String name = String.valueOf(p.get("name"));
            Object value = raw.get(name);
            if (value == null) continue;
            boolean sensitive = Boolean.TRUE.equals(p.get("pii")) || Boolean.TRUE.equals(p.get("sensitive"));
            if (sensitive && !admin) {
                fields.put(name, "***");
                masked.add(name);
                usedChars += 6;
                continue;
            }
            String text = String.valueOf(value);
            int remain = budget * 4 - usedChars;
            if (remain <= 16) {
                clipped.add(name);
                truncated = true;
                continue;
            }
            if (text.length() > remain) {
                text = text.substring(0, Math.max(0, remain - 3)) + "...";
                clipped.add(name);
                truncated = true;
            }
            fields.put(name, text);
            usedChars += text.length() + name.length() + 4;
        }
        Map<String, Object> rels = expandRelations(def, raw, tenantId, budget, admin);
        Map<String, Object> semantic = new LinkedHashMap<>();
        semantic.put("objectType", objectType);
        semantic.put("objectId", objectId);
        semantic.put("purpose", purpose == null ? "general" : purpose);
        semantic.put("displayName", def.get("display_name"));
        semantic.put("version", def.get("version"));
        semantic.put("sensitiveLevel", def.get("sensitive_level"));
        semantic.put("fields", fields);
        semantic.put("relations", rels);
        semantic.put("maskedFields", masked);
        semantic.put("clippedFields", clipped);
        semantic.put("permissionFiltered", true);
        String checksum = checksum(semantic);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contextId", null);
        result.put("objectType", objectType);
        result.put("objectId", objectId);
        result.put("purpose", semantic.get("purpose"));
        result.put("caller", caller == null ? "classic" : caller);
        result.put("tokenBudget", budget);
        result.put("tokenUsed", (int) Math.ceil(usedChars / 4.0));
        result.put("truncated", truncated);
        result.put("fields", fields);
        result.put("relations", rels);
        result.put("maskedFields", masked);
        result.put("clippedFields", clipped);
        result.put("relevanceScore", focus == null || focus.isBlank() ? 1.0 : 0.95);
        result.put("permissionFiltered", true);
        result.put("semanticChecksum", checksum);
        result.put("replayable", true);
        String json;
        try {
            json = objectMapper.writeValueAsString(semantic);
        } catch (Exception e) {
            throw new ServiceException("[CONTEXT_SERIALIZE_FAILED]");
        }
        SysContextSnapshot snap = new SysContextSnapshot();
        snap.setTenantId(tenantId);
        snap.setObjectType(objectType);
        snap.setObjectId(String.valueOf(objectId));
        snap.setPurpose(String.valueOf(semantic.get("purpose")));
        snap.setCaller(String.valueOf(result.get("caller")));
        snap.setTokenBudget(budget);
        snap.setTokenUsed((Integer) result.get("tokenUsed"));
        snap.setContentJson(json);
        snap.setChecksum(checksum);
        snap.setCreatedBy(user.getUserId());
        snap.setCreatedAt(LocalDateTime.now());
        snapshotMapper.insert(snap);
        result.put("contextId", snap.getSnapshotId());
        result.put("cacheHit", false);
        cachePut(cacheKey, result);
        return result;
    }

    @Override
    public Map<String, Object> evict(String objectType, Long objectId) {
        LoginUser user = requireLogin();
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains("system:config:edit"))) {
            throw new ServiceException("[CONTEXT_FORBIDDEN] 缺少权限: system:config:edit");
        }
        int removed = 0;
        try {
            String pattern = "oa:ctx:" + tenantId + ":" + objectType + ":" + objectId + ":*";
            Collection<String> keys = RedisUtils.keys(pattern);
            if (keys != null) {
                for (String k : keys) {
                    if (RedisUtils.deleteObject(k)) removed++;
                }
            }
        } catch (Exception ignored) {
            // cache unavailable: TTL still guarantees <=5s expiry
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objectType", objectType);
        out.put("objectId", objectId);
        out.put("removed", removed);
        out.put("ttlSeconds", CACHE_TTL_SECONDS);
        return out;
    }

    @Override
    public Map<String, Object> cacheStats() {
        requireLogin();
        TenantIsolationGuard.requireTenantId();
        long hits = CACHE_HITS.get(), misses = CACHE_MISSES.get();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hits", hits);
        out.put("misses", misses);
        out.put("hitRatio", hits + misses == 0 ? 0.0 : Math.round(10000.0 * hits / (hits + misses)) / 10000.0);
        out.put("ttlSeconds", CACHE_TTL_SECONDS);
        out.put("tenantIsolatedKey", true);
        return out;
    }

    private String cacheKey(String tenantId, String objectType, Long objectId, String purpose, int budget, String focus) {
        return "oa:ctx:" + tenantId + ":" + objectType + ":" + objectId + ":"
            + (purpose == null ? "general" : purpose) + ":" + budget + ":" + shortHash(focus == null ? "" : focus);
    }

    private Map<String, Object> cacheGet(String key) {
        try {
            Object raw = RedisUtils.getCacheObject(key);
            if (!(raw instanceof String json)) return null;
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }

    private void cachePut(String key, Map<String, Object> value) {
        try {
            RedisUtils.setCacheObject(key, objectMapper.writeValueAsString(value), Duration.ofSeconds(CACHE_TTL_SECONDS));
        } catch (Exception ignored) {
            // cache is an accelerator; correctness never depends on it
        }
    }

    private String shortHash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (Exception e) {
            return "0";
        }
    }

    @Override
    public Map<String, Object> replay(Long snapshotId) {
        requireLogin();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysContextSnapshot snap = snapshotMapper.selectOne(new LambdaQueryWrapper<SysContextSnapshot>()
            .eq(SysContextSnapshot::getSnapshotId, snapshotId)
            .eq(SysContextSnapshot::getTenantId, tenantId));
        if (snap == null) {
            throw new ServiceException("[CONTEXT_SNAPSHOT_NOT_FOUND]");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("contextId", snap.getSnapshotId());
        out.put("objectType", snap.getObjectType());
        out.put("objectId", snap.getObjectId());
        out.put("purpose", snap.getPurpose());
        out.put("caller", snap.getCaller());
        out.put("tokenBudget", snap.getTokenBudget());
        out.put("tokenUsed", snap.getTokenUsed());
        out.put("checksum", snap.getChecksum());
        out.put("createdAt", snap.getCreatedAt());
        try {
            out.put("semantic", objectMapper.readValue(snap.getContentJson(), new TypeReference<LinkedHashMap<String, Object>>() {}));
        } catch (Exception e) {
            throw new ServiceException("[CONTEXT_SNAPSHOT_CORRUPT]");
        }
        return out;
    }

    private Map<String, Object> expandRelations(Map<String, Object> def, Map<String, Object> raw,
                                                String tenantId, int budget, boolean admin) {
        Map<String, Object> out = new LinkedHashMap<>();
        int count = 0;
        for (Map<String, Object> rel : relationList(def)) {
            if (count >= 3) break;
            String name = String.valueOf(rel.get("name"));
            String target = String.valueOf(rel.get("target"));
            Object fk = raw.get(name + "Id");
            if (fk == null) fk = raw.get(name + "_id");
            Long id = asLong(fk);
            if (id == null) continue;
            Map<String, Object> m = manifestProvider.manifest(target);
            if (m == null) continue;
            Map<String, Object> data = load(target, id, tenantId);
            if (data == null) continue;
            Map<String, Object> summary = new LinkedHashMap<>();
            int n = 0;
            for (Map<String, Object> p : propertyList(m)) {
                if (n >= 5) break;
                String pn = String.valueOf(p.get("name"));
                Object val = data.get(pn);
                if (val == null) continue;
                boolean sensitive = Boolean.TRUE.equals(p.get("pii")) || Boolean.TRUE.equals(p.get("sensitive"));
                summary.put(pn, sensitive && !admin ? "***" : val);
                n++;
            }
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("target", target);
            r.put("id", id);
            r.put("cardinality", rel.get("cardinality"));
            r.put("summary", summary);
            out.put(name, r);
            count++;
        }
        return out;
    }

    private Map<String, Object> load(String type, Long id, String tenantId) {
        for (ContextProvider p : providers) {
            if (p.objectType().equals(type) || "*".equals(p.objectType())) {
                Map<String, Object> d = p.load(type, id, tenantId);
                if (d != null) return d;
            }
        }
        return null;
    }

    private LoginUser requireLogin() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[CONTEXT_FORBIDDEN] 未登录");
        }
        return user;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyList(Map<String, Object> def) {
        List<Map<String, Object>> out = new ArrayList<>();
        Object props = def.get("properties");
        if (props instanceof List<?> list) {
            for (Object o : list) if (o instanceof Map<?, ?> m) out.add((Map<String, Object>) m);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> relationList(Map<String, Object> def) {
        List<Map<String, Object>> out = new ArrayList<>();
        Object rels = def.get("relations");
        if (rels instanceof List<?> list) {
            for (Object o : list) if (o instanceof Map<?, ?> m) out.add((Map<String, Object>) m);
        }
        return out;
    }

    private int relevance(Map<String, Object> p, Map<String, Object> raw, String focus) {
        int score = Boolean.TRUE.equals(p.get("required")) ? 10 : 0;
        String name = String.valueOf(p.get("name")).toLowerCase();
        Object val = raw.get(p.get("name"));
        if (!focus.isBlank()) {
            if (name.contains(focus)) score += 40;
            if (val != null && String.valueOf(val).toLowerCase().contains(focus)) score += 30;
        }
        return score;
    }

    private Long asLong(Object o) {
        if (o instanceof Number n) return n.longValue();
        if (o == null) return null;
        try { return Long.valueOf(String.valueOf(o)); } catch (Exception e) { return null; }
    }

    private String checksum(Map<String, Object> semantic) {
        try {
            String json = objectMapper.writeValueAsString(semantic);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(json.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}