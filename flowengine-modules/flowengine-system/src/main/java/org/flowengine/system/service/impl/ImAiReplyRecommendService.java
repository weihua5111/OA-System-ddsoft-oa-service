package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.ImAiFaq;
import org.flowengine.system.domain.SysKnowledgeDoc;
import org.flowengine.system.mapper.ImAiFaqMapper;
import org.flowengine.system.mapper.SysKnowledgeDocMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * IM AI 推荐回复服务：FAQ 后台维护、FAQ + 知识库确定性匹配推荐、模型辅助起草 FAQ 答案。
 * 20261227-chenweihua：
 * 1) 推荐匹配完全本地确定性计算（中文二元组 + 英文词），不把会话正文外发模型；
 * 2) FAQ 管理为后台能力，写入按租户隔离并留审计；答案可由模型起草但必须人工保存确认；
 * 3) 推荐结果只用于回填输入框，不自动发送消息。
 */
@Service
@RequiredArgsConstructor
public class ImAiReplyRecommendService {

    private static final String PERM = "portal:layout:query";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_QUESTION = 500;
    private static final int MAX_ANSWER_LIST = 1000;
    private static final int MAX_CONTENT_SCAN = 5000;
    private static final int MAX_TOKENS = 60;
    private static final double MIN_SCORE = 0.05d;
    private static final String FAQ_DRAFT_SYSTEM_PROMPT = """
            你是企业 OA 的 IM 客服知识库助手。请根据用户问题和可选会话背景，生成一条可直接发送给同事的中文标准答复。
            要求：简洁、礼貌、不超过 200 字；只输出答复正文，不要 Markdown 标题、列表符号或解释；不得编造链接、制度条款、人名或数字；信息不足时给出可执行的下一步确认建议。""";

    private final D2ActionSupport support;
    private final ImAiAuditGuard guard;
    private final ImAiTextGenerator textGenerator;
    private final ImAiFaqMapper faqMapper;
    private final SysKnowledgeDocMapper knowledgeDocMapper;
    private final ImAiNativeGovernanceProperties governance;

    // ============================ FAQ 管理（后台能力） ============================

