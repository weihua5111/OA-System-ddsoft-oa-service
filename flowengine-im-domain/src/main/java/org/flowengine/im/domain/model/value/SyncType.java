package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * Synchronization type value object
 * <p>
 * DDD界限：
 * - 值对象是不可变的
 * - 使用 record 实现
 * - 线程安全工厂方法提供不变对象
 * - 自定义equals/hashCode 基于 code 字段比较
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public record SyncType(
    String code,
    String description
) {
    public static final SyncType MESSAGE = new SyncType("MESSAGE", "Message synchronization");
    public static final SyncType SESSION = new SyncType("SESSION", "Session synchronization");
    public static final SyncType CONTACT = new SyncType("CONTACT", "Contact synchronization");
    public static final SyncType SETTING = new SyncType("SETTING", "Setting synchronization");

    public static SyncType fromCode(String code) {
        if (code == null) {
            return MESSAGE;
        }
        return switch (code.toUpperCase()) {
            case "SESSION" -> SESSION;
            case "CONTACT" -> CONTACT;
            case "SETTING" -> SETTING;
            case "MESSAGE" -> MESSAGE;
            default -> MESSAGE;
        };
    }

    public boolean isMessage() {
        return this == MESSAGE;
    }

    public boolean isSession() {
        return this == SESSION;
    }

    public boolean isContact() {
        return this == CONTACT;
    }

    public boolean isSetting() {
        return this == SETTING;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SyncType syncType = (SyncType) o;
        return Objects.equals(code, syncType.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
