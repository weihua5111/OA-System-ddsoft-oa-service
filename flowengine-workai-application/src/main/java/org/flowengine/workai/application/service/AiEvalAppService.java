package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiChatSink;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Agent;
import org.flowengine.workai.domain.model.ai.AiModels.Conversation;
import org.flowengine.workai.domain.model.ai.AiModels.FeedbackCandidate;
import org.flowengine.workai.domain.model.ai.AiModels.Message;
import org.flowengine.workai.domain.model.ai.AiModels.EvalCase;
import org.flowengine.workai.domain.model.ai.AiModels.EvalRun;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/** 评测：按智能体维护用例，逐条或批量以真实发布快照运行并判定通过率，支持固定版本与批次对比。 */
@Service
public class AiEvalAppService {

    private final AiContentRepository repo;
    private final AiChatRepository chatRepo;
    private final AiAgentAppService agentService;
    private final AiChatEngine engine;

    public AiEvalAppService(AiContentRepository repo, AiChatRepository chatRepo, AiAgentAppService agentService,
                            AiChatEngine engine) {
        this.repo = repo;
        this.chatRepo = chatRepo;
        this.agentService = agentService;
        this.engine = engine;
    }

    public List<Map<String, Object>> cases(AiContext ctx, Long agentId) {
        return repo.listEvalCases(ctx.tenantId(), agentId).stream().map(AiEvalAppService::caseView).toList();
    }

