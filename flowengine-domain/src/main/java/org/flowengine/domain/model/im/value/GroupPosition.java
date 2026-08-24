package org.flowengine.domain.model.im.value;

import java.util.Objects;

/**
 * 成员角色等级值对象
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
public record GroupPosition(
    String code,
    String description
) {
    public static final GroupPosition OWNER = new GroupPosition("1", "群主");
    public static final GroupPosition ADMIN = new GroupPosition("2", "管理员");
    public static final GroupPosition MEMBER = new GroupPosition("3", "普通成员");

    public static GroupPosition fromCode(String code) {
        if (code == null) {
            return MEMBER;
        }
        return switch (code) {
            case "1" -> OWNER;
            case "2" -> ADMIN;
            default -> MEMBER;
        };
    }

    public boolean isOwner() {
        return this == OWNER;
    }

    public boolean isAdmin() {
        return this == ADMIN;
    }

    public boolean isMember() {
        return this == MEMBER;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GroupPosition that = (GroupPosition) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
