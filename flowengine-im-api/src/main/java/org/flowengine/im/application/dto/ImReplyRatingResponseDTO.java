package org.flowengine.im.application.dto;

import java.time.LocalDateTime;

/**
 * Reply Rating Response DTO
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public record ImReplyRatingResponseDTO(
    String ratingId,
    Long userId,
    String targetType,
    String targetId,
    Integer ratingType,
    String ratingContent,
    LocalDateTime createTime
) {
    public boolean isLike() {
        return ratingType != null && ratingType == 1;
    }

    public boolean isDislike() {
        return ratingType != null && ratingType == 2;
    }
}