    /** FAQ 列表：支持关键词模糊检索，按命中次数与更新时间倒序 */
    public Map<String, Object> faqList(String keyword) {
        String tenantId = support.requirePermission(PERM);
        LambdaQueryWrapper<ImAiFaq> qw = new LambdaQueryWrapper<ImAiFaq>()
                .eq(ImAiFaq::getTenantId, tenantId)
                .orderByDesc(ImAiFaq::getHitCount)
                .orderByDesc(ImAiFaq::getUpdatedAt)
                .last("LIMIT 200");
        String kw = trimToNull(keyword);
        if (kw != null) {
            qw.and(w -> w.like(ImAiFaq::getQuestion, kw)
                    .or().like(ImAiFaq::getKeywords, kw)
                    .or().like(ImAiFaq::getCategory, kw)
                    .or().like(ImAiFaq::getAnswer, kw));
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImAiFaq row : faqMapper.selectList(qw)) {
            items.add(viewFaq(row));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", items);
        out.put("count", items.size());
        return out;
    }

    /** 新增/编辑 FAQ */
    public Map<String, Object> faqSave(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        String question = trimToNull(str(body.get("question")));
        if (question == null) {
            throw new ServiceException("[IM_AI_FAQ_QUESTION_REQUIRED] 问题不能为空");
        }
        if (question.length() > MAX_QUESTION) {
            throw new ServiceException("[IM_AI_FAQ_QUESTION_TOO_LONG] 问题长度不能超过 " + MAX_QUESTION + " 字");
        }
        String answer = trimToNull(str(body.get("answer")));
        if (answer == null) {
            throw new ServiceException("[IM_AI_FAQ_ANSWER_REQUIRED] 答案不能为空");
        }
        if (answer.length() > 4000) {
            answer = answer.substring(0, 4000);
        }
        String keywords = trimToNull(str(body.get("keywords")));
        if (keywords != null && keywords.length() > 500) {
            keywords = keywords.substring(0, 500);
        }
        String category = trimToNull(str(body.get("category")));
        if (category != null && category.length() > 64) {
            category = category.substring(0, 64);
        }
        int enabled = bool(body.get("enabled"), true) ? 1 : 0;
        Long id = lng(body.get("id"));
        LocalDateTime now = LocalDateTime.now();
        ImAiFaq row;
        if (id != null) {
            row = faqMapper.selectOne(new LambdaQueryWrapper<ImAiFaq>()
                    .eq(ImAiFaq::getId, id)
                    .eq(ImAiFaq::getTenantId, tenantId)
                    .last("LIMIT 1"));
            if (row == null) {
                throw new ServiceException("[IM_AI_FAQ_NOT_FOUND] FAQ 不存在或无权操作");
            }
            faqMapper.update(null, new LambdaUpdateWrapper<ImAiFaq>()
                    .eq(ImAiFaq::getId, id)
                    .eq(ImAiFaq::getTenantId, tenantId)
                    .set(ImAiFaq::getQuestion, question)
                    .set(ImAiFaq::getAnswer, answer)
                    .set(ImAiFaq::getKeywords, keywords)
                    .set(ImAiFaq::getCategory, category)
                    .set(ImAiFaq::getEnabled, enabled)
                    .set(ImAiFaq::getUpdatedAt, now));
            row.setQuestion(question);
            row.setAnswer(answer);
            row.setKeywords(keywords);
            row.setCategory(category);
            row.setEnabled(enabled);
            row.setUpdatedAt(now);
        } else {
            row = new ImAiFaq();
            row.setTenantId(tenantId);
            row.setQuestion(question);
            row.setAnswer(answer);
            row.setKeywords(keywords);
            row.setCategory(category);
            row.setEnabled(enabled);
            row.setHitCount(0);
            row.setCreatedBy(actorId);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            faqMapper.insert(row);
        }
        guard.record(tenantId, actorId, "im.ai.faq.save", null, null, false,
                System.currentTimeMillis() - start, "faqId=" + row.getId() + ", questionLength=" + question.length());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("faq", viewFaq(row));
        return out;
    }

    /** 删除 FAQ */
    public Map<String, Object> faqDelete(Long id) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        if (id == null) {
            throw new ServiceException("[IM_AI_FAQ_ID_REQUIRED] FAQ ID 不能为空");
        }
        int deleted = faqMapper.delete(new LambdaQueryWrapper<ImAiFaq>()
                .eq(ImAiFaq::getId, id)
                .eq(ImAiFaq::getTenantId, tenantId));
        guard.record(tenantId, actorId, "im.ai.faq.delete", null, null, false,
                System.currentTimeMillis() - start, "faqId=" + id + ", deleted=" + deleted);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("deleted", deleted);
        return out;
    }

