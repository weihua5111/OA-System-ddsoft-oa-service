package org.flowengine.domain.model.im.value;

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
 * @author ChenWeihua
 * @date 2026-04-05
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
