package org.flowengine.im.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Message Rating Request DTO
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
@Data
public class MessageRatingRequestDTO {

    @NotNull(message = "User ID cannot be null")
    private Long userId;

    @NotBlank(message = "Target type cannot be blank")
    @Size(max = 20, message = "Target type must be <= 20 chars")
    private String targetType;

    @NotBlank(message = "Target ID cannot be blank")
    @Size(max = 64, message = "Target ID must be <= 64 chars")
    private String targetId;

    @NotNull(message = "Rating type cannot be null")
    private Integer ratingType;

    @Size(max = 500, message = "Rating content must be <= 500 chars")
    private String ratingContent;

    public boolean isLike() {
        return ratingType != null && ratingType == 1;
    }

    public boolean isDislike() {
        return ratingType != null && ratingType == 2;
    }
}
