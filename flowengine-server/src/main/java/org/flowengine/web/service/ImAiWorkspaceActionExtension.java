package org.flowengine.web.service;

import org.flowengine.system.service.impl.ImAiReplyRecommendService;
import org.flowengine.system.service.impl.ImAiWorkspaceService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * IM AI 工作台 Action 执行器扩展（IM-AI-NATIVE-4.0）。
 * 依赖：ImAiWorkspaceService、ImAiReplyRecommendService。
 * 被依赖：OaActionGatewayImpl 的扩展分派链（/action/invoke 与经典 REST 同源）。
 * 约束：只做参数归一化与领域服务委派，不直写业务表、不复制业务规则；
 * 权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担。
 */
@Component
public class ImAiWorkspaceActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "im.unread.aggregate",
            "im.todo.list",
            "im.digest.generate",
            "im.digest.sub.get",
            "im.digest.history",
            "im.takeover.rule.list",
            "im.ai.audit.list",
            "im.faq.list",
            "im.reply.recommend",
            "im.faq.draft",
            "im.faq.hit",
            "im.digest.check",
            "im.todo.persist",
            "im.todo.complete",
            "im.todo.remove",
            "im.todo.schedule",
            "im.digest.sub.save",
            "im.takeover.rule.save",
            "im.takeover.rule.delete",
            "im.faq.save",
            "im.faq.delete");

    private final ObjectProvider<ImAiWorkspaceService> workspaceProvider;
    private final ObjectProvider<ImAiReplyRecommendService> recommendProvider;

    public ImAiWorkspaceActionExtension(ObjectProvider<ImAiWorkspaceService> workspaceProvider,
                                        ObjectProvider<ImAiReplyRecommendService> recommendProvider) {
        this.workspaceProvider = workspaceProvider;
        this.recommendProvider = recommendProvider;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "im.unread.aggregate" -> workspace(actionCode).unreadAggregate(optInt(actionCode, a, "limit"));
            case "im.todo.list" -> workspace(actionCode).todoList(optText(a, "sessionId"),
                    optText(a, "status"), optInt(actionCode, a, "limit"));
            case "im.digest.generate" -> workspace(actionCode).digest(digestBody(actionCode, a));
            case "im.digest.sub.get" -> workspace(actionCode).digestSubGet();
            case "im.digest.history" -> workspace(actionCode).digestHistory(optInt(actionCode, a, "limit"));
            case "im.takeover.rule.list" -> workspace(actionCode).ruleList();
            case "im.ai.audit.list" -> workspace(actionCode).auditList(optInt(actionCode, a, "limit"));
            case "im.faq.list" -> recommend(actionCode).faqList(optText(a, "keyword"));
            case "im.reply.recommend" -> recommend(actionCode).recommendReply(optText(a, "sessionId"),
                    optText(a, "sessionType"), optText(a, "query"), optInt(actionCode, a, "limit"));
            case "im.faq.draft" -> recommend(actionCode).faqAiDraft(faqDraftBody(actionCode, a));
            case "im.faq.hit" -> recommend(actionCode).faqHit(reqLong(actionCode, a, "id"));
            case "im.digest.check" -> workspace(actionCode).digestCheck();
            case "im.todo.persist" -> workspace(actionCode).todoPersist(todoPersistBody(actionCode, a));
            case "im.todo.complete" -> workspace(actionCode).todoComplete(reqLong(actionCode, a, "id"));
            case "im.todo.remove" -> workspace(actionCode).todoRemove(reqLong(actionCode, a, "id"));
            case "im.todo.schedule" -> workspace(actionCode).todoToSchedule(todoScheduleBody(actionCode, a));
            case "im.digest.sub.save" -> workspace(actionCode).digestSubSave(digestSubSaveBody(actionCode, a));
            case "im.takeover.rule.save" -> workspace(actionCode).ruleSave(ruleSaveBody(actionCode, a));
            case "im.takeover.rule.delete" -> workspace(actionCode).ruleDelete(reqLong(actionCode, a, "id"));
            case "im.faq.save" -> recommend(actionCode).faqSave(faqSaveBody(actionCode, a));
            case "im.faq.delete" -> recommend(actionCode).faqDelete(reqLong(actionCode, a, "id"));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 IM AI 工作台 action");
        };
    }

    private ImAiWorkspaceService workspace(String actionCode) {
        ImAiWorkspaceService service = workspaceProvider.getIfAvailable();
        if (service == null) {
            throw new IllegalArgumentException("[" + actionCode + "] ImAiWorkspaceService 未装配");
        }
        return service;
    }

    private ImAiReplyRecommendService recommend(String actionCode) {
        ImAiReplyRecommendService service = recommendProvider.getIfAvailable();
        if (service == null) {
            throw new IllegalArgumentException("[" + actionCode + "] ImAiReplyRecommendService 未装配");
        }
        return service;
    }

    // ============================ body 归一（字段名与冻结契约一致） ============================

    private static Map<String, Object> digestBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfPresent(body, "useModel", optBool(code, a, "useModel"));
        putIfPresent(body, "limit", optInt(code, a, "limit"));
        return body;
    }

    private static Map<String, Object> faqDraftBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("question", reqText(code, a, "question"));
        putIfPresent(body, "context", optText(a, "context"));
        return body;
    }

    private static Map<String, Object> todoPersistBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sessionId", reqText(code, a, "sessionId"));
        putIfPresent(body, "sessionType", optText(a, "sessionType"));
        putIfPresent(body, "sessionName", optText(a, "sessionName"));
        body.put("content", reqText(code, a, "content"));
        return body;
    }

    private static Map<String, Object> todoScheduleBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", reqLong(code, a, "id"));
        putIfPresent(body, "startAt", optText(a, "startAt"));
        putIfPresent(body, "endAt", optText(a, "endAt"));
        return body;
    }

    private static Map<String, Object> digestSubSaveBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("enabled", reqBool(code, a, "enabled"));
        putIfPresent(body, "runHour", optInt(code, a, "runHour"));
        return body;
    }

    private static Map<String, Object> ruleSaveBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("keyword", reqText(code, a, "keyword"));
        putIfPresent(body, "action", optText(a, "action"));
        putIfPresent(body, "enabled", optBool(code, a, "enabled"));
        return body;
    }

    private static Map<String, Object> faqSaveBody(String code, Map<String, Object> a) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfPresent(body, "id", optLong(code, a, "id"));
        body.put("question", reqText(code, a, "question"));
        body.put("answer", reqText(code, a, "answer"));
        putIfPresent(body, "keywords", optText(a, "keywords"));
        putIfPresent(body, "category", optText(a, "category"));
        putIfPresent(body, "enabled", optBool(code, a, "enabled"));
        return body;
    }

    // ============================ 参数工具 ============================

    private static void putIfPresent(Map<String, Object> body, String key, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof String s && s.isBlank()) {
            return;
        }
        body.put(key, value);
    }

    private static String reqText(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("[" + code + "] 缺少必填参数: " + key);
        }
        return String.valueOf(value);
    }

    private static Long reqLong(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("[" + code + "] 缺少必填参数: " + key);
        }
        Long parsed = toLong(value);
        if (parsed == null) {
            throw new IllegalArgumentException("[" + code + "] 参数类型错误: " + key + " 需为整数");
        }
        return parsed;
    }

    private static Boolean reqBool(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("[" + code + "] 缺少必填参数: " + key);
        }
        Boolean parsed = toBool(value);
        if (parsed == null) {
            throw new IllegalArgumentException("[" + code + "] 参数类型错误: " + key + " 需为布尔值");
        }
        return parsed;
    }

    private static String optText(Map<String, Object> a, String key) {
        Object value = a.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static Long optLong(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        Long parsed = toLong(value);
        if (parsed == null) {
            throw new IllegalArgumentException("[" + code + "] 参数类型错误: " + key + " 需为整数");
        }
        return parsed;
    }

    private static Integer optInt(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("[" + code + "] 参数类型错误: " + key + " 需为整数");
        }
    }

    private static Boolean optBool(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || (value instanceof String s && s.isBlank())) {
            return null;
        }
        Boolean parsed = toBool(value);
        if (parsed == null) {
            throw new IllegalArgumentException("[" + code + "] 参数类型错误: " + key + " 需为布尔值");
        }
        return parsed;
    }

    private static Long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Boolean toBool(Object value) {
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
