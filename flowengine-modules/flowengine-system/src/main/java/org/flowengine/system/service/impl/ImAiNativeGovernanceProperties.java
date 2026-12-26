package org.flowengine.system.service.impl;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * IM AI 原生写入分级与一键关闭配置（D2-06-06，v5 9.5 G0～G2）。
 * 依赖：Spring Boot ConfigurationProperties。
 * 被依赖：ImAiNativeActionService、ImAiNativeGovernanceController。
 * 约束：未过门能力只允许以关闭态存在；G2 仍禁止 Agent 自动外发消息。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "im.ai-native")
public class ImAiNativeGovernanceProperties {

    private static final List<String> QUERY_ACTIONS = List.of(
            "im.conversation.context",
            "im.conversation.summary",
            "im.message.todo.extract",
            "im.message.sensitive.check"
    );

    /** 租户/全局一键关闭 AI 原生入口；关闭后传统聊天保持 100% 可用。 */
    private boolean enabled = true;

    /** 开放门：G0 只读 / G1 草稿 / G2 确认型写入。 */
    private String stage = "G1";

    /** 降级回滚窗口（秒），默认 5 分钟。 */
    private int rollbackSeconds = 300;

    /** 明确禁止 AI 通道执行的动作（二次闸门，防配置越过确认边界）。 */
    private List<String> disabledActions = List.of("im.message.send");

    public String normalizedStage() {
        String value = stage == null ? "" : stage.trim().toUpperCase();
        return switch (value) {
            case "G0", "G1", "G2" -> value;
            default -> "G0";
        };
    }

    public boolean allows(String actionCode) {
        if (!enabled || actionCode == null) {
            return false;
        }
        if (disabledActions != null && disabledActions.contains(actionCode)) {
            return false;
        }
        return switch (normalizedStage()) {
            case "G0" -> QUERY_ACTIONS.contains(actionCode);
            case "G1" -> QUERY_ACTIONS.contains(actionCode) || "im.reply.draft".equals(actionCode);
            case "G2" -> QUERY_ACTIONS.contains(actionCode)
                    || "im.reply.draft".equals(actionCode)
                    || "im.message.send".equals(actionCode);
            default -> false;
        };
    }

    public List<String> allowedActions() {
        List<String> out = new ArrayList<>();
        for (String action : QUERY_ACTIONS) {
            if (allows(action)) {
                out.add(action);
            }
        }
        if (allows("im.reply.draft")) {
            out.add("im.reply.draft");
        }
        if (allows("im.message.send")) {
            out.add("im.message.send");
        }
        return out;
    }
}
