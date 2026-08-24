package org.flowengine.im.domain.model.value;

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
    public static final ReplyMatchMode FUZZY = new ReplyMatchMode("fuzzy", "Fuzzy Match");
    public static final ReplyMatchMode EXACT = new ReplyMatchMode("exact", "Exact Match");
    public static final ReplyMatchMode REGEX = new ReplyMatchMode("regex", "Regex Match");

    public static ReplyMatchMode fromCode(String code) {
        if (code == null) {
            return FUZZY;
        }
        return switch (code.toLowerCase()) {
            case "exact" -> EXACT;
            case "fuzzy" -> FUZZY;
            case "regex" -> REGEX;
            default -> FUZZY;
        };
    }

    public static ReplyMatchMode fromCode(Integer code) {
        if (code == null) {
            return FUZZY;
        }
        return switch (code) {
            case 1 -> EXACT;
            case 2 -> FUZZY;
            case 3 -> REGEX;
            default -> FUZZY;
        };
    }

    public boolean isFuzzy() {
        return this == FUZZY;
    }

    public boolean isExact() {
        return this == EXACT;
    }

    public boolean isRegex() {
        return this == REGEX;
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
