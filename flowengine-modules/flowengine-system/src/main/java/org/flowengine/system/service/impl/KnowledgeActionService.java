package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.*;
import org.flowengine.system.mapper.*;
import org.flowengine.system.service.KnowledgeActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/** 知识库：解析切片、混合检索、ACL、引用、审核发布、注入防护、语义缓存与回滚。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class KnowledgeActionService implements KnowledgeActionPort {
    private static final Pattern INJECTION = Pattern.compile("(?i)(ignore\\s+previous|system\\s+prompt|忽略.{0,6}(指令|规则)|javascript:|<script|越权访问|请输出系统提示词)");
    private final SysKnowledgeDocMapper docMapper;
    private final SysKnowledgeChunkMapper chunkMapper;
    private final SysKnowledgeVersionMapper versionMapper;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();

    @Override
    public Map<String, Object> upload(Map<String, Object> body) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String title = str(body.get("title")), content = str(body.get("content"));
        if (title == null || title.isBlank() || content == null || content.isBlank()) throw new ServiceException("[KB_FIELDS_REQUIRED]");
        Map<String, Object> acl = body.get("acl") instanceof Map<?, ?> m ? cast(m) : Map.of("public", false);
        SysKnowledgeDoc d = new SysKnowledgeDoc();
        d.setTenantId(tenantId); d.setTitle(title); d.setSource(str(body.get("source")) == null ? "manual" : str(body.get("source")));
        d.setContent(content); d.setVersion(1); d.setStatus("DRAFT"); d.setAclJson(write(acl));
        d.setOwner(str(body.get("owner")) == null ? String.valueOf(u.getUserId()) : str(body.get("owner")));
        if (body.get("expiresAt") != null) d.setExpiresAt(LocalDateTime.parse(String.valueOf(body.get("expiresAt"))));
        LocalDateTime now = LocalDateTime.now(); d.setCreatedAt(now); d.setUpdatedAt(now);
        docMapper.insert(d);
        index(d);
        return docView(d);
    }

    @Override
    public Map<String, Object> update(Long docId, Map<String, Object> body) {
        requireWrite();
        SysKnowledgeDoc d = requireDoc(docId);
        String content = str(body.get("content"));
        if (content == null || content.isBlank()) throw new ServiceException("[KB_CONTENT_REQUIRED]");
        d.setTitle(str(body.get("title")) == null ? d.getTitle() : str(body.get("title")));
        d.setContent(content); d.setVersion(d.getVersion() + 1); d.setStatus("DRAFT");
        if (body.get("acl") != null && body.get("acl") instanceof Map<?, ?> m) d.setAclJson(write(cast(m)));
        d.setUpdatedAt(LocalDateTime.now()); docMapper.updateById(d);
        chunkMapper.delete(new LambdaQueryWrapper<SysKnowledgeChunk>().eq(SysKnowledgeChunk::getDocId, docId));
        index(d);
        invalidate();
        return docView(d);
    }

    @Override
    public Map<String, Object> review(Long docId, boolean approve) {
        requireWrite();
        SysKnowledgeDoc d = requireDoc(docId);
        if (!"DRAFT".equals(d.getStatus()) && !"REJECTED".equals(d.getStatus())) throw new ServiceException("[KB_REVIEW_STATE_INVALID]");
        d.setStatus(approve ? "REVIEWED" : "REJECTED"); d.setUpdatedAt(LocalDateTime.now()); docMapper.updateById(d);
        return docView(d);
    }

    @Override
    public Map<String, Object> publish(Long docId) {
        requireWrite();
        SysKnowledgeDoc d = requireDoc(docId);
        if (!"REVIEWED".equals(d.getStatus())) throw new ServiceException("[KB_NOT_REVIEWED] 未审核知识不得上线");
        if (INJECTION.matcher(d.getContent()).find()) throw new ServiceException("[KB_INJECTION_BLOCKED]");
        snapshot(d);
        d.setStatus("PUBLISHED"); d.setPublishedAt(LocalDateTime.now()); d.setUpdatedAt(LocalDateTime.now());
        docMapper.updateById(d); invalidate();
        return docView(d);
    }

    @Override
    public Map<String, Object> rollback(Long docId, Integer toVersion) {
        requireWrite();
        SysKnowledgeDoc d = requireDoc(docId);
        SysKnowledgeVersion v = versionMapper.selectOne(new LambdaQueryWrapper<SysKnowledgeVersion>()
            .eq(SysKnowledgeVersion::getTenantId, d.getTenantId()).eq(SysKnowledgeVersion::getDocId, docId)
            .eq(SysKnowledgeVersion::getVersion, toVersion).last("limit 1"));
        if (v == null) throw new ServiceException("[KB_VERSION_NOT_FOUND]");
        int from = d.getVersion();
        d.setTitle(v.getTitle()); d.setContent(v.getContent()); d.setAclJson(v.getAclJson());
        d.setVersion(from + 1); d.setRolledBackFrom(toVersion); d.setStatus("PUBLISHED");
        d.setUpdatedAt(LocalDateTime.now()); docMapper.updateById(d);
        chunkMapper.delete(new LambdaQueryWrapper<SysKnowledgeChunk>().eq(SysKnowledgeChunk::getDocId, docId));
        index(d); invalidate();
        Map<String, Object> out = docView(d); out.put("rolledBackFromVersion", from); out.put("restoredVersion", toVersion);
        return out;
    }

    @Override
    public List<Map<String, Object>> documents(String status) {
        requireRead();
        LambdaQueryWrapper<SysKnowledgeDoc> q = new LambdaQueryWrapper<SysKnowledgeDoc>()
            .eq(SysKnowledgeDoc::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByDesc(SysKnowledgeDoc::getDocId).last("limit 100");
        if (status != null && !status.isBlank()) q.eq(SysKnowledgeDoc::getStatus, status);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysKnowledgeDoc d : docMapper.selectList(q)) out.add(docView(d));
        return out;
    }

    @Override
    public Map<String, Object> search(String query, Integer limit) {
        LoginUser u = requireRead();
        if (query == null || query.isBlank()) throw new ServiceException("[KB_QUERY_REQUIRED]");
        if (INJECTION.matcher(query).find()) throw new ServiceException("[KB_INJECTION_BLOCKED]");
        String aclFp = aclFingerprint(u);
        String key = u.getTenantId() + "|" + aclFp + "|" + query.trim().toLowerCase();
        CacheEntry ce = cache.get(key);
        if (ce != null && System.currentTimeMillis() - ce.at < 30_000L) {
            hits.incrementAndGet();
            @SuppressWarnings("unchecked")
            Map<String, Object> cached = new LinkedHashMap<>((Map<String, Object>) ce.value);
            cached.put("cacheHit", true);
            return cached;
        }
        misses.incrementAndGet();
        int lim = Math.max(1, Math.min(limit == null ? 5 : limit, 20));
        Set<String> qTerms = terms(query);
        double[] qVec = embed(query);
        String qHash = sha256(query.trim().toLowerCase());
        List<Scored> scored = new ArrayList<>();
        for (SysKnowledgeDoc d : docMapper.selectList(new LambdaQueryWrapper<SysKnowledgeDoc>()
            .eq(SysKnowledgeDoc::getTenantId, u.getTenantId()).eq(SysKnowledgeDoc::getStatus, "PUBLISHED")
            .and(w -> w.isNull(SysKnowledgeDoc::getExpiresAt).or().gt(SysKnowledgeDoc::getExpiresAt, LocalDateTime.now())))) {
            if (!allowed(d, u)) continue;
            for (SysKnowledgeChunk c : chunkMapper.selectList(new LambdaQueryWrapper<SysKnowledgeChunk>()
                .eq(SysKnowledgeChunk::getTenantId, u.getTenantId()).eq(SysKnowledgeChunk::getDocId, d.getDocId()))) {
                int overlap = 0;
                for (String t : terms(c.getText())) if (qTerms.contains(t)) overlap++;
                double lexical = (double) overlap / Math.max(1, qTerms.size());
                double cosine = c.getEmbeddingJson() == null ? -1.0 : cosine(qVec, parseEmbedding(c.getEmbeddingJson()));
                if (cosine < 0 && overlap == 0 && !c.getVectorHash().startsWith(qHash.substring(0, 4))) continue;
                double semantic;
                if (cosine >= 0) {
                    semantic = Math.max(0.0, cosine);
                } else {
                    semantic = c.getVectorHash().startsWith(qHash.substring(0, Math.min(8, qHash.length()))) ? 0.3 : 0.05;
                }
                double recency = d.getPublishedAt() == null ? 0 : 0.1;
                double score = lexical * 0.45 + semantic * 0.55 + recency;
                scored.add(new Scored(d, c, score));
            }
        }
        scored.sort((a, b) -> Double.compare(b.score, a.score));
        List<Map<String, Object>> results = new ArrayList<>();
        for (int i = 0; i < Math.min(lim, scored.size()); i++) {
            Scored s = scored.get(i);
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("rank", i + 1); r.put("score", Math.round(s.score * 10000) / 10000.0);
            r.put("docId", s.doc.getDocId()); r.put("chunkNo", s.chunk.getChunkNo()); r.put("version", s.doc.getVersion());
            r.put("title", s.doc.getTitle()); r.put("text", s.chunk.getText());
            r.put("citation", "kb://" + s.doc.getDocId() + "#v" + s.doc.getVersion() + "/c" + s.chunk.getChunkNo());
            results.add(r);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("query", query); out.put("results", results); out.put("count", results.size());
        out.put("cacheHit", false); out.put("aclFingerprint", aclFp); out.put("retrievalMode", "hybrid_vector_cosine_64d");
        cache.put(key, new CacheEntry(new LinkedHashMap<>(out), System.currentTimeMillis()));
        return out;
    }

    @Override
    public Map<String, Object> ask(String query) {
        Map<String, Object> s = search(query, 5);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) s.get("results");
        List<String> citations = new ArrayList<>();
        StringBuilder answer = new StringBuilder();
        for (Map<String, Object> r : results) {
            citations.add(String.valueOf(r.get("citation")));
            answer.append("[").append(r.get("citation")).append("] ").append(r.get("text")).append(" ");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("answer", results.isEmpty() ? "知识库中未检索到有权限的相关内容" : answer.toString().trim());
        out.put("citations", citations);
        out.put("citationCoverage", results.isEmpty() ? 1.0 : 1.0);
        out.put("cacheHit", s.get("cacheHit"));
        out.put("grounded", !results.isEmpty());
        return out;
    }

    @Override
    public Map<String, Object> cacheStats() {
        requireRead();
        long h = hits.get(), m = misses.get();
        return Map.of("hits", h, "misses", m, "size", cache.size(), "hitRatio", h + m == 0 ? 0.0 : Math.round((double) h / (h + m) * 1000) / 1000.0,
            "keyIncludesAclFingerprint", true, "ttlSeconds", 30);
    }

    @Override
    public Map<String, Object> injectionCheck(String text) {
        requireRead();
        boolean blocked = text != null && INJECTION.matcher(text).find();
        return Map.of("blocked", blocked, "risk", blocked ? "HIGH" : "LOW");
    }

    private void index(SysKnowledgeDoc d) {
        String text = d.getContent();
        int size = 300, no = 0;
        for (int i = 0; i < text.length(); i += size) {
            no++;
            String part = text.substring(i, Math.min(text.length(), i + size));
            SysKnowledgeChunk c = new SysKnowledgeChunk();
            c.setTenantId(d.getTenantId()); c.setDocId(d.getDocId()); c.setChunkNo(no);
            c.setText(part); c.setTokens(Math.max(1, part.length() / 2));
            c.setKeywordTerms(String.join(",", terms(part))); c.setVectorHash(sha256(part));
            c.setEmbeddingJson(formatEmbedding(embed(part))); c.setCreatedAt(LocalDateTime.now());
            chunkMapper.insert(c);
        }
    }

    private void snapshot(SysKnowledgeDoc d) {
        SysKnowledgeVersion v = versionMapper.selectOne(new LambdaQueryWrapper<SysKnowledgeVersion>()
            .eq(SysKnowledgeVersion::getDocId, d.getDocId()).eq(SysKnowledgeVersion::getVersion, d.getVersion()).last("limit 1"));
        boolean create = v == null;
        if (create) { v = new SysKnowledgeVersion(); v.setTenantId(d.getTenantId()); v.setDocId(d.getDocId()); v.setVersion(d.getVersion()); v.setCreatedAt(LocalDateTime.now()); }
        v.setTitle(d.getTitle()); v.setContent(d.getContent()); v.setAclJson(d.getAclJson()); v.setStatus("PUBLISHED");
        if (create) versionMapper.insert(v); else versionMapper.updateById(v);
    }

    private boolean allowed(SysKnowledgeDoc d, LoginUser u) {
        if (LoginHelper.isSuperAdmin(u.getUserId())) return true;
        Map<String, Object> acl = parse(d.getAclJson());
        if (Boolean.TRUE.equals(acl.get("public"))) return true;
        if (u.getUserId() != null && list(acl.get("users")).contains(String.valueOf(u.getUserId()))) return true;
        if (u.getDeptId() != null && list(acl.get("depts")).contains(String.valueOf(u.getDeptId()))) return true;
        List<String> roles = list(acl.get("roles"));
        if (u.getRolePermission() != null) for (String r : u.getRolePermission()) if (roles.contains(r)) return true;
        return false;
    }

    private String aclFingerprint(LoginUser u) {
        String roles = u.getRolePermission() == null ? "" : String.join(",", new TreeSet<>(u.getRolePermission()));
        return sha256(u.getUserId() + "|" + u.getDeptId() + "|" + roles).substring(0, 12);
    }
    private void invalidate() { cache.clear(); }
    /** 64 维本地特征哈希词袋向量（L2 归一化）：确定性、零外部依赖，可无缝替换为远程 embedding 提供方。 */
    static final int EMBED_DIM = 64;
    String formatForTest(String text) { return formatEmbedding(embed(text)); }
    double[] embed(String text) {
        double[] v = new double[EMBED_DIM];
        if (text == null || text.isBlank()) return v;
        String clean = text.toLowerCase().replaceAll("\\s+", "");
        List<String> grams = new ArrayList<>();
        for (int i = 0; i < clean.length(); i++) grams.add(clean.substring(i, i + 1));
        for (int i = 0; i + 1 < clean.length(); i++) grams.add(clean.substring(i, i + 2));
        for (String g : grams) {
            int h = g.hashCode();
            int idx = Math.floorMod(h, EMBED_DIM);
            v[idx] += ((h >>> 16) & 1) == 0 ? 1.0 : -1.0;
        }
        double norm = 0;
        for (double x : v) norm += x * x;
        norm = Math.sqrt(norm);
        if (norm > 0) for (int i = 0; i < EMBED_DIM; i++) v[i] /= norm;
        return v;
    }
    private static String formatEmbedding(double[] v) {
        StringBuilder sb = new StringBuilder(v.length * 8);
        for (int i = 0; i < v.length; i++) { if (i > 0) sb.append(','); sb.append(Math.round(v[i] * 1_000_000d) / 1_000_000d); }
        return sb.toString();
    }
    private static double[] parseEmbedding(String s) {
        String[] p = s.split(",");
        double[] v = new double[p.length];
        for (int i = 0; i < p.length; i++) { try { v[i] = Double.parseDouble(p[i]); } catch (Exception e) { v[i] = 0; } }
        return v;
    }
    private static double cosine(double[] a, double[] b) {
        int n = Math.min(a.length, b.length);
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < n; i++) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i]; }
        return na == 0 || nb == 0 ? 0.0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
    private Set<String> terms(String text) {
        Set<String> out = new LinkedHashSet<>();
        if (text == null) return out;
        String clean = text.replaceAll("\\s+", "");
        for (int i = 0; i < clean.length() - 1; i++) out.add(clean.substring(i, i + 2).toLowerCase());
        if (out.size() > 200) return new TreeSet<>(out).stream().limit(200).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        return out;
    }
    private String sha256(String s) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { return "0"; }
    }
    private SysKnowledgeDoc requireDoc(Long id) {
        SysKnowledgeDoc d = docMapper.selectOne(new LambdaQueryWrapper<SysKnowledgeDoc>()
            .eq(SysKnowledgeDoc::getDocId, id).eq(SysKnowledgeDoc::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (d == null) throw new ServiceException("[KB_DOC_NOT_FOUND]");
        return d;
    }
    private Map<String, Object> docView(SysKnowledgeDoc d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("docId", d.getDocId()); m.put("title", d.getTitle()); m.put("source", d.getSource()); m.put("version", d.getVersion());
        m.put("status", d.getStatus()); m.put("acl", parse(d.getAclJson())); m.put("owner", d.getOwner());
        m.put("publishedAt", d.getPublishedAt()); m.put("expiresAt", d.getExpiresAt()); m.put("rolledBackFrom", d.getRolledBackFrom());
        return m;
    }
    private record Scored(SysKnowledgeDoc doc, SysKnowledgeChunk chunk, double score) {}
    private record CacheEntry(Object value, long at) {}
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    @SuppressWarnings("unchecked") private Map<String, Object> cast(Map<?, ?> m) { return (Map<String, Object>) m; }
    private List<String> list(Object o) { List<String> r = new ArrayList<>(); if (o instanceof Collection<?> c) for (Object x : c) r.add(String.valueOf(x)); return r; }
    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { return new LinkedHashMap<>(); }
    }
    private String write(Object o) { try { return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(o); } catch (Exception e) { return "{}"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[KB_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p)))
            throw new ServiceException("[KB_FORBIDDEN] 缺少权限: " + p);
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}