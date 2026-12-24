package org.flowengine.workai.application.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Knowledge;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeChunk;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeDoc;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeHit;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/**
 * 知识检索：支持混合/向量/全文三种模式、元数据过滤、轻量重排、去重与文档多样性控制。
 * 单次检索最多扫描每库 3000 个分块，结果统一归一化到 0~1 相关度后取 TopN。
 */
@Service
public class AiKnowledgeRetriever {

    private static final int MAX_CHUNKS_PER_KB = 3000;
    private static final int MAX_FINAL_HITS = 8;
    private static final int MAX_PER_DOC = 4;

    private final AiContentRepository contentRepo;
    private final AiModelAgentRepository modelRepo;
    private final AiLlmGateway gateway;

    public AiKnowledgeRetriever(AiContentRepository contentRepo, AiModelAgentRepository modelRepo,
                                AiLlmGateway gateway) {
        this.contentRepo = contentRepo;
        this.modelRepo = modelRepo;
        this.gateway = gateway;
    }

    public List<KnowledgeHit> retrieve(String tenantId, List<Long> kbIds, String query, int defaultTopK) {
        return retrieve(tenantId, kbIds, query, defaultTopK, false, null, null, null, true, null, false);
    }

    /** 对话/工作流检索：按知识库可见范围（角色/部门/员工）过滤，管理员不受限 */
    public List<KnowledgeHit> retrieveForUser(AiContext user, List<Long> kbIds, String query, int defaultTopK) {
        return retrieveForUser(user, kbIds, query, defaultTopK, null, true, null, false);
    }

    /**
     * 工作流知识节点检索：支持检索模式、元数据过滤与轻量重排。
     * metadataFilters 支持条件数组或字段键值对象；matchAll 为 true 时全部条件 AND，否则 OR。
     */
    public List<KnowledgeHit> retrieveForUser(AiContext user, List<Long> kbIds, String query, int defaultTopK,
                                              Object metadataFilters, boolean matchAll, String searchMode,
                                              boolean rerank) {
        AiContext viewer = user == null ? AiContext.system("000000", null, null) : user;
        Set<Long> roles = viewer.userId() == null ? Set.of()
                : AiRules.toLongSet(modelRepo.listRoleIds(viewer.userId()));
        return retrieve(viewer.tenantId(), kbIds, query, defaultTopK, true, viewer, roles,
                metadataFilters, matchAll, searchMode, rerank);
    }

    private List<KnowledgeHit> retrieve(String tenantId, List<Long> kbIds, String query, int defaultTopK,
                                        boolean enforceScope, AiContext viewer, Set<Long> roles,
                                        Object metadataFilters, boolean matchAll, String searchMode, boolean rerank) {
        if (kbIds == null || kbIds.isEmpty() || query == null || query.isBlank()) {
            return List.of();
        }
        int topK = Math.max(1, Math.min(defaultTopK <= 0 ? 4 : defaultTopK, 10));
        String mode = normalizeMode(searchMode);
        List<KnowledgeHit> all = new ArrayList<>();
        for (Long kbId : kbIds) {
            Knowledge kb = contentRepo.findKnowledge(tenantId, kbId);
            if (kb == null || (enforceScope && !visible(kb, viewer, roles))) {
                continue;
            }
            List<KnowledgeChunk> chunks = contentRepo.listChunks(tenantId, kbId, MAX_CHUNKS_PER_KB);
            if (chunks.isEmpty()) {
                continue;
            }
            List<Float> queryVec = "fulltext".equals(mode) ? null : queryVector(tenantId, kb, query);
            Map<Long, KnowledgeDoc> docById = new HashMap<>();
            for (KnowledgeDoc d : contentRepo.listDocs(tenantId, kbId)) {
                docById.put(d.id(), d);
            }
            List<KnowledgeHit> hits = new ArrayList<>();
            for (KnowledgeChunk c : chunks) {
                KnowledgeDoc doc = docById.get(c.docId());
                if (doc == null || !metadataMatches(doc, metadataFilters, matchAll)) {
                    continue;
                }
                double vecScore = -1d;
                if (queryVec != null) {
                    List<Float> vec = parseFloats(c.embedding());
                    if (!vec.isEmpty()) {
                        vecScore = AiRules.cosine(queryVec, vec);
                    }
                }
                double kwRaw = AiRules.keywordScore(query, c.content())
                        + AiRules.keywordScore(query, doc.name()) * 0.6
                        + (doc.fileName() == null ? 0 : AiRules.keywordScore(query, doc.fileName()) * 0.3);
                double kwNorm = keywordNorm(kwRaw);
                double score;
                if ("fulltext".equals(mode)) {
                    score = kwRaw > 0 ? kwNorm : 0;
                } else if ("vector".equals(mode)) {
                    score = vecScore > 0 ? vecScore : 0;
                } else {
                    score = vecScore >= 0 ? 0.75 * Math.max(0, vecScore) + 0.25 * kwNorm
                            : (kwRaw > 0 ? kwNorm : 0);
                }
                if (rerank && score > 0) {
                    score = rerankScore(score, kwNorm, query, c.content(), doc.name());
                }
                if (score > 0) {
                    hits.add(new KnowledgeHit(c.docId(), doc.name(), c.id(), c.content(), score));
                }
            }
            hits.sort(Comparator.comparingDouble(KnowledgeHit::score).reversed());
            List<KnowledgeHit> unique = dedupHits(hits);
            int k = Math.min(kb.topK() <= 0 ? topK : kb.topK(), unique.size());
            all.addAll(unique.subList(0, k));
        }
        all.sort(Comparator.comparingDouble(KnowledgeHit::score).reversed());
        return selectDiverse(dedupHits(all), MAX_FINAL_HITS);
    }

