package org.flowengine.domain.model.im.value;

/**
 * 消息来源终端类型值对象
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
public record MsgSourceType(
    int code,
    String description
) {
    public static final MsgSourceType PC = new MsgSourceType(1, "PC端");
    public static final MsgSourceType APP = new MsgSourceType(2, "移动端");
    public static final MsgSourceType H5 = new MsgSourceType(3, "H5端");

    public static MsgSourceType fromCode(int code) {
        return switch (code) {
            case 1 -> PC;
            case 2 -> APP;
            case 3 -> H5;
            default -> PC;
        };
    }

    public boolean isPc() {
        return this == PC;
    }

    public boolean isApp() {
        return this == APP;
    }

    public boolean isH5() {
        return this == H5;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MsgSourceType that = (MsgSourceType) o;
        return code == that.code;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(code);
    }
}
