package org.flowengine.domain.model.im.value;

/**
 * 消息阅读状态值对象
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
public record ReadState(
    int code,
    String description
) {
    public static final ReadState READ = new ReadState(0, "已读");
    public static final ReadState UNREAD = new ReadState(1, "未读");

    public static ReadState fromCode(int code) {
        return code == 0 ? READ : UNREAD;
    }

    public boolean isRead() {
        return this == READ;
    }

    public boolean isUnread() {
        return this == UNREAD;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ReadState readState = (ReadState) o;
        return code == readState.code;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(code);
    }
}
