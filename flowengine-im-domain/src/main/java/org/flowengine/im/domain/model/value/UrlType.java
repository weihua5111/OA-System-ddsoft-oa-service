package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * URL type value object
 * <p>
 * DDD constraints:
 * - Value object is immutable
 * - Use record implementation
 * - Static factory methods provide centralized construction
 *
 * @author 陈伟华
 */
public record UrlType(
    String code,
    String description
) {
    public static final UrlType LINK = new UrlType("LINK", "external link");
    public static final UrlType MINIPROGRAM = new UrlType("MINIPROGRAM", "wechat miniprogram");
    public static final UrlType H5 = new UrlType("H5", "h5 page");
    public static final UrlType NATIVE = new UrlType("NATIVE", "native app page");

    public static UrlType fromCode(String code) {
        if (code == null) {
            return LINK;
        }
        return switch (code) {
            case "LINK" -> LINK;
            case "MINIPROGRAM" -> MINIPROGRAM;
            case "H5" -> H5;
            case "NATIVE" -> NATIVE;
            default -> LINK;
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UrlType urlType = (UrlType) o;
        return Objects.equals(code, urlType.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
