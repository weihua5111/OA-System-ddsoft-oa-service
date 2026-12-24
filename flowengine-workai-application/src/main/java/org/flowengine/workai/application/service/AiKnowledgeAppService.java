package org.flowengine.workai.application.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Knowledge;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeChunk;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeDoc;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeHit;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/** 知识库：库管理、文本文档/URL 入库切片、向量化（可选）、检索测试。 */
@Service
public class AiKnowledgeAppService {

    private static final int MAX_DOC_CHARS = 200_000;
    private static final int MAX_URL_CHARS = 50_000;

    private final AiContentRepository contentRepo;
    private final AiModelAgentRepository modelRepo;
    private final AiKnowledgeRetriever retriever;

    public AiKnowledgeAppService(AiContentRepository contentRepo, AiModelAgentRepository modelRepo,
                                 AiKnowledgeRetriever retriever) {
        this.contentRepo = contentRepo;
        this.modelRepo = modelRepo;
        this.retriever = retriever;
    }

    public List<Map<String, Object>> listKbs(AiContext ctx) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Knowledge k : contentRepo.listKnowledge(ctx.tenantId())) {
            Map<String, Object> m = kbView(k);
            m.put("docCount", contentRepo.listDocs(ctx.tenantId(), k.id()).size());
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> saveKb(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Knowledge old = id == null ? null : requireKb(tenant, id);
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 100) {
            throw new ServiceException("[AI_KB_001] 知识库名称不能为空且不超过 100 字");
        }
        Long embeddingModelId = body.containsKey("embeddingModelId") ? AiJson.longVal(body, "embeddingModelId")
                : old == null ? null : old.embeddingModelId();
        if (embeddingModelId != null) {
            boolean exists = modelRepo.listModels(tenant, null, "EMBEDDING").stream()
                    .anyMatch(m -> m.id().equals(embeddingModelId));
            if (!exists) {
                throw new ServiceException("[AI_KB_002] 所选向量模型不存在（需为 EMBEDDING 类型）");
            }
        }
        int chunkSize = Math.max(200, Math.min(2000, AiJson.intVal(body, "chunkSize",
                old == null ? 600 : old.chunkSize())));
        int chunkOverlap = Math.max(0, Math.min(chunkSize / 2, AiJson.intVal(body, "chunkOverlap",
                old == null ? 80 : old.chunkOverlap())));
        int topK = Math.max(1, Math.min(10, AiJson.intVal(body, "topK", old == null ? 4 : old.topK())));
        String scopeType = AiJson.trimStr(body, "scopeType").toUpperCase(Locale.ROOT);
        if (scopeType.isEmpty()) {
            scopeType = old == null ? "ALL" : old.scopeType();
        }
        if (!List.of("ALL", "ROLE", "DEPT", "USER").contains(scopeType)) {
            throw new ServiceException("[AI_KB_018] 可见范围仅支持 ALL / ROLE / DEPT / USER");
        }
        List<String> scopeIdList = body.containsKey("scopeIds") ? AiJson.asStrList(body.get("scopeIds"))
                : old == null ? List.of() : AiJson.strList(old.scopeIds());
        scopeIdList = scopeIdList.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        if (!"ALL".equals(scopeType) && scopeIdList.isEmpty()) {
            throw new ServiceException("[AI_KB_019] 指定角色/部门/员工可见时必须填写对应 ID");
        }
        String scopeIds = AiJson.toJson(scopeIdList);
        String description = AiJson.str(body, "description", old == null ? "" : old.description());
        Knowledge k = new Knowledge(id, AiRules.truncate(name, 100), AiRules.truncate(description, 500),
                embeddingModelId, chunkSize, chunkOverlap, topK, scopeType, scopeIds,
                old == null ? LocalDateTime.now() : old.createTime());
        Knowledge saved = old == null ? contentRepo.insertKnowledge(tenant, ctx.userId(), k)
                : (contentRepo.updateKnowledge(tenant, ctx.userId(), k) > 0 ? k : null);
        if (saved == null) {
            throw new ServiceException("[AI_KB_003] 知识库不存在或已删除");
        }
        return kbView(saved);
    }

    public void deleteKb(AiContext ctx, Long id) {
        if (contentRepo.deleteKnowledge(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_KB_003] 知识库不存在或已删除");
        }
    }

    public List<Map<String, Object>> docs(AiContext ctx, Long kbId) {
        requireKb(ctx.tenantId(), kbId);
        return contentRepo.listDocs(ctx.tenantId(), kbId).stream().map(AiKnowledgeAppService::docView).toList();
    }

    public Map<String, Object> uploadDoc(AiContext ctx, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Long kbId = AiJson.longVal(body, "kbId");
        if (kbId == null) {
            throw new ServiceException("[AI_KB_004] 请选择所属知识库");
        }
        Knowledge kb = requireKb(tenant, kbId);
        String sourceType = AiJson.trimStr(body, "sourceType").toUpperCase(Locale.ROOT);
        if (sourceType.isEmpty()) {
            sourceType = "TEXT";
        }
        if (!List.of("TEXT", "FILE", "URL").contains(sourceType)) {
            throw new ServiceException("[AI_KB_005] 来源类型仅支持 TEXT / FILE / URL");
        }
        String name = AiJson.trimStr(body, "name");
        String content = "";
        String sourceRef = "";
        String fileName = "";
        if ("URL".equals(sourceType)) {
            String url = AiJson.trimStr(body, "url");
            if (!url.matches("^https?://[^\\s]+$")) {
                throw new ServiceException("[AI_KB_006] 请输入合法的 http/https 网页地址");
            }
            content = fetchUrlText(url);
            sourceRef = url;
            fileName = url;
            if (name.isEmpty()) {
                String path = URI.create(url).getPath();
                name = path == null || path.isBlank() || "/".equals(path) ? URI.create(url).getHost() : path;
            }
        } else {
            fileName = AiJson.trimStr(body, "fileName");
            String base64 = AiJson.str(body, "contentBase64", "").trim();
            if ("FILE".equals(sourceType) && !base64.isBlank()) {
                content = parseUploadedFile(fileName, base64);
            } else {
                content = AiJson.str(body, "content", "").trim();
            }
            if (content.length() > MAX_DOC_CHARS) {
                throw new ServiceException("[AI_KB_007] 文档内容过长（上限 " + MAX_DOC_CHARS + " 字），请拆分后上传");
            }
            if (name.isEmpty()) {
                name = fileName;
            }
        }
        if (content.isBlank()) {
            throw new ServiceException("[AI_KB_008] 文档内容不能为空");
        }
        if (name.isEmpty()) {
            name = "未命名文档";
        }
        name = AiRules.truncate(name.replaceAll("\\s+", " ").trim(), 120);
        KnowledgeDoc doc = contentRepo.insertDoc(tenant, ctx.userId(), new KnowledgeDoc(null, kbId, name, sourceType,
                sourceRef, fileName, content, 0, 0, "PENDING", null, LocalDateTime.now()));
        try {
            List<String> parts = AiRules.splitChunks(content, kb.chunkSize(), kb.chunkOverlap());
            List<KnowledgeChunk> chunks = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                String part = parts.get(i);
                chunks.add(new KnowledgeChunk(AiIds.next(), kbId, doc.id(), i, part, part.length(), null));
            }
            if (!chunks.isEmpty()) {
                contentRepo.insertChunks(tenant, chunks);
                retriever.embedIfConfigured(tenant, kb, chunks);
            }
            contentRepo.finishDocIngest(tenant, doc.id(), content.length(), chunks.size(), "READY", null);
        } catch (Exception e) {
            contentRepo.finishDocIngest(tenant, doc.id(), content.length(), 0, "FAILED",
                    AiRules.truncate(String.valueOf(e.getMessage()), 500));
            throw new ServiceException("[AI_KB_009] 文档处理失败：" + AiRules.truncate(String.valueOf(e.getMessage()), 200));
        }
        return docView(contentRepo.findDoc(tenant, doc.id()));
    }

    public void deleteDoc(AiContext ctx, Long docId) {
        KnowledgeDoc d = contentRepo.findDoc(ctx.tenantId(), docId);
        if (d == null) {
            throw new ServiceException("[AI_KB_010] 文档不存在或已删除");
        }
        contentRepo.deleteDoc(ctx.tenantId(), docId, ctx.userId());
    }

    public List<Map<String, Object>> retrieveTest(AiContext ctx, Map<String, Object> body) {
        Long kbId = AiJson.longVal(body, "kbId");
        if (kbId == null) {
            throw new ServiceException("[AI_KB_004] 请选择所属知识库");
        }
        requireKb(ctx.tenantId(), kbId);
        String query = AiJson.trimStr(body, "query");
        if (query.isEmpty()) {
            throw new ServiceException("[AI_KB_011] 请输入检索问题");
        }
        int topK = Math.max(1, Math.min(10, AiJson.intVal(body, "topK", 5)));
        List<Map<String, Object>> out = new ArrayList<>();
        for (KnowledgeHit h : retriever.retrieveForUser(ctx, List.of(kbId), query, topK, null, true, null, false)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("docId", String.valueOf(h.docId()));
            m.put("docName", h.docName());
            m.put("chunkId", String.valueOf(h.chunkId()));
            m.put("content", AiRules.truncate(h.content(), 800));
            m.put("score", Math.round(h.score() * 10000d) / 10000d);
            out.add(m);
        }
        return out;
    }

    /** 前端将文件转为 base64 上传（上限 10MB），服务端按扩展名解析为纯文本后入库 */
    private static String parseUploadedFile(String fileName, String rawBase64) {
        String b64 = rawBase64;
        int comma = b64.indexOf(',');
        if (b64.startsWith("data:") && comma > 0) {
            b64 = b64.substring(comma + 1);
        }
        byte[] bytes;
        try {
            bytes = Base64.getMimeDecoder().decode(b64);
        } catch (Exception e) {
            throw new ServiceException("[AI_KB_020] 文件内容编码无效");
        }
        if (bytes.length == 0) {
            throw new ServiceException("[AI_KB_015] 文件内容为空");
        }
        if (bytes.length > 10 * 1024 * 1024) {
            throw new ServiceException("[AI_KB_021] 文件大小不能超过 10MB，请拆分后上传");
        }
        return AiDocParser.parse(fileName, bytes);
    }

    private Knowledge requireKb(String tenant, Long id) {
        Knowledge k = contentRepo.findKnowledge(tenant, id);
        if (k == null) {
            throw new ServiceException("[AI_KB_003] 知识库不存在或已删除");
        }
        return k;
    }

    static String fetchUrlText(String url) {
        try {
            URI safeUri = AiWorkflowOps.safeHttpUri(url);
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                    .followRedirects(HttpClient.Redirect.NEVER).build();
            HttpRequest req = HttpRequest.newBuilder(safeUri).timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Mozilla/5.0 (compatible; DdsoftOA-AI/1.0)")
                    .header("Accept", "text/html,text/plain,*/*").GET().build();
            HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new ServiceException("[AI_KB_012] 抓取网页失败：HTTP " + resp.statusCode());
            }
            byte[] body = resp.body();
            if (body.length > 2_000_000) {
                body = java.util.Arrays.copyOf(body, 2_000_000);
            }
            String raw = new String(body, StandardCharsets.UTF_8);
            String text = raw.replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                    .replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                    .replaceAll("(?s)<[^>]+>", " ")
                    .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                    .replace("&quot;", "\"").replace("&#39;", "'");
            text = text.replaceAll("\\s+", " ").trim();
            if (text.isEmpty()) {
                throw new ServiceException("[AI_KB_013] 网页未解析到可用文本");
            }
            return AiRules.truncate(text, MAX_URL_CHARS);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("[AI_KB_014] 抓取网页失败：" + AiRules.truncate(String.valueOf(e.getMessage()), 200));
        }
    }

    static Map<String, Object> kbView(Knowledge k) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(k.id()));
        m.put("name", k.name());
        m.put("description", k.description());
        m.put("embeddingModelId", k.embeddingModelId() == null ? null : String.valueOf(k.embeddingModelId()));
        m.put("chunkSize", k.chunkSize());
        m.put("chunkOverlap", k.chunkOverlap());
        m.put("topK", k.topK());
        m.put("scopeType", k.scopeType());
        m.put("scopeIds", AiJson.strList(k.scopeIds()));
        m.put("createTime", k.createTime());
        return m;
    }

    static Map<String, Object> docView(KnowledgeDoc d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(d.id()));
        m.put("kbId", String.valueOf(d.kbId()));
        m.put("name", d.name());
        m.put("sourceType", d.sourceType());
        m.put("sourceRef", d.sourceRef());
        m.put("fileName", d.fileName());
        m.put("charCount", d.charCount());
        m.put("chunkCount", d.chunkCount());
        m.put("status", d.status());
        m.put("errorMessage", d.errorMessage());
        m.put("createTime", d.createTime());
        return m;
    }
}