package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * Synchronization status value object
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
public record SyncStatus(
    String code,
    String description
) {
    public static final SyncStatus SUCCESS = new SyncStatus("SUCCESS", "Synchronization successful");
    public static final SyncStatus FAILED = new SyncStatus("FAILED", "Synchronization failed");
    public static final SyncStatus PENDING = new SyncStatus("PENDING", "Synchronization pending");

    public static SyncStatus fromCode(String code) {
        if (code == null) {
            return PENDING;
        }
        return switch (code.toUpperCase()) {
            case "SUCCESS" -> SUCCESS;
            case "FAILED" -> FAILED;
            case "PENDING" -> PENDING;
            default -> PENDING;
        };
    }

    public boolean isSuccess() {
        return this == SUCCESS;
    }

    public boolean isFailed() {
        return this == FAILED;
    }

    public boolean isPending() {
        return this == PENDING;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SyncStatus syncStatus = (SyncStatus) o;
        return Objects.equals(code, syncStatus.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
