package org.flowengine.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.ImAiFaq;
import org.flowengine.system.domain.SysKnowledgeDoc;
import org.flowengine.system.mapper.ImAiFaqMapper;
import org.flowengine.system.mapper.SysKnowledgeDocMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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

    // ---- FAQ 起草性能治理（SLO p95<=500ms / p99<=1500ms）：缓存 + 在途合并 + 有界等待 + 后台有界线程池 ----
    /** 请求线程等待后台模型结果的最长时间（毫秒）；超时即返回 pending 供客户端重试，保证请求耗时可控。 */
    private static final long FAQ_DRAFT_WAIT_MS = 250L;
    /** 已生成草稿缓存 TTL（秒）：相同问题+背景 24h 内复用，避免重复消耗模型配额。 */
    private static final long FAQ_DRAFT_CACHE_TTL_SECONDS = 86400L;
    /** 降级结果短缓存 TTL（秒）：模型不可用时短时间内复用降级结论，避免重试风暴反复占用限流额度。 */
    private static final long FAQ_DRAFT_DEGRADED_TTL_SECONDS = 20L;
    /** pending 响应的建议重试间隔（毫秒）。 */
    private static final long FAQ_DRAFT_RETRY_AFTER_MS = 500L;
    private static final String FAQ_DRAFT_CACHE_PREFIX = "im:ai:faq:draft:";
    /** 提示词/模型变更导致草稿口径变化时递增，旧缓存自动失效。 */
    private static final String FAQ_DRAFT_PROMPT_VERSION = "v1";
    private static final ObjectMapper DRAFT_CACHE_JSON = new ObjectMapper();

    /** 后台在途生成任务：同租户同问题+背景的并发请求合并为一次模型调用。 */
    private final Map<String, CompletableFuture<ImAiTextGenerator.Generated>> draftInFlight = new ConcurrentHashMap<>();
    /** 有界后台生成线程池：队列满时快速拒绝并降级，不占用请求线程。 */
    private final ExecutorService draftExecutor = new ThreadPoolExecutor(2, 4, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(64), r -> {
                Thread t = new Thread(r, "im-faq-draft");
                t.setDaemon(true);
                return t;
            }, new ThreadPoolExecutor.AbortPolicy());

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
        return decorate(out, faqReadRefs(), !items.isEmpty(),
                items.isEmpty() ? "暂无 FAQ 数据，可新增常见问答" : null);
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
        return decorate(out, faqWriteRefs(), true, null);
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
        return decorate(out, faqWriteRefs(), deleted > 0, deleted > 0 ? null : "FAQ 不存在或已删除");
    }

    /** 采纳计数：用户点击推荐 FAQ 时命中次数 +1（仅租户内） */
    public Map<String, Object> faqHit(Long id) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        if (id == null) {
            throw new ServiceException("[IM_AI_FAQ_ID_REQUIRED] FAQ ID 不能为空");
        }
        int updated = faqMapper.update(null, new LambdaUpdateWrapper<ImAiFaq>()
                .eq(ImAiFaq::getId, id)
                .eq(ImAiFaq::getTenantId, tenantId)
                .setSql("hit_count = hit_count + 1"));
        // 审计留痕：L1 轻量写同样必须可追溯（记录是否命中到真实记录，0 行不伪装成功）
        guard.record(tenantId, actorId, "im.ai.faq.hit", null, null, updated <= 0,
                System.currentTimeMillis() - start, "faqId=" + id + ", updated=" + updated);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("updated", updated);
        return decorate(out, faqWriteRefs(), updated > 0, updated > 0 ? null : "FAQ 不存在或已删除");
    }

    /**
     * 模型辅助起草 FAQ 答案：只在后台编辑时使用，输出需人工保存确认。
     *
     * <p>2026-12-28 性能治理（SLO p95<=500ms / p99<=1500ms）：模型单次生成需 2~4s，不能再让请求线程阻塞等待。
     * 1) 相同租户+问题+背景的结果写入缓存（24h），命中直接毫秒级返回；
     * 2) 未命中时提交后台有界线程池生成，同一问题+背景的并发请求合并为一次模型调用（in-flight 去重）；
     * 3) 请求线程最多等待 {@link #FAQ_DRAFT_WAIT_MS}ms：完成即返回真实结果，未完成快速返回 pending 响应（带
     *    {@code pending=true / retryAfterMs}），客户端重试即可命中缓存或继续等待；
     * 4) 限流只在真正触发一次新的模型生成时计数，缓存命中与 pending 轮询不消耗模型限流额度。</p>
     */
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
        String cacheKey = FAQ_DRAFT_CACHE_PREFIX + tenantId + ":" + sha256Hex(
                question + "\u0001" + (context == null ? "" : context) + "\u0001" + FAQ_DRAFT_PROMPT_VERSION);
        // 1) 结果缓存命中：直接复用已生成草稿（含短缓存内的降级结论）
        ImAiTextGenerator.Generated cached = readDraftCache(cacheKey);
        if (cached != null) {
            guard.record(tenantId, actorId, "im.ai.faq.ai-draft", null, null, !cached.live(),
                    System.currentTimeMillis() - start, "questionLength=" + question.length() + ",phase=cache");
            return faqDraftResult(cached);
        }
        // 2) 未命中：提交或复用后台在途任务
        CompletableFuture<ImAiTextGenerator.Generated> created = new CompletableFuture<>();
        CompletableFuture<ImAiTextGenerator.Generated> existing = draftInFlight.putIfAbsent(cacheKey, created);
        CompletableFuture<ImAiTextGenerator.Generated> future;
        if (existing != null) {
            future = existing;
        } else {
            future = created;
            StringBuilder user = new StringBuilder();
            user.append("用户问题：").append(question);
            if (context != null) {
                user.append("\n补充背景：").append(context);
            }
            try {
                // 只有真正触发一次新的模型生成才占用限流额度
                guard.checkRate(actorId, "faq-draft", 10);
                String token = currentToken();
                String corr = correlationId();
                String userText = user.toString();
                draftExecutor.execute(() -> runDraftAsync(created, cacheKey, tenantId, token, corr, userText));
            } catch (RejectedExecutionException busy) {
                draftInFlight.remove(cacheKey, created);
                created.completeExceptionally(busy);
                guard.record(tenantId, actorId, "im.ai.faq.ai-draft", null, null, true,
                        System.currentTimeMillis() - start, "questionLength=" + question.length() + ",phase=rejected");
                return faqDraftResult(new ImAiTextGenerator.Generated(false, "", Map.of("error", "queue_full")));
            } catch (RuntimeException ex) {
                draftInFlight.remove(cacheKey, created);
                created.completeExceptionally(ex);
                throw ex;
            }
        }
        // 3) 有界等待：拿到结果即返回，超时返回 pending
        ImAiTextGenerator.Generated done = null;
        try {
            done = future.get(FAQ_DRAFT_WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException te) {
            done = null;
        } catch (ExecutionException ee) {
            Throwable cause = ee.getCause();
            if (cause instanceof ServiceException se) {
                throw se;
            }
            done = new ImAiTextGenerator.Generated(false, "",
                    Map.of("error", cause == null ? "async_error" : String.valueOf(cause.getMessage())));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            done = null;
        }
        if (done != null) {
            boolean degraded = !done.live();
            guard.record(tenantId, actorId, "im.ai.faq.ai-draft", null, null, degraded,
                    System.currentTimeMillis() - start, "questionLength=" + question.length() + ",phase=completed");
            return faqDraftResult(done);
        }
        guard.record(tenantId, actorId, "im.ai.faq.ai-draft", null, null, false,
                System.currentTimeMillis() - start, "questionLength=" + question.length() + ",phase=pending");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("answer", "");
        out.put("modelLive", false);
        out.put("degraded", false);
        out.put("model", Map.of());
        out.put("message", "AI 正在生成中，请稍候重试获取");
        out.put("pending", true);
        out.put("retryAfterMs", FAQ_DRAFT_RETRY_AFTER_MS);
        return decorate(out, faqWriteRefs(), false, "AI 正在生成中，请稍候重试获取");
    }

    /** 将模型生成结果映射为 im.faq.draft 输出（字段与 output_schema 对齐）。 */
    private static Map<String, Object> faqDraftResult(ImAiTextGenerator.Generated generated) {
        boolean degraded = !generated.live();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("answer", generated.live() ? generated.text() : "");
        out.put("modelLive", generated.live());
        out.put("degraded", degraded);
        out.put("model", generated.model());
        out.put("message", degraded ? "模型暂不可用，请手工填写答案" : "");
        boolean ready = generated.live() && !degraded;
        return decorate(out, faqWriteRefs(), ready,
                ready ? null : "模型暂不可用，已降级为人工起草，请手工填写答案后保存");
    }

    /** 后台线程执行模型生成：传递租户上下文与已鉴权身份，完成后写缓存并通知等待方。 */
    private void runDraftAsync(CompletableFuture<ImAiTextGenerator.Generated> future, String cacheKey,
                               String tenantId, String token, String corr, String userText) {
        try {
            LoginUser principal = null;
            if (token != null && !token.isBlank()) {
                try {
                    principal = LoginHelper.getLoginUser(token);
                } catch (Exception ignore) {
                    principal = null;
                }
            }
            final LoginUser bound = principal;
            ImAiTextGenerator.Generated result = TenantHelper.dynamic(tenantId, () ->
                    ModelGatewayActionService.withAsyncPrincipal(bound, () ->
                            textGenerator.generate(FAQ_DRAFT_SYSTEM_PROMPT, userText, corr, 350, 0.3d, true)));
            if (result == null) {
                result = new ImAiTextGenerator.Generated(false, "", Map.of("error", "empty_result"));
            }
            // 真实产出缓存 24h；降级结果只做 20s 短缓存避免重试风暴，模型恢复后会自动重新生成
            writeDraftCache(cacheKey, result,
                    result.live() ? FAQ_DRAFT_CACHE_TTL_SECONDS : FAQ_DRAFT_DEGRADED_TTL_SECONDS);
            future.complete(result);
        } catch (Throwable ex) {
            future.complete(new ImAiTextGenerator.Generated(false, "",
                    Map.of("error", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage())));
        } finally {
            draftInFlight.remove(cacheKey, future);
        }
    }

    @SuppressWarnings("unchecked")
    private static ImAiTextGenerator.Generated readDraftCache(String cacheKey) {
        try {
            Object raw = RedisUtils.getCacheObject(cacheKey);
            if (!(raw instanceof String json) || json.isBlank()) {
                return null;
            }
            Map<String, Object> map = DRAFT_CACHE_JSON.readValue(json, Map.class);
            Map<String, Object> model = new LinkedHashMap<>();
            if (map.get("model") instanceof Map<?, ?> mm) {
                mm.forEach((k, v) -> {
                    if (k != null) {
                        model.put(String.valueOf(k), v);
                    }
                });
            }
            if (Boolean.FALSE.equals(map.get("live"))) {
                return new ImAiTextGenerator.Generated(false, "", model);
            }
            Object answer = map.get("answer");
            if (!(answer instanceof String text) || text.isBlank()) {
                return null;
            }
            return new ImAiTextGenerator.Generated(true, text, model);
        } catch (Exception ex) {
            return null;
        }
    }

    private static void writeDraftCache(String cacheKey, ImAiTextGenerator.Generated generated, long ttlSeconds) {
        try {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("live", generated.live());
            value.put("answer", generated.text());
            value.put("model", generated.model() == null ? Map.of() : new LinkedHashMap<>(generated.model()));
            RedisUtils.setCacheObject(cacheKey, DRAFT_CACHE_JSON.writeValueAsString(value),
                    ttlSeconds, TimeUnit.SECONDS);
        } catch (Exception ignore) {
            // 缓存写失败不影响本次结果返回
        }
    }

    private static String currentToken() {
        try {
            return StpUtil.getTokenValue();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return Integer.toHexString(text.hashCode());
        }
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
            out.put("count", 0);
            return decorate(out, recommendRefs(), false, "当前会话消息不足，暂无法推荐回复，可手工回复");
        }
        List<String> tokens = tokenize(queryText);
        if (tokens.isEmpty()) {
            out.put("message", "未提取到有效关键词，请补充更具体的描述");
            out.put("count", 0);
            return decorate(out, recommendRefs(), false, "未提取到有效关键词，请补充更具体的描述");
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
        out.put("count", items.size());
        out.put("faqCandidates", faqCount);
        out.put("knowledgeCandidates", docCount);
        guard.record(tenantId, actorId, "im.ai.recommend.reply", trimToNull(sessionId), type, false,
                System.currentTimeMillis() - start,
                "tokens=" + tokens.size() + ", items=" + items.size());
        return decorate(out, recommendRefs(), !items.isEmpty(),
                items.isEmpty() ? "暂无匹配的推荐回复，可手工回复或补充 FAQ" : null);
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

    // ============================ 结果增强（sourceRefs / dataReady / notice） ============================

    private static Map<String, Object> objectRef(String id, String title, String metricKey) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("type", "object");
        ref.put("id", id);
        ref.put("title", title);
        ref.put("route", "/wecom");
        if (metricKey != null) {
            ref.put("metricKey", metricKey);
        }
        return ref;
    }

    private static Map<String, Object> tableRef(String table) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("type", "table");
        ref.put("id", table);
        ref.put("title", table);
        ref.put("route", "/wecom");
        return ref;
    }

    /** 统一补齐来源引用、数据就绪标记与提示；dataReady=false 时 notice 必须非空。 */
    private static Map<String, Object> decorate(Map<String, Object> out, List<Map<String, Object>> sourceRefs,
                                                boolean dataReady, String notice) {
        String finalNotice = notice;
        if (!dataReady && (finalNotice == null || finalNotice.isBlank())) {
            finalNotice = "暂无数据，可前往经典页面查看或稍后重试";
        }
        out.put("sourceRefs", sourceRefs);
        out.put("dataReady", dataReady);
        out.put("notice", finalNotice);
        return out;
    }

    private static List<Map<String, Object>> faqReadRefs() {
        return List.of(objectRef("ImAiFaq", "IM AI 推荐回复知识库", "im.ai.faq.hit_count"),
                tableRef("im_ai_faq"));
    }

    private static List<Map<String, Object>> faqWriteRefs() {
        return List.of(objectRef("ImAiFaq", "IM AI 推荐回复知识库", null), tableRef("im_ai_faq"));
    }

    private static List<Map<String, Object>> recommendRefs() {
        return List.of(objectRef("ImAiFaq", "IM AI 推荐回复知识库", "im.ai.faq.hit_count"),
                objectRef("D2ImMessage", "IM 会话与消息", null));
    }

    /** 推荐候选（内部排序结构） */
    private record Candidate(String type, Long id, String title, String answer, double score,
                             String keywords, int priority, int hits) {
    }
}
