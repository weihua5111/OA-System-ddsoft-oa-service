package org.flowengine.workai.domain.model;

/**
 * 一条对话消息（与持久化无关的纯值对象）。
 *
 * <p>刻意不用 Map 承载：多轮上下文要按 role 顺序原样送给上游，
 * 用 record 保证「有 role 就一定有 content」，也避免调用方在 Map 里漏字段。
 */
public record WaChatMessage(WaChatRole role, String content) {

    public WaChatMessage {
        if (role == null) {
            role = WaChatRole.USER;
        }
        content = content == null ? "" : content;
    }

    public static WaChatMessage system(String content) {
        return new WaChatMessage(WaChatRole.SYSTEM, content);
    }

    public static WaChatMessage user(String content) {
        return new WaChatMessage(WaChatRole.USER, content);
    }

    public static WaChatMessage assistant(String content) {
        return new WaChatMessage(WaChatRole.ASSISTANT, content);
    }

    /** 估算字符数（上下文预算按字符计，不引入 tokenizer 依赖） */
    public int charLength() {
        return content.length();
    }
}
