package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * Device type value object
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
public record DeviceType(
    String code,
    String description
) {
    public static final DeviceType WEB = new DeviceType("WEB", "Web browser");
    public static final DeviceType MOBILE = new DeviceType("MOBILE", "Mobile device");
    public static final DeviceType PC = new DeviceType("PC", "Desktop PC");
    public static final DeviceType TABLET = new DeviceType("TABLET", "Tablet device");

    public static DeviceType fromCode(String code) {
        if (code == null) {
            return WEB;
        }
        return switch (code.toUpperCase()) {
            case "MOBILE", "PHONE", "ANDROID", "IOS" -> MOBILE;
            case "PC", "DESKTOP" -> PC;
            case "TABLET", "PAD", "IPAD" -> TABLET;
            case "WEB", "BROWSER" -> WEB;
            default -> WEB;
        };
    }

    public boolean isWeb() {
        return this == WEB;
    }

    public boolean isMobile() {
        return this == MOBILE;
    }

    public boolean isPc() {
        return this == PC;
    }

    public boolean isTablet() {
        return this == TABLET;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DeviceType deviceType = (DeviceType) o;
        return Objects.equals(code, deviceType.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
