package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * Corner position value object
 * <p>
 * DDD constraints:
 * - Value object is immutable
 * - Use record implementation
 * - Static factory methods provide centralized construction
 *
 * @author 陈伟华
 */
public record CornerPosition(
    String code,
    String description
) {
    public static final CornerPosition TOP_LEFT = new CornerPosition("TOP_LEFT", "top-left corner");
    public static final CornerPosition TOP_RIGHT = new CornerPosition("TOP_RIGHT", "top-right corner");
    public static final CornerPosition BOTTOM_LEFT = new CornerPosition("BOTTOM_LEFT", "bottom-left corner");
    public static final CornerPosition BOTTOM_RIGHT = new CornerPosition("BOTTOM_RIGHT", "bottom-right corner");

    public static CornerPosition fromCode(String code) {
        if (code == null) {
            return TOP_LEFT;
        }
        return switch (code) {
            case "TOP_LEFT" -> TOP_LEFT;
            case "TOP_RIGHT" -> TOP_RIGHT;
            case "BOTTOM_LEFT" -> BOTTOM_LEFT;
            case "BOTTOM_RIGHT" -> BOTTOM_RIGHT;
            default -> TOP_LEFT;
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CornerPosition that = (CornerPosition) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
