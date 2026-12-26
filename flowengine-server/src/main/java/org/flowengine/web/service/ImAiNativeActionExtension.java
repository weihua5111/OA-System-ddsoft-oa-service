package org.flowengine.web.service;

import java.util.Map;
import java.util.Set;

import org.flowengine.system.service.ImAiNativeActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * IM AI 原生能力 Action 执行器扩展（D2-06-03）。
 * 依赖：ImAiNativeActionPort。
 * 被依赖：OaActionGatewayImpl 的扩展分派链。
 * 约束：只做参数归一化与端口委派，不直写业务表、不复制业务规则。
 */
@Component
public class ImAiNativeActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "im.conversation.context",
            "im.conversation.summary",
            "im.message.todo.extract",
            "im.message.sensitive.check",
            "im.reply.draft");

    private final ObjectProvider<ImAiNativeActionPort> portProvider;

    public ImAiNativeActionExtension(ObjectProvider<ImAiNativeActionPort> portProvider) {
        this.portProvider = portProvider;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        ImAiNativeActionPort port = portProvider.getIfAvailable();
        if (port == null) {
            throw new IllegalArgumentException("[" + actionCode + "] ImAiNativeActionPort 未装配");
        }
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "im.conversation.context" -> port.context(reqText(actionCode, a, "sessionId"),
                    optText(a, "sessionType"), optInt(a, "limit"));
            case "im.conversation.summary" -> port.summary(reqText(actionCode, a, "sessionId"),
                    optText(a, "sessionType"), optInt(a, "limit"));
            case "im.message.todo.extract" -> port.todos(reqText(actionCode, a, "sessionId"),
                    optText(a, "sessionType"), optInt(a, "limit"));
            case "im.message.sensitive.check" -> port.checkSensitive(reqText(actionCode, a, "content"));
            case "im.reply.draft" -> port.draft(reqText(actionCode, a, "sessionId"),
                    optText(a, "content"), optText(a, "requestKey"));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 IM action");
        };
    }

    private static String reqText(String code, Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("[" + code + "] 缺少必填参数: " + key);
        }
        return String.valueOf(value);
    }

    private static String optText(Map<String, Object> a, String key) {
        Object value = a.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static Integer optInt(Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null) {
            return null;
        }
        return value instanceof Number n ? n.intValue() : Integer.valueOf(String.valueOf(value));
    }
}
