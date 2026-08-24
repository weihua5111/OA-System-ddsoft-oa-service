package org.flowengine.im.application.dto;

/**
 * Reply Rating Statistics DTO
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public record ImReplyRatingStatsDTO(
    String targetType,
    String targetId,
    long likeCount,
    long dislikeCount,
    long totalCount
) {
    public static ImReplyRatingStatsDTO of(String targetType, String targetId,
                                           long likeCount, long dislikeCount) {
        return new ImReplyRatingStatsDTO(targetType, targetId, likeCount, dislikeCount, likeCount + dislikeCount);
    }
}
