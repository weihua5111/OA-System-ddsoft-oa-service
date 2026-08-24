package org.flowengine.community.application.testpaper.dto;

import java.util.List;

/**
 * 用户答案VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record UserAnswerVO(
        Long id,
        String questionId,
        String questionName,
        Integer questionType,
        List<String> optionContent,
        String rightAnswer,
        String userAnswer,
        Integer score,
        Integer userScore,
        Boolean isCorrect
) {}
