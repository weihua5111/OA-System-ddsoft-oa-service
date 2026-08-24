package org.flowengine.community.application.testpaper.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户排名VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record UserRankingVO(
        Integer userRanking,
        Integer userScore,
        Integer totalParticipants,
        List<RankingItemVO> rankingList
) {
    /**
     * 排名项VO
     */
    public record RankingItemVO(
            String userId,
            String userName,
            Integer totalScore,
            Integer ranking,
            String scoreGrade,
            LocalDateTime submitTime
    ) {}
}