    private static String normalizeMode(String mode) {
        String m = mode == null ? "" : mode.trim().toLowerCase(Locale.ROOT);
        if ("vector".equals(m) || "fulltext".equals(m)) {
            return m;
        }
        return "hybrid";
    }

    private static double keywordNorm(double raw) {
        if (raw <= 0) {
            return 0;
        }
        return 1.0 - Math.exp(-raw / 8.0);
    }

    private static double rerankScore(double base, double kwNorm, String query, String content, String docName) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        double phrase = 0;
        if (q.length() >= 2) {
            if (content != null && content.toLowerCase(Locale.ROOT).contains(q)) {
                phrase = 1;
            } else if (docName != null && docName.toLowerCase(Locale.ROOT).contains(q)) {
                phrase = 0.6;
            }
        }
        return Math.min(1.0, base * 0.72 + kwNorm * 0.18 + phrase * 0.10);
    }

    private static List<KnowledgeHit> dedupHits(List<KnowledgeHit> hits) {
        Map<String, KnowledgeHit> unique = new LinkedHashMap<>();
        for (KnowledgeHit h : hits) {
            String normalized = h.content() == null ? ""
                    : h.content().replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
            String key = h.docId() + "|" + AiRules.digest(normalized);
            KnowledgeHit old = unique.get(key);
            if (old == null || h.score() > old.score()) {
                unique.put(key, h);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static List<KnowledgeHit> selectDiverse(List<KnowledgeHit> hits, int max) {
        if (hits.size() <= max) {
            return hits;
        }
        Set<Long> docs = new HashSet<>();
        for (KnowledgeHit h : hits) {
            docs.add(h.docId());
        }
        boolean multiDoc = docs.size() > 1;
        Map<Long, Integer> used = new HashMap<>();
        List<KnowledgeHit> out = new ArrayList<>();
        for (KnowledgeHit h : hits) {
            int count = used.getOrDefault(h.docId(), 0);
            if (!multiDoc || count < MAX_PER_DOC) {
                out.add(h);
                used.put(h.docId(), count + 1);
            }
            if (out.size() >= max) {
                break;
            }
        }
        return out;
    }

    /** 按上下文窗口扩展命中片段所在文档的相邻分块，便于工作流把完整上下文交给模型。 */
    public List<String> expandContexts(String tenantId, List<Long> kbIds, List<KnowledgeHit> hits, int window) {
        List<String> out = new ArrayList<>();
        if (hits == null || hits.isEmpty()) {
            return out;
        }
        int w = Math.max(0, Math.min(3, window));
        if (w == 0 || kbIds == null || kbIds.isEmpty()) {
            for (KnowledgeHit h : hits) {
                out.add(h.content() == null ? "" : h.content());
            }
            return out;
        }
        Map<Long, KnowledgeChunk> chunkById = new HashMap<>();
        Map<Long, List<KnowledgeChunk>> byDoc = new HashMap<>();
        for (Long kbId : kbIds) {
            for (KnowledgeChunk c : contentRepo.listChunks(tenantId, kbId, MAX_CHUNKS_PER_KB)) {
                chunkById.put(c.id(), c);
                byDoc.computeIfAbsent(c.docId(), key -> new ArrayList<>()).add(c);
            }
        }
        for (List<KnowledgeChunk> list : byDoc.values()) {
            list.sort(Comparator.comparingInt(KnowledgeChunk::seq));
        }
        for (KnowledgeHit h : hits) {
            KnowledgeChunk center = h.chunkId() == null ? null : chunkById.get(h.chunkId());
            if (center == null) {
                out.add(h.content() == null ? "" : h.content());
                continue;
            }
            List<KnowledgeChunk> docChunks = byDoc.getOrDefault(center.docId(), List.of());
            int idx = -1;
            for (int i = 0; i < docChunks.size(); i++) {
                if (center.id().equals(docChunks.get(i).id())) {
                    idx = i;
                    break;
                }
            }
            if (idx < 0) {
                out.add(h.content() == null ? "" : h.content());
                continue;
            }
            StringBuilder sb = new StringBuilder();
            int from = Math.max(0, idx - w);
            int to = Math.min(docChunks.size() - 1, idx + w);
            for (int i = from; i <= to; i++) {
                String content = docChunks.get(i).content();
                if (content != null && !content.isBlank()) {
                    sb.append(content).append("\n");
                }
            }
            out.add(AiRules.truncate(sb.toString().trim(), 8000));
        }
        return out;
    }

    // ==================== 元数据过滤 ====================

    private static boolean metadataMatches(KnowledgeDoc doc, Object raw, boolean matchAll) {
        List<Map<String, Object>> conds = conditions(raw);
        if (conds.isEmpty()) {
            return true;
        }
        for (Map<String, Object> cond : conds) {
            boolean ok = conditionMatches(doc, cond);
            if (matchAll && !ok) {
                return false;
            }
            if (!matchAll && ok) {
                return true;
            }
        }
        return matchAll;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> conditions(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        Object value = raw;
        if (value instanceof String text) {
            String s = text.trim();
            if (s.isEmpty()) {
                return out;
            }
            try {
                value = AiRulesJson.MAPPER.readValue(s, Object.class);
            } catch (Exception e) {
                return out;
            }
        }
        if (value instanceof Map<?, ?> map) {
            if (map.containsKey("field")) {
                out.add(toStringMap(map));
                return out;
            }
            for (Map.Entry<?, ?> e : map.entrySet()) {
                Map<String, Object> cond = new LinkedHashMap<>();
                cond.put("field", String.valueOf(e.getKey()));
                cond.put("op", "eq");
                cond.put("value", e.getValue());
                out.add(cond);
            }
            return out;
        }
        if (value instanceof Collection<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    out.add(toStringMap(m));
                }
            }
        }
        return out;
    }

    private static Map<String, Object> toStringMap(Map<?, ?> map) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            out.put(String.valueOf(e.getKey()), e.getValue());
        }
        return out;
    }

    private static boolean conditionMatches(KnowledgeDoc doc, Map<String, Object> cond) {
        String field = text(cond.get("field"));
        if (!supportedField(field)) {
            return false;
        }
        String actual = fieldValue(doc, field);
        String op = text(cond.get("op"));
        if (op.isEmpty()) {
            op = "eq";
        }
        Object expectedRaw = cond.containsKey("value") ? cond.get("value") : cond.get("values");
        String expected = expectedRaw == null ? "" : String.valueOf(expectedRaw).trim();
        String a = actual == null ? "" : actual.trim();
        String al = a.toLowerCase(Locale.ROOT);
        String el = expected.toLowerCase(Locale.ROOT);
        return switch (op.toLowerCase(Locale.ROOT)) {
            case "eq" -> al.equals(el);
            case "ne" -> !al.equals(el);
            case "contains" -> al.contains(el);
            case "not_contains" -> !al.contains(el);
            case "starts_with" -> al.startsWith(el);
            case "ends_with" -> al.endsWith(el);
            case "empty" -> a.isEmpty();
            case "not_empty" -> !a.isEmpty();
            case "in" -> inValues(expectedRaw, al);
            case "not_in" -> !inValues(expectedRaw, al);
            case "regex" -> {
                if (expected.isEmpty()) {
                    yield false;
                }
                try {
                    yield Pattern.compile(expected, Pattern.CASE_INSENSITIVE).matcher(a).find();
                } catch (Exception e) {
                    yield false;
                }
            }
            default -> al.equals(el);
        };
    }

    private static boolean inValues(Object expectedRaw, String actualLower) {
        if (expectedRaw instanceof Collection<?> list) {
            for (Object item : list) {
                if (item != null && String.valueOf(item).trim().toLowerCase(Locale.ROOT).equals(actualLower)) {
                    return true;
                }
            }
            return false;
        }
        for (String item : String.valueOf(expectedRaw == null ? "" : expectedRaw).split(",")) {
            if (item.trim().toLowerCase(Locale.ROOT).equals(actualLower)) {
                return true;
            }
        }
        return false;
    }

    private static boolean supportedField(String field) {
        return switch (field == null ? "" : field.trim().toLowerCase(Locale.ROOT)) {
            case "name", "docname", "title", "filename", "file_name", "sourcetype", "source_type", "source",
                    "ext", "extension", "docid", "doc_id", "id" -> true;
            default -> false;
        };
    }

    private static String fieldValue(KnowledgeDoc doc, String field) {
        String f = field == null ? "" : field.trim().toLowerCase(Locale.ROOT);
        return switch (f) {
            case "name", "docname", "title" -> doc.name();
            case "filename", "file_name" -> doc.fileName();
            case "sourcetype", "source_type", "source" -> doc.sourceType();
            case "ext", "extension" -> extension(doc.fileName());
            case "docid", "doc_id", "id" -> doc.id() == null ? null : String.valueOf(doc.id());
            default -> null;
        };
    }

    private static String extension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String text(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static boolean visible(Knowledge kb, AiContext viewer, Set<Long> roles) {
        String scope = kb.scopeType() == null || kb.scopeType().isBlank() ? "ALL" : kb.scopeType().toUpperCase();
        if ("ALL".equals(scope) || (viewer != null && viewer.admin())) {
            return true;
        }
        List<String> ids = kb.scopeIds() == null ? List.of() : AiJson.strList(kb.scopeIds());
        if (ids.isEmpty() || viewer == null || viewer.userId() == null) {
            return false;
        }
        return switch (scope) {
            case "ROLE" -> ids.stream().map(org.flowengine.workai.domain.service.AiIds::parseLong)
                    .anyMatch(v -> v != null && roles != null && roles.contains(v));
            case "DEPT" -> viewer.deptId() != null && ids.contains(String.valueOf(viewer.deptId()));
            case "USER" -> ids.contains(String.valueOf(viewer.userId()));
            default -> false;
        };
    }

    /** 文档入库后如配置了向量模型，按批（16 条）向量化并回写 embedding；失败静默降级为关键词检索。 */
    public void embedIfConfigured(String tenantId, Knowledge kb, List<KnowledgeChunk> chunks) {
        if (kb == null || kb.embeddingModelId() == null || chunks == null || chunks.isEmpty()) {
            return;
        }
        ModelConnection conn = modelRepo.findConnection(tenantId, kb.embeddingModelId());
        if (conn == null) {
            return;
        }
        int batch = 16;
        for (int i = 0; i < chunks.size(); i += batch) {
            List<KnowledgeChunk> part = chunks.subList(i, Math.min(chunks.size(), i + batch));
            try {
                List<List<Float>> vectors = gateway.embed(conn, part.stream().map(KnowledgeChunk::content).toList());
                if (vectors.size() != part.size()) {
                    return;
                }
                List<KnowledgeChunk> updated = new ArrayList<>(part.size());
                for (int j = 0; j < part.size(); j++) {
                    KnowledgeChunk c = part.get(j);
                    updated.add(new KnowledgeChunk(c.id(), c.kbId(), c.docId(), c.seq(), c.content(), c.tokenCount(),
                            AiRulesJson.toJson(vectors.get(j))));
                }
                contentRepo.updateChunkEmbeddings(tenantId, updated);
            } catch (Exception e) {
                return;
            }
        }
    }

    private List<Float> queryVector(String tenantId, Knowledge kb, String query) {
        if (kb.embeddingModelId() == null) {
            return null;
        }
        ModelConnection conn = modelRepo.findConnection(tenantId, kb.embeddingModelId());
        if (conn == null) {
            return null;
        }
        try {
            List<List<Float>> vectors = gateway.embed(conn, List.of(query));
            return vectors.isEmpty() || vectors.get(0).isEmpty() ? null : vectors.get(0);
        } catch (Exception e) {
            return null;
        }
    }

    static List<Float> parseFloats(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return AiRulesJson.parseFloats(json);
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 仅服务向量 JSON 序列化/解析，避免污染 AiJson 的 Map/List 宽松口径。 */
    static final class AiRulesJson {
        private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER =
                new com.fasterxml.jackson.databind.ObjectMapper();

        private AiRulesJson() {
        }

        static String toJson(Object v) {
            try {
                return MAPPER.writeValueAsString(v);
            } catch (Exception e) {
                return "[]";
            }
        }

        static List<Float> parseFloats(String json) throws Exception {
            return MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, Float.class));
        }
    }
}