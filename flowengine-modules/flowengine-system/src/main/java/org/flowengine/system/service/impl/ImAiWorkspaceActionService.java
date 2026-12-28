package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.ImAiWorkspaceActionPort;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * IM AI 工作台 Action Mesh 端口实现（IM-AI-NATIVE-4.0）。
 * 1) 21 条动作全部经 {@link ActionGatewayActionPort#invoke} 统一闸门（Schema/Policy/风险/HITL/幂等/Outbox/审计）；
 * 2) 经典 REST 请求键沿用 {@code studio-rest:<userId>:<UUID>} 归属幂等键，每次调用生成新 UUID（不跨请求复用）；
 * 3) 网关返回 PENDING_CONFIRMATION 时以当前用户确认后凭同一 requestKey + confirmCode 重放；
 * 4) 非 SUCCESS 一律抛 {@code [IM_ACTION_<status>]}，不静默假成功。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImAiWorkspaceActionService implements ImAiWorkspaceActionPort {

    private static final String REST_CALLER = "studio-rest";
    private static final String REST_PREFIX = REST_CALLER + ":";
    /** sys_action_invocation.request_key 列宽 varchar(128) 且网关校验上限 128。 */
    private static final int MAX_REQUEST_KEY_LENGTH = 128;

    private final ActionGatewayActionPort actionGateway;

    // ============================ QUERY ============================

    @Override
    public Map<String, Object> unreadAggregate(Integer limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (limit != null) {
            args.put("limit", limit);
        }
        return invoke("im.unread.aggregate", args);
    }

    @Override
    public Map<String, Object> todoList(String sessionId, String status, Integer limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        putOptionalText(args, "sessionId", sessionId);
        putOptionalText(args, "status", status);
        if (limit != null) {
            args.put("limit", limit);
        }
        return invoke("im.todo.list", args);
    }

    @Override
    public Map<String, Object> digestGenerate(Boolean useModel, Integer limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (useModel != null) {
            args.put("useModel", useModel);
        }
        if (limit != null) {
            args.put("limit", limit);
        }
        return invoke("im.digest.generate", args);
    }

    @Override
    public Map<String, Object> digestSubGet() {
        return invoke("im.digest.sub.get", new LinkedHashMap<>());
    }

    @Override
    public Map<String, Object> digestHistory(Integer limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (limit != null) {
            args.put("limit", limit);
        }
        return invoke("im.digest.history", args);
    }

    @Override
    public Map<String, Object> ruleList() {
        return invoke("im.takeover.rule.list", new LinkedHashMap<>());
    }

    @Override
    public Map<String, Object> auditList(Integer limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (limit != null) {
            args.put("limit", limit);
        }
        return invoke("im.ai.audit.list", args);
    }

    @Override
    public Map<String, Object> faqList(String keyword) {
        Map<String, Object> args = new LinkedHashMap<>();
        putOptionalText(args, "keyword", keyword);
        return invoke("im.faq.list", args);
    }

    @Override
    public Map<String, Object> recommendReply(String sessionId, String sessionType, String query, Integer limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        putOptionalText(args, "sessionId", sessionId);
        putOptionalText(args, "sessionType", sessionType);
        putOptionalText(args, "query", query);
        if (limit != null) {
            args.put("limit", limit);
        }
        return invoke("im.reply.recommend", args);
    }

    @Override
    public Map<String, Object> faqDraft(String question, String context) {
        Map<String, Object> args = new LinkedHashMap<>();
        putRequiredText(args, "question", question);
        putOptionalText(args, "context", context);
        return invoke("im.faq.draft", args);
    }

    // ============================ COMMAND ============================

    @Override
    public Map<String, Object> faqHit(Long id) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (id != null) {
            args.put("id", id);
        }
        return invoke("im.faq.hit", args);
    }

    @Override
    public Map<String, Object> digestCheck() {
        return invoke("im.digest.check", new LinkedHashMap<>());
    }

    @Override
    public Map<String, Object> todoPersist(Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        Map<String, Object> args = new LinkedHashMap<>();
        putRequiredText(args, "sessionId", str(b.get("sessionId")));
        putOptionalText(args, "sessionType", str(b.get("sessionType")));
        putOptionalText(args, "sessionName", str(b.get("sessionName")));
        putRequiredText(args, "content", str(b.get("content")));
        return invoke("im.todo.persist", args);
    }

    @Override
    public Map<String, Object> todoComplete(Long id) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (id != null) {
            args.put("id", id);
        }
        return invoke("im.todo.complete", args);
    }

    @Override
    public Map<String, Object> todoRemove(Long id) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (id != null) {
            args.put("id", id);
        }
        return invoke("im.todo.remove", args);
    }

    @Override
    public Map<String, Object> todoSchedule(Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        Map<String, Object> args = new LinkedHashMap<>();
        Long id = lng(b.get("id"));
        if (id != null) {
            args.put("id", id);
        }
        putOptionalText(args, "startAt", str(b.get("startAt")));
        putOptionalText(args, "endAt", str(b.get("endAt")));
        return invoke("im.todo.schedule", args);
    }

    @Override
    public Map<String, Object> digestSubSave(Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        Map<String, Object> args = new LinkedHashMap<>();
        Boolean enabled = boolOrNull(b.get("enabled"));
        if (enabled != null) {
            args.put("enabled", enabled);
        }
        Integer runHour = num(b.get("runHour"));
        if (runHour != null) {
            args.put("runHour", runHour);
        }
        return invoke("im.digest.sub.save", args);
    }

    @Override
    public Map<String, Object> ruleSave(Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        Map<String, Object> args = new LinkedHashMap<>();
        putRequiredText(args, "keyword", str(b.get("keyword")));
        putOptionalText(args, "action", str(b.get("action")));
        Boolean enabled = boolOrNull(b.get("enabled"));
        if (enabled != null) {
            args.put("enabled", enabled);
        }
        return invoke("im.takeover.rule.save", args);
    }

    @Override
    public Map<String, Object> ruleDelete(Long id) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (id != null) {
            args.put("id", id);
        }
        return invoke("im.takeover.rule.delete", args);
    }

    @Override
    public Map<String, Object> faqSave(Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        Map<String, Object> args = new LinkedHashMap<>();
        Long id = lng(b.get("id"));
        if (id != null) {
            args.put("id", id);
        }
        putRequiredText(args, "question", str(b.get("question")));
        putRequiredText(args, "answer", str(b.get("answer")));
        putOptionalText(args, "keywords", str(b.get("keywords")));
        putOptionalText(args, "category", str(b.get("category")));
        Boolean enabled = boolOrNull(b.get("enabled"));
        if (enabled != null) {
            args.put("enabled", enabled);
        }
        return invoke("im.faq.save", args);
    }

    @Override
    public Map<String, Object> faqDelete(Long id) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (id != null) {
            args.put("id", id);
        }
        return invoke("im.faq.delete", args);
    }

    // ============================ 网关调用与确认重放 ============================

    private Map<String, Object> invoke(String actionCode, Map<String, Object> args) {
        String key = buildOwnedRequestKey();
        Map<String, Object> payload = args == null ? new LinkedHashMap<>() : new LinkedHashMap<>(args);
        Map<String, Object> outcome = actionGateway.invoke(actionCode, null, payload, key,
                REST_CALLER, false, null, false);
        if (outcome != null && "PENDING_CONFIRMATION".equals(String.valueOf(outcome.get("status")))) {
            outcome = confirmAsCurrentUserAndReplay(actionCode, payload, key, outcome);
        }
        if (outcome == null || !"SUCCESS".equals(String.valueOf(outcome.get("status")))) {
            String status = outcome == null ? "NO_RESPONSE" : String.valueOf(outcome.get("status"));
            String reason = outcome == null ? ""
                    : String.valueOf(outcome.getOrDefault("message", outcome.getOrDefault("code", "")));
            // 网关 DENY / 待确认不是业务成功，禁止静默假成功掩盖未执行写动作。
            throw new ServiceException("[IM_ACTION_" + status + "] " + actionCode + " " + reason);
        }
        Object result = outcome.get("result");
        return result instanceof Map<?, ?> rm ? asStringMap(rm) : Map.of();
    }

    /**
     * 经典 REST 由登录本人直接发起（非 Agent 自动执行），前端不弹 HITL 确认单；
     * 仅在网关生成待确认单后以当前用户身份确认，再凭同一 requestKey + confirmCode 重放。
     * 全程保留 HITL 确认单、调用单与 Outbox 事件；网关仅对本人归属键放行，不伪造成功。
     */
    private Map<String, Object> confirmAsCurrentUserAndReplay(String actionCode, Map<String, Object> args,
                                                              String key, Map<String, Object> pending) {
        Object hitlIdRaw = pending.get("hitlId");
        Object confirmCodeRaw = pending.get("confirmCode");
        if (hitlIdRaw == null || confirmCodeRaw == null) {
            return pending;
        }
        Long hitlId;
        try {
            hitlId = Long.valueOf(String.valueOf(hitlIdRaw));
        } catch (NumberFormatException e) {
            return pending;
        }
        try {
            actionGateway.confirm(hitlId, "APPROVE", currentUserId(), false);
        } catch (RuntimeException e) {
            log.warn("[ImAiWorkspaceActionService] 经典 REST 本人确认未完成，保留待确认回执: action={}, hitlId={}, reason={}",
                    actionCode, hitlId, e.getMessage());
            return pending;
        }
        return actionGateway.invoke(actionCode, null, args, key, REST_CALLER, false,
                String.valueOf(confirmCodeRaw), false);
    }

    /** 幂等键带当前用户归属，令网关自确认可校验调用归属；每次调用生成新 UUID。 */
    private static String buildOwnedRequestKey() {
        Long userId = currentUserId();
        String prefix = userId == null ? REST_PREFIX : REST_PREFIX + userId + ":";
        String suffix = UUID.randomUUID().toString();
        String key = prefix + suffix;
        return key.length() <= MAX_REQUEST_KEY_LENGTH ? key : prefix + sha256(suffix);
    }

    private static Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private static String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asStringMap(Map<?, ?> raw) {
        return (Map<String, Object>) raw;
    }

    // ============================ 参数归一 ============================

    private static void putRequiredText(Map<String, Object> args, String key, String value) {
        if (value != null) {
            args.put(key, value);
        }
    }

    private static void putOptionalText(Map<String, Object> args, String key, String value) {
        if (value != null && !value.isBlank()) {
            args.put(key, value.trim());
        }
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Long lng(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            String text = String.valueOf(value).trim();
            return text.isEmpty() ? null : Long.valueOf(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Integer num(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            String text = String.valueOf(value).trim();
            return text.isEmpty() ? null : Integer.valueOf(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Boolean boolOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String text = String.valueOf(value).trim().toLowerCase();
        if ("true".equals(text) || "1".equals(text)) {
            return Boolean.TRUE;
        }
        if ("false".equals(text) || "0".equals(text)) {
            return Boolean.FALSE;
        }
        return null;
    }
}
