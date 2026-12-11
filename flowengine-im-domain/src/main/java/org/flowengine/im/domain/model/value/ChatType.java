package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * 聊天类型值对象
 * <p>
 * DDD约束：
 * - 值对象是不可变的
 * - 使用 record 实现
 * - 静态工厂方法提供集中构造入口
 * - 自定义 equals/hashCode 基于 code 字段比较
 *
 */
public record ChatType(
    String code,
    String description
) {
    public static final ChatType FRIEND = new ChatType("friend", "私聊");
    public static final ChatType GROUP = new ChatType("group", "群聊");

    public static ChatType fromCode(String code) {
        if (code == null) {
            return FRIEND;
        }
        return switch (code.toLowerCase()) {
            case "group" -> GROUP;
            case "friend" -> FRIEND;
            default -> FRIEND;
        };
    }

    /**
     * 20261212-chenweihua：发送/会话路径的聊天类型归一化，原样承接
     * ImMessageApplicationServiceImpl.normalizeChatType 的口径：
     * 大小写敏感的精确匹配，且认 "groupchat" 别名。
     * 与 {@link #fromCode(String)} 刻意不同——后者大小写不敏感、不认 groupchat，
     * 服务仓储查询口径；两者合并会改变任一侧的既有行为，故并存不合并。
     */
    public static ChatType fromRawType(String type) {
        return "group".equals(type) || "groupchat".equals(type) ? GROUP : FRIEND;
    }

    public boolean isFriend() {
        return this == FRIEND;
    }

    public boolean isGroup() {
        return this == GROUP;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChatType chatType = (ChatType) o;
        return Objects.equals(code, chatType.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
