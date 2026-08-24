package org.flowengine.questionnaire.application.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 题目统计响应VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionStatisticsVO {

    private String questionId;
    private String content;
    private Integer type;
    private Integer totalAnswers;
    private Map<String, Long> optionCounts;
    private Double averageScore;
}
