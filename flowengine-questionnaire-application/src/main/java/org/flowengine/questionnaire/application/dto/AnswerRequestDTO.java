package org.flowengine.questionnaire.application.dto;

import lombok.Data;

/**
 * 答题请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class AnswerRequestDTO {

    /**
     * 题目ID
     */
    private String questionId;

    /**
     * 答案内容
     */
    private String answerContent;
}
