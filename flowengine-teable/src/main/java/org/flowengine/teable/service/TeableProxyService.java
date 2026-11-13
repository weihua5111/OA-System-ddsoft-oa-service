package org.flowengine.teable.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.teable.client.TeableApiClient;
import org.flowengine.teable.config.TeableProperties;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Teable 多维表格代理服务。
 *
 * 20261113-chenweihua：数据归 Teable 所有，本服务只做编排——
 * ① base/table 元数据短缓存（Caffeine，TTL 可配）：列表高频读、Teable 侧改动低频，
 *    写操作后主动失效对应键，避免脏读；
 * ② record 查询参数白名单透传（filter/sort/projection/skip/take/viewId/search），
 *    分页与过滤下推 Teable，不在 OA 侧全量拉取再裁剪（高性能）；
 * ③ 所有转发经 TeableApiClient 单一出口，凭据只存服务端。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TeableProxyService {

    private final TeableApiClient client;
    private final TeableProperties properties;

    private Cache<String, JsonNode> metadataCache;

    @PostConstruct
    void initCache() {
        metadataCache = Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(Duration.ofSeconds(properties.getMetadataCacheTtlSeconds()))
                .build();
    }

    // ── 集成状态 ──────────────────────────────────────────────────────

    /** 集成健康：enabled + apiKey 配置 + Teable 可达（/api/health 或 base 列表探针） */
    public Map<String, Object> status() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", properties.isEnabled());
        result.put("configured", properties.getApiKey() != null && !properties.getApiKey().isBlank());
        result.put("apiUrl", properties.getApiUrl());
        if (properties.isEnabled() && properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
            try {
                client.get("/api/base/access/all", null);
                result.put("reachable", true);
            } catch (Exception e) {
                result.put("reachable", false);
                result.put("error", e.getMessage());
            }
        } else {
            result.put("reachable", false);
        }
        return result;
    }

    // ── Space（创建 base 需 spaceId） ─────────────────────────────────

    public JsonNode listSpaces() {
        return metadataCache.get("spaces", k -> client.get("/api/space", null));
    }

    // ── Base ─────────────────────────────────────────────────────────

    public JsonNode listBases() {
        return metadataCache.get("bases", k -> client.get("/api/base/access/all", null));
    }

    public JsonNode getBase(String baseId) {
        return client.get("/api/base/" + baseId, null);
    }

    public JsonNode createBase(Object body) {
        JsonNode created = client.post("/api/base", body);
        metadataCache.invalidate("bases");
        return created;
    }

    public JsonNode updateBase(String baseId, Object body) {
        // Teable open-api base 更新为 PATCH（非 PUT）
        JsonNode updated = client.patch("/api/base/" + baseId, body);
        metadataCache.invalidate("bases");
        metadataCache.invalidate("base:" + baseId);
        return updated;
    }

    public JsonNode deleteBase(String baseId) {
        JsonNode deleted = client.delete("/api/base/" + baseId, null);
        metadataCache.invalidate("bases");
        metadataCache.invalidate("base:" + baseId);
        metadataCache.invalidate("tables:" + baseId);
        return deleted;
    }

    // ── Table ────────────────────────────────────────────────────────

    public JsonNode listTables(String baseId) {
        return metadataCache.get("tables:" + baseId,
                k -> client.get("/api/base/" + baseId + "/table", null));
    }

    public JsonNode getTable(String baseId, String tableId) {
        return client.get("/api/base/" + baseId + "/table/" + tableId, null);
    }

    public JsonNode createTable(String baseId, Object body) {
        JsonNode created = client.post("/api/base/" + baseId + "/table", body);
        metadataCache.invalidate("tables:" + baseId);
        return created;
    }

    /**
     * 更新表：Teable open-api 无通用 PUT /:tableId，按字段分子端点
     * （PUT /:tableId/name、/:tableId/description）。body 含 name/description，逐项转发。
     */
    public JsonNode updateTable(String baseId, String tableId, Map<String, Object> body) {
        JsonNode last = null;
        if (body.containsKey("name")) {
            last = client.put("/api/base/" + baseId + "/table/" + tableId + "/name",
                    Map.of("name", body.get("name")));
        }
        if (body.containsKey("description")) {
            last = client.put("/api/base/" + baseId + "/table/" + tableId + "/description",
                    Map.of("description", body.get("description")));
        }
        metadataCache.invalidate("tables:" + baseId);
        return last;
    }

    public JsonNode deleteTable(String baseId, String tableId) {
        JsonNode deleted = client.delete("/api/base/" + baseId + "/table/" + tableId, null);
        metadataCache.invalidate("tables:" + baseId);
        return deleted;
    }

    public JsonNode duplicateTable(String baseId, String tableId, Object body) {
        JsonNode duplicated = client.post("/api/base/" + baseId + "/table/" + tableId + "/duplicate", body);
        metadataCache.invalidate("tables:" + baseId);
        return duplicated;
    }

    // ── Field ────────────────────────────────────────────────────────

    public JsonNode listFields(String tableId) {
        return metadataCache.get("fields:" + tableId,
                k -> client.get("/api/table/" + tableId + "/field", null));
    }

    public JsonNode createField(String tableId, Object body) {
        JsonNode created = client.post("/api/table/" + tableId + "/field", body);
        metadataCache.invalidate("fields:" + tableId);
        return created;
    }

    public JsonNode updateField(String tableId, String fieldId, Object body) {
        JsonNode updated = client.patch("/api/table/" + tableId + "/field/" + fieldId, body);
        metadataCache.invalidate("fields:" + tableId);
        return updated;
    }

    public JsonNode deleteField(String tableId, String fieldId) {
        JsonNode deleted = client.delete("/api/table/" + tableId + "/field/" + fieldId, null);
        metadataCache.invalidate("fields:" + tableId);
        return deleted;
    }

    // ── Record ───────────────────────────────────────────────────────

    /**
     * 记录分页查询：参数白名单下推 Teable（take 默认 100 上限 1000）。
     * filter={conjunction,filterSet[]}、orderBy=[{fieldId,order}] 为 JSON 字符串；
     * fieldKeyType=name|id|dbFieldName（默认 name）；cursor 游标分页可选。
     */
    public JsonNode listRecords(String tableId, Map<String, String> query) {
        Map<String, Object> params = new LinkedHashMap<>();
        for (String key : new String[]{"viewId", "filter", "orderBy", "projection", "search",
                "skip", "take", "cursor", "fieldKeyType", "groupBy"}) {
            String value = query.get(key);
            if (value != null && !value.isBlank()) {
                params.put(key, value);
            }
        }
        return client.get("/api/table/" + tableId + "/record", params);
    }

    public JsonNode getRecord(String tableId, String recordId) {
        return client.get("/api/table/" + tableId + "/record/" + recordId, null);
    }

    public JsonNode createRecord(String tableId, Object body) {
        return client.post("/api/table/" + tableId + "/record", body);
    }

    public JsonNode updateRecord(String tableId, String recordId, Object body) {
        return client.patch("/api/table/" + tableId + "/record/" + recordId, body);
    }

    /** 批量更新：body 为 {records: [{id, fields}...]}（Teable PATCH 批量约定） */
    public JsonNode batchUpdateRecords(String tableId, Object body) {
        return client.patch("/api/table/" + tableId + "/record", body);
    }

    public JsonNode deleteRecord(String tableId, String recordId) {
        return client.delete("/api/table/" + tableId + "/record/" + recordId, null);
    }

    /** 批量删除：recordIds 逗号分隔（Teable DELETE 批量约定） */
    public JsonNode batchDeleteRecords(String tableId, String recordIds) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("recordIds", recordIds);
        return client.delete("/api/table/" + tableId + "/record", params);
    }

    // ── View ─────────────────────────────────────────────────────────

    public JsonNode listViews(String tableId) {
        return metadataCache.get("views:" + tableId,
                k -> client.get("/api/table/" + tableId + "/view", null));
    }

    public JsonNode createView(String tableId, Object body) {
        JsonNode created = client.post("/api/table/" + tableId + "/view", body);
        metadataCache.invalidate("views:" + tableId);
        return created;
    }

    public JsonNode deleteView(String tableId, String viewId) {
        JsonNode deleted = client.delete("/api/table/" + tableId + "/view/" + viewId, null);
        metadataCache.invalidate("views:" + tableId);
        return deleted;
    }

    // ── Share（分享链接：shareId 即能力凭证，不含 OA 凭据） ─────────────

    public JsonNode enableShare(String tableId, String viewId, Object body) {
        JsonNode shared = client.post("/api/table/" + tableId + "/view/" + viewId + "/enable-share", body);
        metadataCache.invalidate("views:" + tableId);
        return shared;
    }

    public JsonNode disableShare(String tableId, String viewId) {
        JsonNode disabled = client.post("/api/table/" + tableId + "/view/" + viewId + "/disable-share", null);
        metadataCache.invalidate("views:" + tableId);
        return disabled;
    }

    public JsonNode refreshShareId(String tableId, String viewId) {
        JsonNode refreshed = client.post("/api/table/" + tableId + "/view/" + viewId + "/refresh-share-id", null);
        metadataCache.invalidate("views:" + tableId);
        return refreshed;
    }

    public JsonNode updateShareMeta(String tableId, String viewId, Object body) {
        JsonNode updated = client.put("/api/table/" + tableId + "/view/" + viewId + "/share-meta", body);
        metadataCache.invalidate("views:" + tableId);
        return updated;
    }
}