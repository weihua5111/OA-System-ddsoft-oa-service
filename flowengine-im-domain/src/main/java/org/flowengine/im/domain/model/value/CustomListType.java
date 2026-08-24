package org.flowengine.im.domain.model.value;

import java.util.Objects;

/**
 * Custom List Type Value Object
 * <p>
 * DDD constraint:
 * - Value object is immutable
 * - Uses record implementation
 * - Static factory methods provide centralized construction entry
 * - Custom equals/hashCode based on code field comparison
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public record CustomListType(
    String code,
    String description
) {
    public static final CustomListType PRIVATE = new CustomListType("private", "Private list");
    public static final CustomListType PUBLIC = new CustomListType("public", "Public list");
    public static final CustomListType FAVORITE = new CustomListType("favorite", "Favorite list");
    public static final CustomListType OFTEN = new CustomListType("often", "Often contact list");

    public static CustomListType fromCode(String code) {
        if (code == null) {
            return PRIVATE;
        }
        return switch (code.toLowerCase()) {
            case "public" -> PUBLIC;
            case "favorite" -> FAVORITE;
            case "often" -> OFTEN;
            default -> PRIVATE;
        };
    }

    public boolean isPrivate() {
        return this == PRIVATE;
    }

    public boolean isPublic() {
        return this == PUBLIC;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CustomListType that = (CustomListType) o;
        return Objects.equals(code, that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }
}
