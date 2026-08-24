package org.flowengine.im.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Reply Rating Request DTO
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public record ImReplyRatingRequestDTO(
    @NotNull(message = "User ID cannot be null")
    Long userId,

    @NotBlank(message = "Target type cannot be blank")
    @Size(max = 20, message = "Target type must be <= 20 chars")
    String targetType,

    @NotBlank(message = "Target ID cannot be blank")
    @Size(max = 64, message = "Target ID must be <= 64 chars")
    String targetId,

    @NotNull(message = "Rating type cannot be null")
    Integer ratingType,

    @Size(max = 500, message = "Rating content must be <= 500 chars")
    String ratingContent
) {
    public boolean isLike() {
        return ratingType != null && ratingType == 1;
    }

    public boolean isDislike() {
        return ratingType != null && ratingType == 2;
    }
}
