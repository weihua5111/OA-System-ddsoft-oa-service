package org.flowengine.im.domain.model.value;

import java.util.Arrays;

/**
 * RatingType - Reply Rating Type Value Object
 * <p>
 * DDD constraints:
 * - Value object is immutable
 * - Uses record implementation
 * - Static factory methods provide centralized construction
 * - Custom equals/hashCode based on code field
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public record RatingType(
    int code,
    String description
) {
    public static final RatingType LIKE = new RatingType(1, "Like");
    public static final RatingType DISLIKE = new RatingType(2, "Dislike");

    public static RatingType fromCode(int code) {
        return switch (code) {
            case 1 -> LIKE;
            case 2 -> DISLIKE;
            default -> LIKE;
        };
    }

    public boolean isLike() {
        return this == LIKE;
    }

    public boolean isDislike() {
        return this == DISLIKE;
    }

    public RatingType toggle() {
        return this == LIKE ? DISLIKE : LIKE;
    }

    public static RatingType[] all() {
        return new RatingType[]{LIKE, DISLIKE};
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RatingType that = (RatingType) o;
        return code == that.code;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(code);
    }
}
