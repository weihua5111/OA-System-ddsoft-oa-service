package org.flowengine.workai.domain.model;

import java.util.Locale;

/**
 * 对话消息角色。
 *
 * <p>只保留 OpenAI 兼容协议里办公对话真正会用到的三种：系统提示、用户输入、模型回复。
 * 工具调用（tool）留到智能任务阶段再接，避免现在就把未使用的分支写进领域模型。
 */
public enum WaChatRole {

    SYSTEM,
    USER,
    ASSISTANT;

    /**
     * 把前端/上游传来的 role 文本归一化为枚举。
     *
     * <p>容错策略：无法识别时按 USER 处理。原因是历史消息来自浏览器，role 拼错不该让整轮对话失败；
     * 真正需要严格校验的是「当前输入」那一轮，由应用层单独校验。
     */
    public static WaChatRole from(String raw) {
        if (raw == null || raw.isBlank()) {
            return USER;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (WaChatRole role : values()) {
            if (role.name().equals(normalized)) {
                return role;
            }
        }
        return USER;
    }

    /** 上游 Chat Completions 要求的全小写 role 字符串 */
    public String wireName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