    public Map<String, Object> saveCase(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        EvalCase old = id == null ? null : requireCase(tenant, id);
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 80) {
            throw new ServiceException("[AI_EVAL_001] 用例名称不能为空且不超过 80 字");
        }
        Long agentId = AiJson.longVal(body, "agentId");
        if (agentId == null && old != null) {
            agentId = old.agentId();
        }
        if (agentId == null) {
            throw new ServiceException("[AI_EVAL_002] 请选择目标智能体");
        }
        final Long aid = agentId;
        Agent agent = agentService.allAgents(tenant).stream().filter(a -> a.id().equals(aid)).findFirst().orElse(null);
        if (agent == null) {
            throw new ServiceException("[AI_EVAL_003] 目标智能体不存在或已删除");
        }
        String inputText = AiJson.str(body, "inputText", old == null ? "" : old.inputText()).trim();
        if (inputText.isEmpty() || inputText.length() > 2000) {
            throw new ServiceException("[AI_EVAL_004] 输入问题不能为空且不超过 2000 字");
        }
        String expected = AiJson.str(body, "expectedText", old == null ? "" : old.expectedText()).trim();
        if (expected.length() > 1000) {
            throw new ServiceException("[AI_EVAL_005] 期望内容不能超过 1000 字");
        }
        String matchMode = AiJson.trimStr(body, "matchMode").toUpperCase(Locale.ROOT);
        if (matchMode.isEmpty()) {
            matchMode = old == null ? "CONTAINS" : old.matchMode();
        }
        if (!List.of("CONTAINS", "NOT_CONTAINS").contains(matchMode)) {
            throw new ServiceException("[AI_EVAL_006] 判定方式仅支持 CONTAINS / NOT_CONTAINS");
        }
        boolean enabled = AiJson.boolVal(body, "enabled", old == null || old.enabled());
        EvalCase c = new EvalCase(id, AiRules.truncate(name, 80), agentId, inputText, expected, matchMode, enabled);
        EvalCase saved = old == null ? repo.insertEvalCase(tenant, ctx.userId(), c)
                : (repo.updateEvalCase(tenant, ctx.userId(), c) > 0 ? c : null);
        if (saved == null) {
            throw new ServiceException("[AI_EVAL_007] 用例不存在或已删除");
        }
        return caseView(saved);
    }

    public void deleteCase(AiContext ctx, Long id) {
        if (repo.deleteEvalCase(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_EVAL_007] 用例不存在或已删除");
        }
    }

    /** 点踩反馈候选列表：已存在同 agentId + 同输入用例的标记 converted，避免重复沉淀 */
    public List<Map<String, Object>> feedbackCandidates(AiContext ctx, Long agentId) {
        String tenant = ctx.tenantId();
        List<EvalCase> existing = repo.listEvalCases(tenant, agentId);
        Set<String> fingerprints = new LinkedHashSet<>();
        for (EvalCase c : existing) {
            if (c.inputText() != null) {
                fingerprints.add(c.agentId() + "|" + c.inputText().trim());
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (FeedbackCandidate f : chatRepo.listDownFeedbackCandidates(tenant, agentId, 100)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("messageId", String.valueOf(f.messageId()));
            m.put("conversationId", f.conversationId() == null ? null : String.valueOf(f.conversationId()));
            m.put("agentId", f.agentId() == null ? null : String.valueOf(f.agentId()));
            m.put("question", f.question());
            m.put("answer", AiRules.truncate(f.answer(), 1200));
            m.put("reason", f.reason());
            m.put("createTime", f.createTime());
            boolean convertible = f.agentId() != null && f.question() != null && !f.question().isBlank();
            boolean converted = convertible && fingerprints.contains(f.agentId() + "|" + f.question().trim());
            m.put("convertible", convertible);
            m.put("converted", converted);
            out.add(m);
        }
        return out;
    }

    /** 点踩反馈转评测用例：自动取该回答前的用户提问与所属智能体 */
    public Map<String, Object> convertFeedback(AiContext ctx, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Long messageId = AiJson.longVal(body, "messageId");
        if (messageId == null) {
            throw new ServiceException("[AI_EVAL_014] 请指定要沉淀的反馈消息");
        }
        Message msg = chatRepo.findMessage(tenant, messageId);
        if (msg == null || !"assistant".equalsIgnoreCase(msg.role())
                || !"DOWN".equalsIgnoreCase(msg.feedback() == null ? "" : msg.feedback())) {
            throw new ServiceException("[AI_EVAL_014] 反馈消息不存在或不是点踩反馈");
        }
        Conversation conv = msg.conversationId() == null ? null : chatRepo.findConversation(tenant, msg.conversationId());
        if (conv == null || conv.agentId() == null) {
            throw new ServiceException("[AI_EVAL_015] 无法定位反馈所属智能体");
        }
        Message question = chatRepo.findPreviousUserMessage(tenant, conv.id(), msg.id());
        if (question == null || question.content() == null || question.content().isBlank()) {
            throw new ServiceException("[AI_EVAL_016] 未找到该回答对应的用户提问");
        }
        String expected = AiJson.str(body, "expectedText", "").trim();
        if (expected.length() > 1000) {
            throw new ServiceException("[AI_EVAL_005] 期望内容不能超过 1000 字");
        }
        String matchMode = AiJson.trimStr(body, "matchMode").toUpperCase(Locale.ROOT);
        if (matchMode.isEmpty()) {
            matchMode = "CONTAINS";
        }
        if (!List.of("CONTAINS", "NOT_CONTAINS").contains(matchMode)) {
            throw new ServiceException("[AI_EVAL_006] 判定方式仅支持 CONTAINS / NOT_CONTAINS");
        }
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty()) {
            name = "差评沉淀：" + AiRules.truncate(question.content().trim(), 60);
        }
        Map<String, Object> caseBody = new LinkedHashMap<>();
        caseBody.put("name", name);
        caseBody.put("agentId", String.valueOf(conv.agentId()));
        caseBody.put("inputText", question.content());
        caseBody.put("expectedText", expected);
        caseBody.put("matchMode", matchMode);
        caseBody.put("enabled", true);
        return saveCase(ctx, null, caseBody);
    }

    public Map<String, Object> runCase(AiContext ctx, Long caseId) {
        return runCase(ctx, caseId, null);
    }

    public Map<String, Object> runCase(AiContext ctx, Long caseId, Long versionId) {
        String tenant = ctx.tenantId();
        EvalCase c = requireCase(tenant, caseId);
        AiAgentAppService.PublishedAgent pa = resolveAgent(tenant, c.agentId(), versionId);
        String batchId = String.valueOf(AiIds.next());
        Map<String, Object> one = executeCase(ctx, c, pa, batchId);
        one.put("batchId", batchId);
        return one;
    }

    public Map<String, Object> runAll(AiContext ctx, Long agentId) {
        return runAll(ctx, agentId, null);
    }

    public Map<String, Object> runAll(AiContext ctx, Long agentId, Long versionId) {
        String tenant = ctx.tenantId();
        List<EvalCase> cases = repo.listEvalCases(tenant, agentId).stream().filter(EvalCase::enabled)
                .limit(20).toList();
        if (cases.isEmpty()) {
            throw new ServiceException("[AI_EVAL_010] 没有启用的评测用例");
        }
        Map<Long, AiAgentAppService.PublishedAgent> resolved = new HashMap<>();
        // 评测前先确认目标智能体都有可用对话模型：无模型属于配置问题，整批直接失败提示，不产生大量失败用例记录。
        for (EvalCase c : cases) {
            if (resolved.containsKey(c.agentId())) {
                continue;
            }
            try {
                AiAgentAppService.PublishedAgent pa = resolveAgent(tenant, c.agentId(), versionId);
                resolved.put(c.agentId(), pa);
                if (!engine.hasAvailableModel(tenant, pa.agent().modelId())) {
                    throw new ServiceException("[AI_EVAL_004] 智能体「" + pa.agent().name()
                            + "」未配置可用对话模型，请先在「模型配置」接入并启用模型后再评测");
                }
            } catch (ServiceException e) {
                if (e.getMessage() != null && e.getMessage().startsWith("[AI_EVAL_004]")) {
                    throw e;
                }
                // 目标未发布/下线等由逐用例结果记录，保持原有行为
            } catch (Exception ignore) {
                // 解析异常留给逐用例捕获并记录
            }
        }
        String batchId = String.valueOf(AiIds.next());
        List<Map<String, Object>> results = new ArrayList<>();
        int passed = 0;
        for (EvalCase c : cases) {
            try {
                AiAgentAppService.PublishedAgent pa;
                if (resolved.containsKey(c.agentId())) {
                    pa = resolved.get(c.agentId());
                } else {
                    pa = resolveAgent(tenant, c.agentId(), versionId);
                    resolved.put(c.agentId(), pa);
                }
                if (pa == null) {
                    throw new ServiceException("[AI_EVAL_008] 目标智能体未发布或已下线，无法评测");
                }
                Map<String, Object> one = executeCase(ctx, c, pa, batchId);
                if (Boolean.TRUE.equals(one.get("passed"))) {
                    passed++;
                }
                results.add(one);
            } catch (Exception e) {
                String err = AiRules.truncate(String.valueOf(e.getMessage()), 500);
                EvalRun run = repo.insertEvalRun(tenant, new EvalRun(null, c.id(), c.agentId(), versionId, batchId, null,
                        null, false, BigDecimal.ZERO, 0, 0, err, LocalDateTime.now()));
                results.add(runView(run));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("batchId", batchId);
        out.put("agentVersionId", versionId == null ? null : String.valueOf(versionId));
        out.put("total", cases.size());
        out.put("passed", passed);
        out.put("results", results);
        Long compareAgentId = agentId;
        if (compareAgentId == null) {
            Long firstAgent = cases.get(0).agentId();
            boolean sameAgent = cases.stream().allMatch(c -> firstAgent.equals(c.agentId()));
            compareAgentId = sameAgent ? firstAgent : null;
        }
        if (compareAgentId != null) {
            String previous = previousBatch(tenant, compareAgentId, batchId);
            if (previous != null) {
                try {
                    out.put("comparison", compare(ctx, compareAgentId, previous, batchId));
                } catch (Exception ignore) {
                    // 历史批次不完整时不影响本次评测结果
                }
            }
        }
        return out;
    }

    private String previousBatch(String tenant, Long agentId, String currentBatchId) {
        for (EvalRun r : repo.listEvalRunsByAgent(tenant, agentId, 500)) {
            if (r.batchId() != null && !r.batchId().isBlank() && !currentBatchId.equals(r.batchId())) {
                return r.batchId();
            }
        }
        return null;
    }

    private AiAgentAppService.PublishedAgent resolveAgent(String tenant, Long agentId, Long versionId) {
        if (versionId != null) {
            return agentService.version(tenant, agentId, versionId);
        }
        AiAgentAppService.PublishedAgent pa = agentService.published(tenant, agentId);
        if (pa == null) {
            throw new ServiceException("[AI_EVAL_008] 目标智能体未发布或已下线，无法评测");
        }
        return pa;
    }

    private Map<String, Object> executeCase(AiContext ctx, EvalCase c, AiAgentAppService.PublishedAgent pa,
                                            String batchId) {
        String tenant = ctx.tenantId();
        long t0 = System.currentTimeMillis();
        AiChatEngine.ChatResult r = engine.chat(ctx, pa.agent(), pa.versionId(), null, null, List.of(), c.inputText(),
                null, "EVAL", null, AiChatSink.silent());
        int dur = (int) (System.currentTimeMillis() - t0);
        String answer = r.content() == null ? "" : r.content();
        boolean passed;
        if (c.expectedText() == null || c.expectedText().isBlank()) {
            passed = "SUCCESS".equals(r.status());
        } else if ("NOT_CONTAINS".equalsIgnoreCase(c.matchMode())) {
            passed = !evalContains(answer, c.expectedText()) && "SUCCESS".equals(r.status());
        } else {
            passed = evalContains(answer, c.expectedText()) && "SUCCESS".equals(r.status());
        }
        String err = r.error();
        if (!passed && err == null) {
            err = "未匹配期望：" + (c.matchMode() == null ? "CONTAINS" : c.matchMode()) + " " + c.expectedText();
        }
        EvalRun run = repo.insertEvalRun(tenant, new EvalRun(null, c.id(), c.agentId(), pa.versionId(), batchId,
                r.runId(), AiRules.truncate(answer, 4000), passed, BigDecimal.valueOf(passed ? 100 : 0), dur,
                r.totalTokens(), AiRules.truncate(err, 500), LocalDateTime.now()));
        return runView(run);
    }

    public List<Map<String, Object>> runs(AiContext ctx, Long caseId) {
        return repo.listEvalRuns(ctx.tenantId(), caseId, 100).stream().map(AiEvalAppService::runView).toList();
    }

    /** 最近的批量回归批次列表（同一 batchId 汇总） */
    public List<Map<String, Object>> batches(AiContext ctx, Long agentId) {
        List<EvalRun> runs = repo.listEvalRunsByAgent(ctx.tenantId(), agentId, 500);
        Map<String, List<EvalRun>> grouped = new LinkedHashMap<>();
        for (EvalRun r : runs) {
            if (r.batchId() != null && !r.batchId().isBlank()) {
                grouped.computeIfAbsent(r.batchId(), k -> new ArrayList<>()).add(r);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, List<EvalRun>> e : grouped.entrySet()) {
            List<EvalRun> list = e.getValue();
            out.add(batchSummary(e.getKey(), list));
            if (out.size() >= 20) {
                break;
            }
        }
        return out;
    }

    /** 版本对比：比较两个批量回归批次的通过率、平均耗时与 Token 消耗，并逐用例列出差异 */
    public Map<String, Object> compare(AiContext ctx, Long agentId, String batchA, String batchB) {
        if (batchA == null || batchA.isBlank() || batchB == null || batchB.isBlank()) {
            throw new ServiceException("[AI_EVAL_011] 请选择要对比的两个评测批次");
        }
        if (batchA.equals(batchB)) {
            throw new ServiceException("[AI_EVAL_012] 请选择两个不同的评测批次");
        }
        String tenant = ctx.tenantId();
        List<EvalRun> all = repo.listEvalRunsByAgent(tenant, agentId, 1000);
        List<EvalRun> listA = new ArrayList<>();
        List<EvalRun> listB = new ArrayList<>();
        for (EvalRun r : all) {
            if (batchA.equals(r.batchId()) && listA.size() < 50) {
                listA.add(r);
            } else if (batchB.equals(r.batchId()) && listB.size() < 50) {
                listB.add(r);
            }
        }
        if (listA.isEmpty() || listB.isEmpty()) {
            throw new ServiceException("[AI_EVAL_013] 所选批次不存在或已过期清理");
        }
        Map<Long, EvalRun> mapA = latestByCase(listA);
        Map<Long, EvalRun> mapB = latestByCase(listB);
        Map<Long, String> names = new HashMap<>();
        for (EvalCase c : repo.listEvalCases(tenant, agentId)) {
            names.put(c.id(), c.name());
        }
        Set<Long> caseIds = new LinkedHashSet<>(mapA.keySet());
        caseIds.addAll(mapB.keySet());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Long cid : caseIds) {
            EvalRun a = mapA.get(cid);
            EvalRun b = mapB.get(cid);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("caseId", String.valueOf(cid));
            row.put("caseName", names.getOrDefault(cid, "用例 " + cid));
            row.put("passedA", a != null && a.passed());
            row.put("passedB", b != null && b.passed());
            row.put("durationA", a == null ? 0 : a.durationMs());
            row.put("durationB", b == null ? 0 : b.durationMs());
            row.put("tokensA", a == null ? 0 : a.totalTokens());
            row.put("tokensB", b == null ? 0 : b.totalTokens());
            row.put("changed", a == null || b == null || a.passed() != b.passed());
            rows.add(row);
        }
        Map<String, Object> sumA = batchSummary(batchA, listA);
        Map<String, Object> sumB = batchSummary(batchB, listB);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("batchA", sumA);
        out.put("batchB", sumB);
        out.put("passRateDelta", numDelta(sumB.get("passRate"), sumA.get("passRate")));
        out.put("avgDurationDelta", numDelta(sumB.get("avgDurationMs"), sumA.get("avgDurationMs")));
        out.put("totalTokensDelta", numDelta(sumB.get("totalTokens"), sumA.get("totalTokens")));
        out.put("rows", rows);
        return out;
    }

    private static Map<Long, EvalRun> latestByCase(List<EvalRun> runs) {
        Map<Long, EvalRun> out = new LinkedHashMap<>();
        for (EvalRun r : runs) {
            out.putIfAbsent(r.caseId(), r);
        }
        return out;
    }

    private static double numDelta(Object after, Object before) {
        double a = after instanceof Number n ? n.doubleValue() : 0;
        double b = before instanceof Number n ? n.doubleValue() : 0;
        return Math.round((a - b) * 100.0) / 100.0;
    }

    private static Map<String, Object> batchSummary(String batchId, List<EvalRun> list) {
        int passed = 0;
        int dur = 0;
        int tokens = 0;
        Long versionId = null;
        LocalDateTime time = null;
        for (EvalRun r : list) {
            if (r.passed()) {
                passed++;
            }
            dur += r.durationMs();
            tokens += r.totalTokens();
            if (versionId == null) {
                versionId = r.agentVersionId();
            }
            if (r.createTime() != null && (time == null || r.createTime().isAfter(time))) {
                time = r.createTime();
            }
        }
        int total = list.size();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("batchId", batchId);
        m.put("agentVersionId", versionId == null ? null : String.valueOf(versionId));
        m.put("total", total);
        m.put("passed", passed);
        m.put("passRate", total == 0 ? 0.0 : Math.round(passed * 1000.0 / total) / 10.0);
        m.put("avgDurationMs", total == 0 ? 0 : Math.round((double) dur / total));
        m.put("totalTokens", tokens);
        m.put("createTime", time);
        return m;
    }

    private EvalCase requireCase(String tenant, Long id) {
        EvalCase c = repo.findEvalCase(tenant, id);
        if (c == null) {
            throw new ServiceException("[AI_EVAL_007] 用例不存在或已删除");
        }
        return c;
    }

    static Map<String, Object> caseView(EvalCase c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(c.id()));
        m.put("name", c.name());
        m.put("agentId", String.valueOf(c.agentId()));
        m.put("inputText", c.inputText());
        m.put("expectedText", c.expectedText());
        m.put("matchMode", c.matchMode());
        m.put("enabled", c.enabled());
        return m;
    }

    static Map<String, Object> runView(EvalRun r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(r.id()));
        m.put("caseId", String.valueOf(r.caseId()));
        m.put("agentId", r.agentId() == null ? null : String.valueOf(r.agentId()));
        m.put("agentVersionId", r.agentVersionId() == null ? null : String.valueOf(r.agentVersionId()));
        m.put("batchId", r.batchId());
        m.put("runId", r.runId() == null ? null : String.valueOf(r.runId()));
        m.put("answer", r.answer());
        m.put("passed", r.passed());
        m.put("score", r.score());
        m.put("durationMs", r.durationMs());
        m.put("totalTokens", r.totalTokens());
        m.put("errorMessage", r.errorMessage());
        m.put("createTime", r.createTime());
        return m;
    }

    private static final Pattern CN_NUMBER = Pattern.compile("[零〇一二两三四五六七八九十百千万]+");

    /** 评测文本归一化：全角数字、千分位、空白与中文数字与阿拉伯数字等价，避免模型表述差异造成误判。 */
    private static boolean evalContains(String answer, String expected) {
        return normalizeEvalText(answer).contains(normalizeEvalText(expected));
    }

    private static String normalizeEvalText(String text) {
        if (text == null) return "";
        StringBuilder half = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= '０' && ch <= '９') ch = (char) ('0' + (ch - '０'));
            half.append(ch);
        }
        String compact = half.toString().replaceAll("(?<=\\d)[,，](?=\\d)", "").replaceAll("\\s+", "");
        Matcher matcher = CN_NUMBER.matcher(compact);
        StringBuilder out = new StringBuilder(compact.length());
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(String.valueOf(cnToLong(matcher.group()))));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static long cnToLong(String s) {
        long total = 0;
        long section = 0;
        int digit = 0;
        boolean hasDigit = false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            int d = switch (ch) {
                case '零', '〇' -> 0;
                case '一' -> 1;
                case '二', '两' -> 2;
                case '三' -> 3;
                case '四' -> 4;
                case '五' -> 5;
                case '六' -> 6;
                case '七' -> 7;
                case '八' -> 8;
                case '九' -> 9;
                default -> -1;
            };
            if (d >= 0) {
                digit = d;
                hasDigit = true;
                continue;
            }
            if (ch == '万') {
                section += hasDigit ? digit : 0;
                total += (section == 0 ? 1 : section) * 10000L;
                section = 0;
            } else {
                long unit = ch == '十' ? 10L : ch == '百' ? 100L : 1000L;
                section += (hasDigit && digit != 0 ? digit : 1) * unit;
            }
            digit = 0;
            hasDigit = false;
        }
        return total + section + (hasDigit ? digit : 0);
    }
}
