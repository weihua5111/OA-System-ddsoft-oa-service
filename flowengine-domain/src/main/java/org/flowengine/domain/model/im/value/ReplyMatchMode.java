package org.flowengine.domain.model.im.value;

import java.util.Objects;

/**
 * 自动回复匹配模式值对象
 * <p>
 * DDD界限：
 * - 值对象是不可变的
 * - 使用 record 实现
 * - 线程安全工厂方法提供不变对象
 * - 自定义equals/hashCode 基于 code 字段比较
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public record ReplyMatchMode(
    String code,
    String description
) {
    public static final ReplyMatchMode FUZZY = new ReplyMatchMode("fuzzy", "模糊匹配");
    public static final ReplyMatchMode EXACT = new ReplyMatchMode("exact", "精确匹配");

    public static ReplyMatchMode fromCode(String code) {
        if (code == null) {
            return FUZZY;
        }
        return switch (code.toLowerCase()) {
            case "exact" -> EXACT;
            case "fuzzy" -> FUZZY;
            default -> FUZZY;
        };
    }

    public boolean isFuzzy() {
        return this == FUZZY;
    }

    public boolean isExact() {
        return this == EXACT;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ReplyMatchMode that = (ReplyMatchMode) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