    /** 采纳计数：用户点击推荐 FAQ 时命中次数 +1（仅租户内） */
    public Map<String, Object> faqHit(Long id) {
        String tenantId = support.requirePermission(PERM);
        if (id == null) {
            throw new ServiceException("[IM_AI_FAQ_ID_REQUIRED] FAQ ID 不能为空");
        }
        faqMapper.update(null, new LambdaUpdateWrapper<ImAiFaq>()
                .eq(ImAiFaq::getId, id)
                .eq(ImAiFaq::getTenantId, tenantId)
                .setSql("hit_count = hit_count + 1"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        return out;
    }

    /** 模型辅助起草 FAQ 答案：只在后台编辑时使用，输出需人工保存确认 */
    public Map<String, Object> faqAiDraft(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        String question = trimToNull(str(body.get("question")));
        if (question == null) {
            throw new ServiceException("[IM_AI_FAQ_QUESTION_REQUIRED] 问题不能为空");
        }
        if (question.length() > MAX_QUESTION) {
            question = question.substring(0, MAX_QUESTION);
        }
        String context = trimToNull(str(body.get("context")));
        if (context != null && context.length() > 2000) {
            context = context.substring(0, 2000);
        }
        if (!governance.isEnabled()) {
            throw new ServiceException("[D2_IM_AI_DISABLED] IM AI 原生入口已关闭，请手工维护 FAQ");
        }
        guard.checkRate(actorId, "faq-draft", 10);
        StringBuilder user = new StringBuilder();
        user.append("用户问题：").append(question);
        if (context != null) {
            user.append("\n补充背景：").append(context);
        }
        ImAiTextGenerator.Generated generated = textGenerator.generate(FAQ_DRAFT_SYSTEM_PROMPT, user.toString(),
                correlationId(), 350, 0.3d, true);
        boolean degraded = !generated.live();
        guard.record(tenantId, actorId, "im.ai.faq.ai-draft", null, null, degraded,
                System.currentTimeMillis() - start, "questionLength=" + question.length());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("answer", generated.live() ? generated.text() : "");
        out.put("modelLive", generated.live());
        out.put("degraded", degraded);
        out.put("model", generated.model());
        out.put("message", degraded ? "模型暂不可用，请手工填写答案" : "");
        return out;
    }

    // ============================ 推荐回复 ============================

    /**
     * 基于 FAQ + 已发布知识库文档的推荐回复。
     * 入参 query 为空时取当前会话最近 5 条有效消息作为检索文本（仅本地匹配，不外发模型）。
     */
    public Map<String, Object> recommendReply(String sessionId, String sessionType, String query, Integer limit) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        int size = clamp(limit, 3, 6);
        String queryText = trimToNull(query);
        String type = "group".equalsIgnoreCase(sessionType) ? "group" : "friend";
        if (queryText == null) {
            queryText = buildQueryFromSession(tenantId, actorId, trimToNull(sessionId), type);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("query", truncate(queryText == null ? "" : queryText, 200));
        out.put("items", List.of());
        out.put("faqCandidates", 0);
        out.put("knowledgeCandidates", 0);
        out.put("generatedAt", DATETIME.format(LocalDateTime.now()));
        if (queryText == null) {
            out.put("message", "当前会话消息不足，暂无法推荐回复");
            return out;
        }
        List<String> tokens = tokenize(queryText);
        if (tokens.isEmpty()) {
            out.put("message", "未提取到有效关键词，请补充更具体的描述");
            return out;
        }
        List<Candidate> candidates = new ArrayList<>();
        int faqCount = scoreFaqs(tenantId, tokens, candidates);
        int docCount = scoreKnowledge(tenantId, tokens, candidates);
        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed()
                .thenComparing(Comparator.comparingInt(Candidate::priority).reversed())
                .thenComparing(Comparator.comparingInt(Candidate::hits).reversed())
                .thenComparing(Candidate::id, Comparator.nullsLast(Comparator.<Long>reverseOrder())));
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < Math.min(size, candidates.size()); i++) {
            Candidate c = candidates.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", c.type());
            item.put("id", c.id());
            item.put("title", c.title());
            item.put("answer", truncateAnswer(c.answer(), c.type()));
            item.put("score", Math.round(c.score() * 100.0d) / 100.0d);
            if (c.keywords() != null) {
                item.put("keywords", c.keywords());
            }
            items.add(item);
        }
        out.put("items", items);
        out.put("faqCandidates", faqCount);
        out.put("knowledgeCandidates", docCount);
        guard.record(tenantId, actorId, "im.ai.recommend.reply", trimToNull(sessionId), type, false,
                System.currentTimeMillis() - start,
                "tokens=" + tokens.size() + ", items=" + items.size());
        return out;
    }

    // ============================ 匹配与分词 ============================

