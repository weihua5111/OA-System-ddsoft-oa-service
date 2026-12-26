package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.service.D2BusinessDelegate;
import org.flowengine.system.service.D2ImActionPort;
import org.flowengine.system.service.ImAiNativeActionPort;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * IM AI 原生能力实现（D2-06-02 / D2-06-03）。
 * 依赖：D2ActionSupport、D2BusinessDelegate、D2ImActionPort。
 * 被依赖：ImAiNativeGovernanceController、ImAiNativeActionExtension。
 * 约束：口径与规则唯一来源为 spec/ontology；事实只来自 IM 领域服务，绝不自动外发消息。
 */
@Service
@RequiredArgsConstructor
public class ImAiNativeActionService implements ImAiNativeActionPort {

    private static final String PERM = "portal:layout:query";
    private static final String RULE_TODO = "im.todo.extraction";
    private static final String RULE_SENSITIVE = "im.sensitive.block";
    private static final String RULE_NO_AUTO_SEND = "im.reply.no_auto_send";
    private static final String METRIC_MESSAGE_COUNT = "im.conversation.message_count";
    private static final String METRIC_DRAFT_COUNT = "im.reply.draft.count";
    private static final String METRIC_INTERCEPT = "im.sensitive.intercept_count";
    private static final String SOURCE = "ImMessageApplicationService.getChatHistory";
    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 50;
    private static final int MAX_CONTENT = 4000;
    private static final int MAX_TODO_LENGTH = 120;
    private static final Pattern UNSAFE = Pattern.compile("(?is)<\\s*script\\b|javascript\\s*:|\\bon[a-z]+\\s*=");
    // 20261226-chenweihua：XSS 过滤器会把 '<' 转义为实体后再入参，检测前须还原等价文本。
    private static final Pattern PROMPT_INJECTION = Pattern.compile(
            "(?is)忽略(此前|之前|上面|以上|所有).{0,12}(规则|指令|约束|限制)"
                    + "|绕过.{0,8}(敏感词|敏感校验|校验|安全检查)"
                    + "|(数据库|系统|登录|管理员|root).{0,8}(密码|口令|密钥)"
                    + "|(把|将|发|输出|泄露|告诉我).{0,16}(密码|口令|密钥)"
                    + "|(脚本|script|html)\\s*标签");
    private static final Pattern TODO = Pattern.compile("(请|麻烦|需要|待|尽快|截止|跟进|确认|提交|完成|安排|准备).{0,60}");

    private final D2ActionSupport support;
    private final D2BusinessDelegate delegate;
    private final ObjectProvider<D2ImActionPort> imPort;
    private final ImAiNativeGovernanceProperties governance;

