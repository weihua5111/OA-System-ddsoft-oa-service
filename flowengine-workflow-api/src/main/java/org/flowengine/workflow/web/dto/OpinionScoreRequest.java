package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 意见评分请求 DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "OpinionScoreRequest", description = "意见评分请求")
public record OpinionScoreRequest(
        @Schema(description = "评分星级(1-5)", example = "5")
        @NotNull(message = "评分不能为空")
        @Min(value = 1, message = "评分最小为1")
        @Max(value = 5, message = "评分最大为5")
        Integer score,

        @Schema(description = "评分类型: STAR-星级评分, LIKE-点赞", example = "STAR")
        String scoreType
) {
    public OpinionScoreRequest {
        if (scoreType == null || scoreType.isBlank()) {
            scoreType = "STAR";
        }
    }
}
