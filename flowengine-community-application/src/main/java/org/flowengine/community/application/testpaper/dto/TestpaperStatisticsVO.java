package org.flowengine.community.application.testpaper.dto;

import java.util.List;

/**
 * 试卷统计VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TestpaperStatisticsVO(
        String title,
        Integer totalScore,
        Integer participantCount,
        Integer maxParticipantCount,
        String lastSubmitTime,
        List<QuestionStatisticsVO> questionStatistics
) {
    /**
     * 题目统计VO
     */
    public record QuestionStatisticsVO(
            Long questionId,
            String questionName,
            Integer questionType,
            List<String> optionContent,
            Integer[] optionCounts,
            Integer totalAnswers
    ) {}
}
