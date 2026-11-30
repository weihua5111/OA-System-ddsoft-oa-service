package org.flowengine.im.application.dto;

/**
 * Reply Rating Statistics DTO
 *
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
