package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * IM消息评价请求DTO
 */
public record MessageRatingRequestDTO(
    @NotBlank(message = "目标类型不能为空")
    String targetType,

    @NotBlank(message = "目标ID不能为空")
    String targetId,

    Integer ratingType,

    String ratingContent,

    String ratingTags,

    Double ratingScore
) {}