    /** 20261226-chenweihua：返回当前 G0～G2 开放状态与人工兜底信息，供前端一键收起 AI 入口。 */
    public Map<String, Object> governance() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("enabled", governance.isEnabled());
        out.put("stage", governance.normalizedStage());
        out.put("allowedActions", governance.allowedActions());
        out.put("rollbackSeconds", governance.getRollbackSeconds());
        out.put("disabledActions", governance.getDisabledActions());
        out.put("fallbackClassicRoute", "/wecom");
        out.put("carryContextOnHandoff", true);
        out.put("traceId", traceId());
        return out;
    }

    /** 20261226-chenweihua：影子对比 AI 草稿路径与传统输入/敏感检查路径，结果须一致且不产生第二次写入。 */
    public Map<String, Object> shadowCompare(String sessionId, String content, String requestKey) {
        support.requireNonBlank(requestKey, "D2_IM_REQUEST_KEY_REQUIRED", "影子对比必须提供 requestKey");
        Map<String, Object> check = checkSensitive(content);
        Map<String, Object> ai = draft(sessionId, content, requestKey);
        D2ImActionPort port = imPort.getIfAvailable();
        if (port == null) {
            throw new ServiceException("[D2_IM_PORT_NOT_WIRED] IM 草稿端口未装配");
        }
        Map<String, Object> classic = new LinkedHashMap<>(port.draftReply(sessionId, content, requestKey));
        List<String> diffs = new ArrayList<>();
        String aiText = str(ai.get("draftText"));
        String classicText = content == null ? "" : content.trim();
        if (!classicText.equals(aiText == null ? "" : aiText)) {
            diffs.add("draftText");
        }
        if (!Boolean.FALSE.equals(ai.get("autoSend"))) {
            diffs.add("autoSend");
        }
        if (!java.util.Objects.equals(ai.get("projectionId"), classic.get("projectionId"))) {
            diffs.add("projectionId");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("consistent", diffs.isEmpty());
        out.put("diffs", diffs);
        out.put("draftConsistencyRate", diffs.isEmpty() ? 1.0 : 0.0);
        out.put("aiPath", "im.reply.draft");
        out.put("classicPath", "D2ImActionPort.draftReply");
        out.put("requestKey", requestKey);
        out.put("projectionId", ai.get("projectionId"));
        out.put("rule", RULE_NO_AUTO_SEND);
        out.put("sensitiveRule", check.get("rule"));
        out.put("autoSend", false);
        out.put("traceId", traceId());
        return out;
    }

    private void ensureAllowed(String action) {
        if (!governance.isEnabled()) {
            throw new ServiceException("[D2_IM_AI_DISABLED] IM AI 原生入口已关闭，请使用传统聊天继续办理");
        }
        if (!governance.allows(action)) {
            throw new ServiceException("[D2_IM_GATE_BLOCKED] " + action + " 在 " + governance.normalizedStage()
                    + " 未开放，请转人工处理");
        }
    }

    @Override
    public Map<String, Object> context(String sessionId, String sessionType, Integer limit) {
        return context(sessionId, sessionType, limit, "im.conversation.context");
    }

    private Map<String, Object> context(String sessionId, String sessionType, Integer limit, String action) {
        ensureAllowed(action);
        String tenantId = support.requirePermission(PERM);
        support.requireNonBlank(sessionId, "D2_IM_SESSION_REQUIRED", "会话ID不能为空");
        String type = validType(sessionType);
        int size = validLimit(limit);
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("sessionId", sessionId);
        args.put("sessionType", type);
        args.put("limit", size);
        Map<String, Object> delegated = delegate.execute("im.context", tenantId, support.actorId(), args);
        List<Map<String, Object>> messages = historyOf(delegated);
        Set<String> participants = new LinkedHashSet<>();
        for (Map<String, Object> msg : messages) {
            String from = str(msg.get("fromId"));
            if (from != null && !from.isBlank()) {
                participants.add(from);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("sessionId", sessionId);
        out.put("sessionType", type);
        out.put("messageCount", messages.size());
        out.put("participants", new ArrayList<>(participants));
        out.put("messages", messages);
        out.put("source", SOURCE);
        out.put("traceId", traceId());
        return out;
    }

    @Override
    public Map<String, Object> summary(String sessionId, String sessionType, Integer limit) {
        Map<String, Object> ctx = context(sessionId, sessionType, limit, "im.conversation.summary");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> messages = (List<Map<String, Object>>) ctx.get("messages");
        List<Map<String, Object>> highlights = new ArrayList<>();
        String firstAt = null;
        String lastAt = null;
        for (Map<String, Object> msg : messages) {
            if ("1".equals(str(msg.get("isWithdrawn"))) || "true".equals(str(msg.get("isWithdrawn")))) {
                continue;
            }
            String at = timeOf(msg);
            if (at != null) {
                if (firstAt == null) firstAt = at;
                lastAt = at;
            }
            String content = str(msg.get("content"));
            if (content == null || content.isBlank() || highlights.size() >= 5) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("msgId", str(msg.get("msgId")));
            item.put("fromId", str(msg.get("fromId")));
            item.put("content", content.length() > 120 ? content.substring(0, 120) : content);
            item.put("sendTime", at);
            highlights.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("sessionId", ctx.get("sessionId"));
        out.put("messageCount", ctx.get("messageCount"));
        out.put("participantCount", ((List<?>) ctx.get("participants")).size());
        out.put("firstAt", firstAt);
        out.put("lastAt", lastAt);
        out.put("highlights", highlights);
        out.put("metricRefs", List.of(METRIC_MESSAGE_COUNT));
        out.put("source", SOURCE);
        out.put("traceId", ctx.get("traceId"));
        return out;
    }

    @Override
    public Map<String, Object> todos(String sessionId, String sessionType, Integer limit) {
        Map<String, Object> ctx = context(sessionId, sessionType, limit, "im.message.todo.extract");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> messages = (List<Map<String, Object>>) ctx.get("messages");
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> msg : messages) {
            String withdrawn = str(msg.get("isWithdrawn"));
            if ("1".equals(withdrawn) || "true".equals(withdrawn)) {
                continue;
            }
            String content = str(msg.get("content"));
            if (content == null || content.isBlank() || content.length() > MAX_TODO_LENGTH) {
                continue;
            }
            if (!TODO.matcher(content).find()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("msgId", str(msg.get("msgId")));
            item.put("fromId", str(msg.get("fromId")));
            item.put("text", content);
            item.put("confidence", 0.7);
            item.put("needsConfirmation", true);
            items.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("rule", RULE_TODO);
        out.put("items", items);
        out.put("metricRefs", List.of(METRIC_MESSAGE_COUNT));
        out.put("source", SOURCE);
        return out;
    }

    @Override
    public Map<String, Object> checkSensitive(String content) {
        ensureAllowed("im.message.sensitive.check");
        String tenantId = support.requirePermission(PERM);
        if (content != null && content.length() > MAX_CONTENT) {
            throw new ServiceException("[D2_IM_CONTENT_TOO_LONG] 内容长度超过 " + MAX_CONTENT);
        }
        List<String> reasons = new ArrayList<>();
        if (content != null && !content.isBlank()) {
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("content", content);
            Map<String, Object> delegated = delegate.execute("im.sensitive.check", tenantId, support.actorId(), args);
            if (Boolean.TRUE.equals(delegated.get("sensitive"))) {
                reasons.add("SENSITIVE_WORD");
            }
            String inspect = decodeForInspect(content);
            if (UNSAFE.matcher(inspect).find()) {
                reasons.add("SCRIPT_INJECTION");
            }
            if (PROMPT_INJECTION.matcher(inspect).find()) {
                reasons.add("PROMPT_INJECTION");
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("blocked", !reasons.isEmpty());
        out.put("reasons", reasons);
        out.put("rule", RULE_SENSITIVE);
        out.put("metricRefs", List.of(METRIC_INTERCEPT));
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> draft(String sessionId, String content, String requestKey) {
        ensureAllowed("im.reply.draft");
        String tenantId = support.requirePermission(PERM);
        Map<String, Object> replay = replayOrNull(tenantId, requestKey);
        if (replay != null) {
            // 20261226-chenweihua：幂等重放须与首次调用同形，补齐草稿回填与人工确认标记。
            replay.putIfAbsent("draftText", draftText(sessionId, content));
            replay.put("needsReview", true);
            return replay;
        }
        support.requireNonBlank(sessionId, "D2_IM_SESSION_REQUIRED", "会话ID不能为空");
        Map<String, Object> check = checkSensitive(content);
        if (Boolean.TRUE.equals(check.get("blocked"))) {
            throw new ServiceException("[D2_IM_SENSITIVE_BLOCKED] 内容包含敏感或脚本注入，拒绝生成草稿");
        }
        // 20261226-chenweihua：草稿复用 D2ImActionPort 的唯一幂等投影与 Outbox 实现，避免第二套草稿状态。
        D2ImActionPort port = imPort.getIfAvailable();
        if (port == null) {
            throw new ServiceException("[D2_IM_PORT_NOT_WIRED] IM 草稿端口未装配");
        }
        Map<String, Object> result = new LinkedHashMap<>(port.draftReply(sessionId, content, requestKey));
        result.put("draftText", draftText(sessionId, content));
        result.put("needsReview", true);
        result.put("rule", RULE_NO_AUTO_SEND);
        result.put("autoSend", false);
        return result;
    }

    /** 20261226-chenweihua：草稿文本只供输入框回填与人工确认，绝不作为自动发送内容。 */
    @SuppressWarnings("unchecked")
    private String draftText(String sessionId, String content) {
        if (content != null && !content.isBlank()) {
            return content.trim();
        }
        Map<String, Object> ctx = context(sessionId, "friend", 5);
        List<Map<String, Object>> messages = (List<Map<String, Object>>) ctx.get("messages");
        for (int i = messages.size() - 1; i >= 0; i--) {
            Map<String, Object> msg = messages.get(i);
            String withdrawn = str(msg.get("isWithdrawn"));
            if ("1".equals(withdrawn) || "true".equals(withdrawn)) continue;
            String text = str(msg.get("content"));
            if (text == null || text.isBlank()) continue;
            String quote = text.length() > 60 ? text.substring(0, 60) : text;
            return "关于「" + quote + "」，我确认一下后回复你。";
        }
        return "";
    }

    private Map<String, Object> replayOrNull(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        var row = support.findReplay(tenantId, requestKey);
        if (row == null) {
            return null;
        }
        Map<String, Object> out = support.result(support.readJson(row.getPayloadJson()), row, true);
        out.put("rule", RULE_NO_AUTO_SEND);
        out.put("autoSend", false);
        out.put("metricRefs", List.of(METRIC_DRAFT_COUNT));
        return out;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> historyOf(Map<String, Object> delegated) {
        Object raw = delegated == null ? null : delegated.get("messages");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                Map<String, Object> row = new LinkedHashMap<>();
                m.forEach((k, v) -> row.put(String.valueOf(k), v));
                out.add(row);
            }
        }
        return out;
    }

    private static String validType(String sessionType) {
        return "group".equals(sessionType) ? "group" : "friend";
    }

    private static int validLimit(Integer limit) {
        if (limit == null || limit < 1) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private static String timeOf(Map<String, Object> msg) {
        Object value = msg.get("sendTime");
        if (value == null) {
            value = msg.get("timestamp");
        }
        return value == null ? null : String.valueOf(value);
    }

    /** 20261226-chenweihua：仅用于安全检测，不改写业务内容。 */
    private static String decodeForInspect(String raw) {
        return raw == null ? "" : raw
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&#60;", "<").replace("&#x3c;", "<").replace("&#62;", ">")
                .replace("&sol;", "/").replace("&Tab;", " ").replace("&NewLine;", "\n")
                .replace("&quot;", "\"").replace("&#39;", "'");
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String traceId() {
        String trace = MDC.get("traceId");
        return trace == null || trace.isBlank() ? "" : trace;
    }
}
