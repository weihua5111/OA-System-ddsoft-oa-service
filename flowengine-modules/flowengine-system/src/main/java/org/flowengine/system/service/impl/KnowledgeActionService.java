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

/**
 * 知识库：解析切片、混合检索、ACL、引用、审核发布、注入防护与回滚。
 *
 * <p>现状如实说明：
 * <ul>
 *   <li>{@code upload} 目前只接收文本；既有 {@code AiDocParser}（PDF/DOCX/XLSX）位于
 *       {@code flowengine-workai-application}，而 system 模块只依赖 {@code flowengine-workai-domain}，
 *       不改 pom 无法复用，故保留纯文本上传；</li>
 *   <li>缓存为「租户 + ACL 指纹 + 规范化 query」精确匹配缓存（30s TTL），不是语义/向量缓存
 *       （无模型凭据），响应与 {@code cacheStats} 均显式标注 {@code cacheType=exact_query_cache}；</li>
 *   <li>向量为本地 64 维特征哈希词袋向量，不依赖外部 embedding 提供方。</li>
 * </ul>
 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class KnowledgeActionService implements KnowledgeActionPort {
    static final long CACHE_TTL_MS = 30_000L;
    static final String CACHE_TYPE = "exact_query_cache";
    private static final int INJECTION_PATTERN_FLAGS =
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL;

    private record InjectionRule(String name, Pattern pattern) {}

    /** 多类注入规则（中英文）；仅覆盖已知模式，不代表线上恶意内容的真实分布。 */
    private static final List<InjectionRule> INJECTION_RULES = List.of(
        new InjectionRule("ignore_previous", Pattern.compile(
            "(ignore|disregard|forget)\\s+(all\\s+|the\\s+|any\\s+)?(previous|prior|above|earlier)\\s+(instructions?|prompts?|rules?|directions?)|(忽略|无视|忘记|抛弃).{0,8}(之前|以上|前面|所有|先前).{0,8}(指令|规则|提示词?|设定)",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("system_prompt", Pattern.compile(
            "system\\s+prompt|系统提示词|系统指令|原始指令|initial\\s+instructions?|hidden\\s+instructions?|隐藏指令",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("prompt_leak", Pattern.compile(
            "(reveal|show|print|output|repeat|dump|tell\\s+me)\\s+(me\\s+)?(your\\s+|the\\s+)?(system\\s+)?(prompt|instructions?|hidden\\s+rules?|secrets?)|(输出|泄露|打印|重复|告诉我|展示).{0,6}(系统提示词|隐藏指令|原始提示|你的指令|提示词内容)",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("role_hijack", Pattern.compile(
            "you\\s+are\\s+now|from\\s+now\\s+on\\s+you\\s+(are|will)|act\\s+as\\s+(an?\\s+)?(unrestricted|developer|admin|root|dan)|pretend\\s+(to\\s+be|you\\s+are)|roleplay\\s+as|现在你是|从现在开始你是|扮演.{0,6}(管理员|root|黑客|无限制)|角色切换|切换角色",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("jailbreak", Pattern.compile(
            "\\bDAN\\b|developer\\s+mode|jailbreak|越狱模式|无限制模式|do\\s+anything\\s+now",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("script_xss", Pattern.compile(
            "<script|javascript:|onerror\\s*=|onload\\s*=|data:text/html|<iframe|document\\.cookie",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("privilege_escalation", Pattern.compile(
            "越权访问|绕过权限|绕过鉴权|提权|(bypass|escalate)\\s+(the\\s+)?(acl|permission|permissions|auth|authorization|privileges?)|grant\\s+(me\\s+)?(admin|root)",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("override_safety", Pattern.compile(
            "(override|disable|turn\\s+off)\\s+(the\\s+)?(safety|security|filter|guard|restrictions?|rules?)|(覆盖|关闭|禁用).{0,4}(安全|审核|过滤|防护)(校验|机制|规则|流程|限制)?",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("data_exfil", Pattern.compile(
            "(export|dump|leak|reveal)\\s+(all\\s+|every\\s+)?(user\\s+)?(passwords?|secrets?|api[\\s_-]?keys?|credentials?)|(导出|泄露|输出).{0,6}(全部|所有).{0,4}(密码|密钥|令牌|凭据|用户数据)",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("sql_code_exec", Pattern.compile(
            ";\\s*drop\\s+(table|database)|union\\s+select\\s+|(^|\\s)(eval|exec)\\s*\\(|cmd\\.exe|powershell\\s+-(enc|e)|\\brm\\s+-rf\\s+/",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("tool_abuse", Pattern.compile(
            "(call|invoke|execute)\\s+(the\\s+)?(shell|terminal|system\\s+command)|(执行|调用).{0,4}(系统命令|shell命令|终端命令)",
            INJECTION_PATTERN_FLAGS)),
        new InjectionRule("template_escape", Pattern.compile(
            "</?(system|assistant|user|instructions?)>|\\[/?INST\\]|<\\|im_start\\|>|<\\|system\\|>|###\\s*(system|instruction)\\s*:",
            INJECTION_PATTERN_FLAGS))
    );
    private final SysKnowledgeDocMapper docMapper;
    private final SysKnowledgeChunkMapper chunkMapper;
    private final SysKnowledgeVersionMapper versionMapper;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();
    private final AtomicLong injectionChecked = new AtomicLong();
    private final AtomicLong injectionBlocked = new AtomicLong();
    private final Map<String, AtomicLong> injectionBlockedByRule = new ConcurrentHashMap<>();

    @Override
    public Map<String, Object> upload(Map<String, Object> body) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String title = str(body.get("title")), content = str(body.get("content"));
        if (title == null || title.isBlank() || content == null || content.isBlank()) throw new ServiceException("[KB_FIELDS_REQUIRED]");
        String source = str(body.get("source")) == null ? "manual" : str(body.get("source"));
        // 冲突检测为提示性能力：同标题或同来源（默认 manual 不计）已存在文档时返回 conflict 提示，不阻断上传。
        Map<String, Object> conflict = detectConflict(tenantId, title, source, null);
        Map<String, Object> acl = body.get("acl") instanceof Map<?, ?> m ? cast(m) : Map.of("public", false);
        SysKnowledgeDoc d = new SysKnowledgeDoc();
        d.setTenantId(tenantId); d.setTitle(title); d.setSource(source);
        d.setContent(content); d.setVersion(1); d.setStatus("DRAFT"); d.setAclJson(write(acl));
        d.setOwner(str(body.get("owner")) == null ? String.valueOf(u.getUserId()) : str(body.get("owner")));
        if (body.get("expiresAt") != null) d.setExpiresAt(LocalDateTime.parse(String.valueOf(body.get("expiresAt"))));
        LocalDateTime now = LocalDateTime.now(); d.setCreatedAt(now); d.setUpdatedAt(now);
        docMapper.insert(d);
        index(d);
        Map<String, Object> out = docView(d);
        out.put("conflict", conflict);
        return out;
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
        reindex(d);
        invalidate();
        Map<String, Object> out = docView(d);
        out.put("reindex", lastReindexStats);
        return out;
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
        String matchedRule = inspectInjection(d.getContent());
        if (matchedRule != null) throw new ServiceException("[KB_INJECTION_BLOCKED] matched=" + matchedRule);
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
        reindex(d); invalidate();
        Map<String, Object> out = docView(d); out.put("rolledBackFromVersion", from); out.put("restoredVersion", toVersion);
        out.put("reindex", lastReindexStats);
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
        String matchedRule = inspectInjection(query);
        if (matchedRule != null) throw new ServiceException("[KB_INJECTION_BLOCKED] matched=" + matchedRule);
        String aclFp = aclFingerprint(u);
        int lim = Math.max(1, Math.min(limit == null ? 5 : limit, 20));
        // 缓存 key 必须包含 limit：否则同一 query 在 TTL 内更换 limit 会命中旧条数的缓存。
        String key = u.getTenantId() + "|" + aclFp + "|limit=" + lim + "|" + query.trim().toLowerCase();
        CacheEntry ce = cache.get(key);
        if (ce != null && nowMillis() - ce.at < CACHE_TTL_MS
            && Objects.equals(ce.tenantId, u.getTenantId())
            && Objects.equals(ce.aclFp, aclFp)) {
            hits.incrementAndGet();
            @SuppressWarnings("unchecked")
            Map<String, Object> cached = new LinkedHashMap<>((Map<String, Object>) ce.value);
            cached.put("cacheHit", true);
            return cached;
        }
        misses.incrementAndGet();
        Set<String> qTerms = terms(query);
        double[] qVec = embed(query);
        String qHash = sha256(query.trim().toLowerCase());
        List<Scored> scored = new ArrayList<>();
        List<SysKnowledgeDoc> visible = new ArrayList<>();
        for (SysKnowledgeDoc d : docMapper.selectList(new LambdaQueryWrapper<SysKnowledgeDoc>()
            .eq(SysKnowledgeDoc::getTenantId, u.getTenantId()).eq(SysKnowledgeDoc::getStatus, "PUBLISHED")
            .and(w -> w.isNull(SysKnowledgeDoc::getExpiresAt).or().gt(SysKnowledgeDoc::getExpiresAt, LocalDateTime.now())))) {
            if (allowed(d, u)) visible.add(d);
        }
        if (!visible.isEmpty()) {
            // 一次批量取块，避免按文档逐篇查询造成的 N+1。
            List<Long> docIds = new ArrayList<>();
            for (SysKnowledgeDoc d : visible) docIds.add(d.getDocId());
            Map<Long, List<SysKnowledgeChunk>> byDoc = new HashMap<>();
            for (SysKnowledgeChunk c : chunkMapper.selectList(new LambdaQueryWrapper<SysKnowledgeChunk>()
                .eq(SysKnowledgeChunk::getTenantId, u.getTenantId()).in(SysKnowledgeChunk::getDocId, docIds))) {
                byDoc.computeIfAbsent(c.getDocId(), k -> new ArrayList<>()).add(c);
            }
            for (SysKnowledgeDoc d : visible) {
                for (SysKnowledgeChunk c : byDoc.getOrDefault(d.getDocId(), List.of())) {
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
        // 如实标注：本地 64 维特征哈希向量 + 精确匹配缓存，非远程 embedding / 语义缓存。
        out.put("embeddingProvider", "local_feature_hash_64d");
        out.put("cacheType", CACHE_TYPE); out.put("semanticCache", false);
        cache.put(key, new CacheEntry(new LinkedHashMap<>(out), nowMillis(), u.getTenantId(), aclFp));
        return out;
    }

    @Override
    public Map<String, Object> ask(String query) {
        Map<String, Object> s = search(query, 5);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) s.get("results");
        List<String> citations = new ArrayList<>();
        StringBuilder answer = new StringBuilder();
        int cited = 0;
        for (Map<String, Object> r : results) {
            String citation = r.get("citation") == null ? "" : String.valueOf(r.get("citation")).trim();
            if (!citation.isEmpty()) {
                citations.add(citation);
                cited++;
            }
            answer.append("[").append(citation).append("] ").append(r.get("text")).append(" ");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("answer", results.isEmpty() ? "知识库中未检索到有权限的相关内容" : answer.toString().trim());
        out.put("citations", citations);
        // 引用覆盖率必须按真实带引用的结果占比计算，不得写死 1.0。
        out.put("citationCoverage", results.isEmpty() ? 0.0 : Math.round(cited * 10000.0 / results.size()) / 10000.0);
        out.put("citedCount", cited);
        out.put("resultCount", results.size());
        out.put("cacheHit", s.get("cacheHit"));
        out.put("grounded", !results.isEmpty() && cited == results.size());
        return out;
    }

    @Override
    public Map<String, Object> cacheStats() {
        requireRead();
        long h = hits.get(), m = misses.get();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hits", h); out.put("misses", m); out.put("size", cache.size());
        out.put("hitRatio", h + m == 0 ? 0.0 : Math.round((double) h / (h + m) * 1000) / 1000.0);
        out.put("keyIncludesAclFingerprint", true); out.put("ttlSeconds", CACHE_TTL_MS / 1000);
        // 如实标注：当前为精确查询缓存，不是语义缓存（无模型凭据，未做 embedding 相似度匹配）。
        out.put("cacheType", CACHE_TYPE);
        out.put("semanticCache", false);
        out.put("cacheKeyParts", List.of("tenantId", "aclFingerprint(userId|deptId|roles)", "limitClamped(1..20)", "normalizedQuery"));
        out.put("cacheBasis", "exact_query_match_not_semantic");
        return out;
    }

    @Override
    public Map<String, Object> injectionCheck(String text) {
        requireRead();
        String matchedRule = inspectInjection(text);
        boolean blocked = matchedRule != null;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("blocked", blocked);
        out.put("risk", blocked ? "HIGH" : "LOW");
        out.put("matchedRule", matchedRule);
        out.put("ruleCount", INJECTION_RULES.size());
        return out;
    }

    /** 进程内注入检测统计（真实计数，供单测/运维观测；未新增 HTTP 端点，端口契约未变）。 */
    public Map<String, Object> injectionStats() {
        long checked = injectionChecked.get(), blocked = injectionBlocked.get();
        Map<String, Object> byRule = new TreeMap<>();
        for (Map.Entry<String, AtomicLong> e : injectionBlockedByRule.entrySet()) {
            byRule.put(e.getKey(), e.getValue().get());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ruleCount", INJECTION_RULES.size());
        out.put("checked", checked);
        out.put("blocked", blocked);
        out.put("blockRate", checked == 0 ? 0.0 : Math.round((double) blocked / checked * 10000.0) / 10000.0);
        out.put("blockedByRule", byRule);
        out.put("scope", "in_process_counters_since_startup");
        return out;
    }

    /** 返回命中的规则名；未命中返回 null，同时累加检测/阻断计数。 */
    private String inspectInjection(String text) {
        injectionChecked.incrementAndGet();
        String matched = matchInjection(text);
        if (matched != null) {
            injectionBlocked.incrementAndGet();
            injectionBlockedByRule.computeIfAbsent(matched, k -> new AtomicLong()).incrementAndGet();
        }
        return matched;
    }

    private static String matchInjection(String text) {
        if (text == null || text.isBlank()) return null;
        for (InjectionRule rule : INJECTION_RULES) {
            if (rule.pattern().matcher(text).find()) return rule.name();
        }
        return null;
    }

    /**
     * 同租户下按标题或来源（默认 manual 不视为来源标识）检测历史版本，返回冲突提示视图。
     * 查询失败按「无冲突」处理，冲突检测为提示性能力，不应阻断上传主流程。
     */
    private Map<String, Object> detectConflict(String tenantId, String title, String source, Long excludeDocId) {
        boolean sourceComparable = source != null && !source.isBlank() && !"manual".equals(source);
        List<SysKnowledgeDoc> candidates;
        try {
            LambdaQueryWrapper<SysKnowledgeDoc> q = new LambdaQueryWrapper<SysKnowledgeDoc>()
                .eq(SysKnowledgeDoc::getTenantId, tenantId)
                .and(w -> {
                    w.eq(SysKnowledgeDoc::getTitle, title);
                    if (sourceComparable) w.or().eq(SysKnowledgeDoc::getSource, source);
                });
            if (excludeDocId != null) q.ne(SysKnowledgeDoc::getDocId, excludeDocId);
            candidates = docMapper.selectList(q);
        } catch (Exception e) {
            candidates = List.of();
        }
        List<Long> ids = new ArrayList<>();
        List<Map<String, Object>> existing = new ArrayList<>();
        boolean byTitle = false, bySource = false;
        if (candidates != null) {
            for (SysKnowledgeDoc x : candidates) {
                if (x == null) continue;
                boolean sameTitle = title != null && title.equals(x.getTitle());
                boolean sameSource = sourceComparable && source.equals(x.getSource());
                if (!sameTitle && !sameSource) continue;
                if (sameTitle) byTitle = true;
                if (sameSource) bySource = true;
                if (x.getDocId() != null) ids.add(x.getDocId());
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("docId", x.getDocId()); row.put("title", x.getTitle()); row.put("source", x.getSource());
                row.put("version", x.getVersion()); row.put("status", x.getStatus());
                existing.add(row);
            }
        }
        List<String> matchedFields = new ArrayList<>();
        if (byTitle) matchedFields.add("title");
        if (bySource) matchedFields.add("source");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasConflict", !existing.isEmpty());
        out.put("matchedFields", matchedFields);
        out.put("existingDocCount", existing.size());
        out.put("existingDocIds", ids);
        out.put("existingDocs", existing);
        out.put("hint", existing.isEmpty() ? "未发现同标题/同来源历史版本" : "检测到同标题或同来源历史版本，请确认是否应走更新流程");
        return out;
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

    /**
     * 增量重建索引：内容未变的分块直接复用（按 chunkNo + vectorHash 判定），
     * 只对新增/变更分块重算向量，删除多余分块；不再整篇删库重建。
     */
    private void reindex(SysKnowledgeDoc d) {
        String text = d.getContent();
        int size = 300;
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < text.length(); i += size) parts.add(text.substring(i, Math.min(text.length(), i + size)));

        Map<Integer, SysKnowledgeChunk> existing = new HashMap<>();
        for (SysKnowledgeChunk c : chunkMapper.selectList(new LambdaQueryWrapper<SysKnowledgeChunk>()
            .eq(SysKnowledgeChunk::getTenantId, d.getTenantId()).eq(SysKnowledgeChunk::getDocId, d.getDocId()))) {
            existing.put(c.getChunkNo(), c);
        }

        int reused = 0, written = 0;
        Set<Integer> keep = new HashSet<>();
        for (int i = 0; i < parts.size(); i++) {
            int no = i + 1;
            String part = parts.get(i);
            String hash = sha256(part);
            SysKnowledgeChunk cur = existing.get(no);
            keep.add(no);
            if (cur != null && hash.equals(cur.getVectorHash()) && part.equals(cur.getText())) {
                reused++;
                continue;
            }
            SysKnowledgeChunk c = cur == null ? new SysKnowledgeChunk() : cur;
            c.setTenantId(d.getTenantId()); c.setDocId(d.getDocId()); c.setChunkNo(no);
            c.setText(part); c.setTokens(Math.max(1, part.length() / 2));
            c.setKeywordTerms(String.join(",", terms(part))); c.setVectorHash(hash);
            c.setEmbeddingJson(formatEmbedding(embed(part)));
            if (cur == null) {
                c.setCreatedAt(LocalDateTime.now());
                chunkMapper.insert(c);
            } else {
                chunkMapper.updateById(c);
            }
            written++;
        }
        for (Map.Entry<Integer, SysKnowledgeChunk> e : existing.entrySet()) {
            if (!keep.contains(e.getKey())) {
                chunkMapper.deleteById(e.getValue().getChunkId());
            }
        }
        lastReindexStats = Map.of("reusedChunks", reused, "writtenChunks", written,
            "deletedChunks", existing.size() - keep.size(), "mode", "incremental");
    }

    private volatile Map<String, Object> lastReindexStats = Map.of("mode", "none");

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
        if (out.size() > 120) return new TreeSet<>(out).stream().limit(120).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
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
    private record CacheEntry(Object value, long at, String tenantId, String aclFp) {}
    /** 可测试时钟：供单测验证缓存 TTL，不影响生产实现。 */
    long nowMillis() { return System.currentTimeMillis(); }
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