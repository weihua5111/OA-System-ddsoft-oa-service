package org.flowengine.domain.model.im.value;

import java.util.Objects;

/**
 * 关注状态值对象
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
public record AttentionStatus(
    String code,
    String description
) {
    public static final AttentionStatus ATTENTION = new AttentionStatus("1", "已关注");
    public static final AttentionStatus CANCELLED = new AttentionStatus("0", "已取消关注");

    public static AttentionStatus fromCode(String code) {
        if (code == null) {
            return ATTENTION;
        }
        return switch (code) {
            case "1" -> ATTENTION;
            case "0" -> CANCELLED;
            default -> {
                Objects.requireNonNull(code, "code不能为null");
                yield fromCode(code); // 递归终止
            }
        };
    }

    public static AttentionStatus fromCodeOrDefault(String code) {
        if (code == null) {
            return ATTENTION;
        }
        return switch (code) {
            case "1" -> ATTENTION;
            case "0" -> CANCELLED;
            default -> ATTENTION;
        };
    }

    public boolean isAttention() {
        return this == ATTENTION;
    }

    public boolean isCancelled() {
        return this == CANCELLED;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AttentionStatus that = (AttentionStatus) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
