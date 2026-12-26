package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysMemoryAudit;
import org.flowengine.system.domain.SysMemoryEntry;
import org.flowengine.system.mapper.SysMemoryAuditMapper;
import org.flowengine.system.mapper.SysMemoryEntryMapper;
import org.flowengine.system.service.KnowledgeActionPort;
import org.flowengine.system.service.MemoryFabricActionPort;
import org.flowengine.system.service.OntologyRegistryActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Memory Fabric：五类记忆、TTL、冲突覆盖、清除审计、检索命中追踪与 Context Graph 组装。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class MemoryFabricActionService implements MemoryFabricActionPort {
    private static final Set<String> TYPES = Set.of("WORK", "EPISODIC", "SEMANTIC", "PROCEDURAL", "ORG");
    private final SysMemoryEntryMapper entryMapper;
    private final SysMemoryAuditMapper auditMapper;
    /** Context Graph 的对象/事件节点必须来自本体注册中心，不得硬编码。 */
    private final ObjectProvider<OntologyRegistryActionPort> ontologyProvider;
    /** Context Graph 的知识节点必须来自知识库已发布文档，不得恒为空。 */
    private final ObjectProvider<KnowledgeActionPort> knowledgeProvider;

    @Override
    public Map<String, Object> write(Map<String, Object> body) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String type = str(body.get("memoryType"));
        if (type == null || !TYPES.contains(type)) throw new ServiceException("[MEMORY_TYPE_INVALID] 支持 " + TYPES);
        String content = str(body.get("content"));
        if (content == null || content.isBlank()) throw new ServiceException("[MEMORY_CONTENT_REQUIRED]");
        String subject = str(body.get("subjectId"));
        String key = str(body.get("memoryKey"));
        String conflict = null;
        SysMemoryEntry prev = null;
        if (key != null && !key.isBlank()) {
            List<SysMemoryEntry> same = entryMapper.selectList(new LambdaQueryWrapper<SysMemoryEntry>()
                .eq(SysMemoryEntry::getTenantId, tenantId).eq(SysMemoryEntry::getMemoryType, type)
                .eq(SysMemoryEntry::getSubjectId, subject).eq(SysMemoryEntry::getMemoryKey, key)
                .eq(SysMemoryEntry::getStatus, "ACTIVE"));
            for (SysMemoryEntry p : same) {
                if (!content.equals(p.getContent())) { prev = p; conflict = "CONFLICT_SUPERSEDED"; }
            }
        }
        SysMemoryEntry m = new SysMemoryEntry();
        m.setTenantId(tenantId); m.setMemoryType(type); m.setSubjectId(subject); m.setMemoryKey(key);
        m.setContent(content);
        String sum = str(body.get("summary"));
        m.setSummary(sum == null ? (content.length() > 120 ? content.substring(0, 120) : content) : sum);
        m.setConfidence(body.get("confidence") == null ? new BigDecimal("0.8") : new BigDecimal(String.valueOf(body.get("confidence"))));
        m.setSource(str(body.get("source")) == null ? "manual" : str(body.get("source")));
        m.setVersion(prev == null ? 1 : prev.getVersion() + 1);
        m.setStatus("ACTIVE");
        if (body.get("ttlSeconds") != null) {
            m.setExpiresAt(LocalDateTime.now().plusSeconds(Long.parseLong(String.valueOf(body.get("ttlSeconds")))));
        }
        LocalDateTime now = LocalDateTime.now();
        m.setCreatedAt(now); m.setUpdatedAt(now);
        entryMapper.insert(m);
        if (prev != null) {
            prev.setStatus("SUPERSEDED"); prev.setUpdatedAt(now); entryMapper.updateById(prev);
            audit(tenantId, prev.getMemoryId(), "CONFLICT_SUPERSEDED", u.getUserId(), "by memory " + m.getMemoryId());
        }
        audit(tenantId, m.getMemoryId(), "WRITE", u.getUserId(), type);
        Map<String, Object> out = view(m);
        out.put("conflict", conflict);
        return out;
    }

    @Override
    public List<Map<String, Object>> search(String memoryType, String subjectId, String query, Integer limit) {
        LoginUser u = requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String traceId = UUID.randomUUID().toString();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMemoryEntry m : queryEntries(memoryType, subjectId, query, limit)) {
            Map<String, Object> v = view(m);
            v.put("retrievalHit", true);
            v.put("traceId", traceId);
            out.add(v);
            auditHit(tenantId, m.getMemoryId(), u.getUserId(), "search", query,
                relevanceFor(query, m.getContent()), traceId);
        }
        return out;
    }

    @Override
    public Map<String, Object> delete(Long memoryId) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysMemoryEntry m = entryMapper.selectOne(new LambdaQueryWrapper<SysMemoryEntry>()
            .eq(SysMemoryEntry::getMemoryId, memoryId).eq(SysMemoryEntry::getTenantId, tenantId));
        if (m == null) throw new ServiceException("[MEMORY_NOT_FOUND]");
        m.setStatus("DELETED"); m.setUpdatedAt(LocalDateTime.now());
        entryMapper.updateById(m);
        audit(tenantId, memoryId, "DELETE", u.getUserId(), "soft delete + audit");
        return Map.of("memoryId", memoryId, "status", "DELETED", "auditable", true);
    }

    @Override
    public List<Map<String, Object>> audit(Long memoryId) {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMemoryAudit a : auditMapper.selectList(new LambdaQueryWrapper<SysMemoryAudit>()
            .eq(SysMemoryAudit::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysMemoryAudit::getMemoryId, memoryId).orderByAsc(SysMemoryAudit::getAuditId))) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("action", a.getAction()); m.put("actor", a.getActor()); m.put("detail", a.getDetail()); m.put("createdAt", a.getCreatedAt());
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> contextGraph(String subjectId, String query, Integer budgetTokens) {
        LoginUser u = requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        int budget = budgetTokens == null ? 2000 : Math.max(200, Math.min(8000, budgetTokens));
        List<SysMemoryEntry> rows = queryEntries(null, subjectId, query, 50);
        List<Map<String, Object>> memories = new ArrayList<>();
        int used = 0;
        int fullTokens = 0;
        for (SysMemoryEntry m : rows) {
            int tokens = Math.max(20, m.getContent().length() / 2);
            fullTokens += tokens;
            if (used + tokens > budget) continue;
            used += tokens;
            Map<String, Object> x = view(m); x.put("tokens", tokens); memories.add(x);
        }
        Map<String, Object> graph = new LinkedHashMap<>();
        graph.put("subjectId", subjectId);
        Map<String, Object> nodes = new LinkedHashMap<>();
        nodes.put("objects", ontologyCodes("OBJECT"));
        nodes.put("events", ontologyCodes("EVENT"));
        nodes.put("memories", memories.stream().map(x -> x.get("memoryId")).toList());
        nodes.put("knowledge", knowledgeNodes());
        graph.put("nodes", nodes);
        graph.put("nodesSource", Map.of(
            "objects", "ontology_registry:OBJECT:ACTIVE",
            "events", "ontology_registry:EVENT:ACTIVE",
            "knowledge", "knowledge_documents:PUBLISHED"));
        graph.put("memories", memories);
        graph.put("tokenBudget", budget);
        graph.put("tokensUsed", used);
        graph.put("truncated", memories.size() < rows.size());
        // 相关性按查询词分词命中率（中文 bigram / 英文词，逐条记忆命中比例的平均）计算；无查询词时不得伪造分数。
        boolean hasQuery = query != null && !query.isBlank();
        Set<String> qTerms = hasQuery ? queryTerms(query) : Set.of();
        graph.put("relevance", relevance(query, memories));
        graph.put("relevanceBasis", hasQuery ? "query_term_hit_ratio" : "no_query");
        graph.put("relevanceTerms", new ArrayList<>(qTerms));
        graph.put("relevanceMethod", hasQuery ? "cjk_bigram_or_word_token_hit_ratio_avg_per_memory" : "none");
        // 基线为“本轮取到的候选记忆不截断”的真实 token 总量；候选上限 50，不是全库/全量候选统计。
        graph.put("baselineTokens", fullTokens);
        graph.put("baselineBasis", "fetched_candidates_untruncated");
        graph.put("candidateFetchLimit", 50);
        graph.put("candidateCount", rows.size());
        String traceId = UUID.randomUUID().toString();
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("traceId", traceId);
        trace.put("source", "contextGraph");
        trace.put("queryTerms", new ArrayList<>(qTerms));
        trace.put("hitMemoryIds", memories.stream().map(x -> x.get("memoryId")).toList());
        trace.put("hitCount", memories.size());
        trace.put("candidateCount", rows.size());
        graph.put("retrievalTrace", trace);
        for (Map<String, Object> x : memories) {
            if (x.get("memoryId") instanceof Number id) {
                auditHit(tenantId, id.longValue(), u.getUserId(), "contextGraph", query,
                    relevanceFor(query, String.valueOf(x.get("content"))), traceId);
            }
        }
        return graph;
    }

    private List<String> ontologyCodes(String kind) {
        OntologyRegistryActionPort port = ontologyProvider == null ? null : ontologyProvider.getIfAvailable();
        if (port == null) return List.of();
        try {
            List<String> out = new ArrayList<>();
            for (Map<String, Object> d : port.list(kind, null, "ACTIVE")) {
                Object code = d.get("code");
                if (code != null) out.add(String.valueOf(code));
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<Map<String, Object>> knowledgeNodes() {
        KnowledgeActionPort port = knowledgeProvider == null ? null : knowledgeProvider.getIfAvailable();
        if (port == null) return List.of();
        try {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> d : port.documents("PUBLISHED")) {
                Map<String, Object> n = new LinkedHashMap<>();
                n.put("docId", d.get("docId"));
                n.put("title", d.get("title"));
                n.put("version", d.get("version"));
                out.add(n);
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 查询词命中率：对查询做确定性分词（连续中文按 bigram，英文/数字按词），
     * 逐条计算命中词数 / 查询词总数，再对入选记忆取平均；无查询词、无查询词元或无入选记忆时为 0。
     */
    private double relevance(String query, List<Map<String, Object>> memories) {
        if (query == null || query.isBlank() || memories.isEmpty()) return 0.0;
        double sum = 0.0;
        for (Map<String, Object> m : memories) {
            sum += relevanceFor(query, m.get("content") == null ? null : String.valueOf(m.get("content")));
        }
        return Math.round(sum / memories.size() * 10000.0) / 10000.0;
    }

    private double relevanceFor(String query, String content) {
        Set<String> terms = queryTerms(query);
        if (terms.isEmpty() || content == null || content.isEmpty()) return 0.0;
        String c = content.toLowerCase(Locale.ROOT);
        int hit = 0;
        for (String t : terms) if (c.contains(t)) hit++;
        return Math.round((double) hit / terms.size() * 10000.0) / 10000.0;
    }

    /** 确定性查询分词：中文连续片段生成 bigram（单字保留单字），英文/数字连续片段保留整词；最多 64 个词元。 */
    static Set<String> queryTerms(String query) {
        Set<String> terms = new LinkedHashSet<>();
        if (query == null || query.isBlank()) return terms;
        String lower = query.toLowerCase(Locale.ROOT);
        StringBuilder ascii = new StringBuilder();
        StringBuilder cjk = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            boolean han = Character.UnicodeScript.of(ch) == Character.UnicodeScript.HAN;
            boolean word = !han && Character.isLetterOrDigit(ch);
            if (han) {
                flushAscii(ascii, terms);
                cjk.append(ch);
            } else if (word) {
                flushCjk(cjk, terms);
                ascii.append(ch);
            } else {
                flushAscii(ascii, terms);
                flushCjk(cjk, terms);
            }
            if (terms.size() >= 64) break;
        }
        flushAscii(ascii, terms);
        flushCjk(cjk, terms);
        if (terms.size() <= 64) return terms;
        Set<String> capped = new LinkedHashSet<>();
        for (String t : terms) {
            if (capped.size() >= 64) break;
            capped.add(t);
        }
        return capped;
    }

    private static void flushAscii(StringBuilder sb, Set<String> terms) {
        if (sb.length() > 0) {
            terms.add(sb.toString());
            sb.setLength(0);
        }
    }

    private static void flushCjk(StringBuilder sb, Set<String> terms) {
        if (sb.length() == 0) return;
        if (sb.length() == 1) {
            terms.add(sb.toString());
        } else {
            for (int i = 0; i + 1 < sb.length(); i++) terms.add(sb.substring(i, i + 2));
        }
        sb.setLength(0);
    }

    /** 检索命中审计：每个命中记忆写一条 RETRIEVAL_HIT，详情携带 traceId/查询词/命中率（截断到 255 字符）。 */
    private void auditHit(String tenantId, Long memoryId, Long actor, String source, String query, double hitRatio, String traceId) {
        if (memoryId == null) return;
        Set<String> terms = queryTerms(query);
        String detail = "src=" + source + ";traceId=" + traceId + ";terms=" + terms + ";hitRatio=" + hitRatio;
        if (detail.length() > 255) detail = detail.substring(0, 255);
        audit(tenantId, memoryId, "RETRIEVAL_HIT", actor, detail);
    }

    private List<SysMemoryEntry> queryEntries(String type, String subject, String query, Integer limit) {
        LambdaQueryWrapper<SysMemoryEntry> q = new LambdaQueryWrapper<SysMemoryEntry>()
            .eq(SysMemoryEntry::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysMemoryEntry::getStatus, "ACTIVE")
            .and(w -> w.isNull(SysMemoryEntry::getExpiresAt).or().gt(SysMemoryEntry::getExpiresAt, LocalDateTime.now()))
            .orderByDesc(SysMemoryEntry::getUpdatedAt).last("limit " + Math.max(1, Math.min(limit == null ? 20 : limit, 100)));
        if (type != null && !type.isBlank()) q.eq(SysMemoryEntry::getMemoryType, type);
        if (subject != null && !subject.isBlank()) q.eq(SysMemoryEntry::getSubjectId, subject);
        if (query != null && !query.isBlank()) q.like(SysMemoryEntry::getContent, query);
        return entryMapper.selectList(q);
    }

    private void audit(String tenantId, Long memoryId, String action, Long actor, String detail) {
        SysMemoryAudit a = new SysMemoryAudit();
        a.setTenantId(tenantId); a.setMemoryId(memoryId); a.setAction(action); a.setActor(actor); a.setDetail(detail); a.setCreatedAt(LocalDateTime.now());
        auditMapper.insert(a);
    }

    private Map<String, Object> view(SysMemoryEntry m) {
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("memoryId", m.getMemoryId()); x.put("memoryType", m.getMemoryType()); x.put("subjectId", m.getSubjectId());
        x.put("memoryKey", m.getMemoryKey()); x.put("content", m.getContent()); x.put("summary", m.getSummary());
        x.put("confidence", m.getConfidence()); x.put("source", m.getSource()); x.put("version", m.getVersion());
        x.put("status", m.getStatus()); x.put("expiresAt", m.getExpiresAt()); x.put("updatedAt", m.getUpdatedAt());
        return x;
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[MEMORY_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p))) {
            throw new ServiceException("[MEMORY_FORBIDDEN] 缺少权限: " + p);
        }
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}