    /** 从当前会话最近消息拼出检索文本（通过委派 im.context，保持事实单一来源） */
    @SuppressWarnings("unchecked")
    private String buildQueryFromSession(String tenantId, Long actorId, String sessionId, String sessionType) {
        if (sessionId == null) {
            return null;
        }
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("sessionId", sessionId);
        args.put("sessionType", sessionType);
        args.put("limit", 10);
        Map<String, Object> delegated = support.delegate("im.context", tenantId, actorId, args);
        Object raw = delegated == null ? null : delegated.get("messages");
        if (!(raw instanceof List<?> list)) {
            return null;
        }
        List<String> contents = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> msg)) {
                continue;
            }
            Map<String, Object> m = (Map<String, Object>) msg;
            String content = trimToNull(str(m.get("content")));
            if (content == null) {
                continue;
            }
            // 去掉 HTML 标签后只保留文本正文
            content = content.replaceAll("<[^>]+>", " ").trim();
            if (!content.isEmpty()) {
                contents.add(content);
            }
        }
        if (contents.isEmpty()) {
            return null;
        }
        int from = Math.max(0, contents.size() - 5);
        String joined = String.join(" ", contents.subList(from, contents.size())).trim();
        return joined.isEmpty() ? null : joined;
    }

    /** 给启用中的 FAQ 打分，返回参与打分的 FAQ 数量 */
    private int scoreFaqs(String tenantId, List<String> tokens, List<Candidate> out) {
        List<ImAiFaq> faqs = faqMapper.selectList(new LambdaQueryWrapper<ImAiFaq>()
                .eq(ImAiFaq::getTenantId, tenantId)
                .eq(ImAiFaq::getEnabled, 1)
                .last("LIMIT 300"));
        int matched = 0;
        double base = tokens.size() * 3.0d;
        for (ImAiFaq faq : faqs) {
            String q = lower(faq.getQuestion());
            String k = lower(faq.getKeywords());
            String a = lower(faq.getAnswer());
            double raw = 0;
            for (String token : tokens) {
                if (q.contains(token)) {
                    raw += 3;
                }
                if (k != null && !k.isEmpty() && k.contains(token)) {
                    raw += 4;
                }
                if (a != null && !a.isEmpty() && a.contains(token)) {
                    raw += 1;
                }
            }
            if (raw <= 0) {
                continue;
            }
            double score = Math.min(1.0d, raw / base);
            if (score < MIN_SCORE) {
                continue;
            }
            matched++;
            out.add(new Candidate("FAQ", faq.getId(), faq.getQuestion(), faq.getAnswer(),
                    score, faq.getKeywords(), 1, faq.getHitCount() == null ? 0 : faq.getHitCount()));
        }
        return matched;
    }

    /** 给已发布且未过期的知识库文档打分，返回参与打分的文档数量 */
    private int scoreKnowledge(String tenantId, List<String> tokens, List<Candidate> out) {
        List<SysKnowledgeDoc> docs = knowledgeDocMapper.selectList(new LambdaQueryWrapper<SysKnowledgeDoc>()
                .eq(SysKnowledgeDoc::getTenantId, tenantId)
                .eq(SysKnowledgeDoc::getStatus, "PUBLISHED")
                .orderByDesc(SysKnowledgeDoc::getDocId)
                .last("LIMIT 100"));
        LocalDateTime now = LocalDateTime.now();
        int matched = 0;
        double base = tokens.size() * 3.0d;
        for (SysKnowledgeDoc doc : docs) {
            if (doc.getExpiresAt() != null && !doc.getExpiresAt().isAfter(now)) {
                continue;
            }
            String title = lower(doc.getTitle());
            String content = doc.getContent() == null ? "" : doc.getContent();
            String body = lower(content.length() > MAX_CONTENT_SCAN
                    ? content.substring(0, MAX_CONTENT_SCAN) : content);
            double raw = 0;
            for (String token : tokens) {
                if (title != null && title.contains(token)) {
                    raw += 4;
                }
                if (body.contains(token)) {
                    raw += 1;
                }
            }
            if (raw <= 0) {
                continue;
            }
            double score = Math.min(0.95d, raw / base);
            if (score < MIN_SCORE) {
                continue;
            }
            matched++;
            String answer = snippetOf(content, tokens, 160);
            out.add(new Candidate("KNOWLEDGE", doc.getDocId(), doc.getTitle(), answer, score, null, 0, 0));
        }
        return matched;
    }

    /**
     * 中文按二元组、英文/数字按整词切分。
     * 20261227-chenweihua：二元组在不引入分词组件的前提下对中文短句召回稳定，避免单字噪声。
     */
    static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        LinkedHashSet<String> tokens = new LinkedHashSet<>();
        StringBuilder cjk = new StringBuilder();
        StringBuilder latin = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            if (ch >= 0x4E00 && ch <= 0x9FFF) {
                flushLatin(latin, tokens);
                cjk.append(ch);
            } else if (Character.isLetterOrDigit(ch)) {
                flushCjk(cjk, tokens);
                latin.append(ch);
            } else {
                flushLatin(latin, tokens);
                flushCjk(cjk, tokens);
            }
            if (tokens.size() >= MAX_TOKENS) {
                break;
            }
        }
        flushLatin(latin, tokens);
        flushCjk(cjk, tokens);
        List<String> out = new ArrayList<>(tokens);
        return out.size() > MAX_TOKENS ? out.subList(0, MAX_TOKENS) : out;
    }

    private static void flushLatin(StringBuilder latin, LinkedHashSet<String> tokens) {
        if (latin.length() >= 2) {
            tokens.add(latin.toString());
        }
        latin.setLength(0);
    }

    private static void flushCjk(StringBuilder cjk, LinkedHashSet<String> tokens) {
        int len = cjk.length();
        if (len >= 2) {
            // 连续中文生成相邻二元组；整段 ≤ 4 字时额外加入整段，提升短语命中
            if (len <= 4) {
                tokens.add(cjk.toString());
            }
            for (int i = 0; i + 1 < len; i++) {
                tokens.add(cjk.substring(i, i + 2));
            }
        }
        cjk.setLength(0);
    }

    /** 知识库文档摘录：优先围绕首个命中词截取窗口，避免开头与问题无关 */
    private static String snippetOf(String content, List<String> tokens, int maxLength) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String cleaned = content.replaceAll("\\s+", " ").trim();
        String lower = cleaned.toLowerCase(Locale.ROOT);
        int firstHit = -1;
        for (String token : tokens) {
            int idx = lower.indexOf(token);
            if (idx >= 0 && (firstHit < 0 || idx < firstHit)) {
                firstHit = idx;
            }
        }
        int start = firstHit > 60 ? firstHit - 40 : 0;
        int end = Math.min(cleaned.length(), start + maxLength);
        String snippet = cleaned.substring(start, end);
        if (start > 0) {
            snippet = "…" + snippet;
        }
        if (end < cleaned.length()) {
            snippet = snippet + "…";
        }
        return snippet;
    }

    private static Map<String, Object> viewFaq(ImAiFaq row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.getId());
        item.put("question", row.getQuestion());
        item.put("answer", row.getAnswer());
        item.put("keywords", row.getKeywords());
        item.put("category", row.getCategory());
        item.put("enabled", row.getEnabled() != null && row.getEnabled() == 1);
        item.put("hitCount", row.getHitCount() == null ? 0 : row.getHitCount());
        item.put("updatedAt", row.getUpdatedAt() == null ? null : DATETIME.format(row.getUpdatedAt()));
        return item;
    }

    private static String truncateAnswer(String answer, String type) {
        if (answer == null) {
            return "";
        }
        int max = "FAQ".equals(type) ? MAX_ANSWER_LIST : 2000;
        return answer.length() <= max ? answer : answer.substring(0, max);
    }

    private static String correlationId() {
        String trace = MDC.get("traceId");
        return trace == null || trace.isBlank() ? UUID.randomUUID().toString() : trace;
    }

    private static String lower(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        String oneLine = value.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max) + "…";
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Long lng(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean bool(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String text = String.valueOf(value).trim().toLowerCase();
        if ("true".equals(text) || "1".equals(text)) {
            return true;
        }
        if ("false".equals(text) || "0".equals(text)) {
            return false;
        }
        return defaultValue;
    }

    private static int clamp(Integer value, int defaultValue, int max) {
        int v = value == null ? defaultValue : value;
        return Math.max(1, Math.min(v, max));
    }

    /** 推荐候选（内部排序结构） */
    private record Candidate(String type, Long id, String title, String answer, double score,
                             String keywords, int priority, int hits) {
    }
}
