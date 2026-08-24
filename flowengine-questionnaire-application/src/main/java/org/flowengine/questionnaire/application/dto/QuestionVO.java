package org.flowengine.questionnaire.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 题目响应VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionVO {

    private String id;
    private String content;
    private Integer type;
    private String typeName;
    private Boolean required;
    private Integer sortOrder;
    private List<OptionVO> options;
    private Integer maxLength;
    private Integer minLength;
    private Integer minScore;
    private Integer maxScore;
}
