package org.flowengine.questionnaire.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 问卷统计响应VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionnaireStatisticsVO {

    private String questionnaireId;
    private String title;
    private Long totalResponses;
    private List<QuestionStatisticsVO> questionStatistics;
}
