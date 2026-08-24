package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 意见评分响应 DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "OpinionScoreResponse", description = "意见评分响应")
public record OpinionScoreResponse(
        @Schema(description = "评分ID")
        Long scoreId,

        @Schema(description = "意见ID")
        String opinionId,

        @Schema(description = "评分用户ID")
        Long userId,

        @Schema(description = "评分用户名")
        String userName,

        @Schema(description = "评分星级(1-5)")
        Integer score,

        @Schema(description = "该意见的平均分")
        Double averageScore,

        @Schema(description = "该意见的评分人数")
        Integer scoreCount
) {
}