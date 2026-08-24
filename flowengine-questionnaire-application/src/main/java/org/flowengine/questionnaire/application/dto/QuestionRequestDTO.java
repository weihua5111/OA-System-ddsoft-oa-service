package org.flowengine.questionnaire.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 题目请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionRequestDTO {

    /**
     * 题目ID
     */
    private String id;

    /**
     * 题目内容
     */
    @NotBlank(message = "题目内容不能为空")
    private String content;

    /**
     * 题目类型（1-单选 2-多选 3-填空 4-评分）
     */
    @NotNull(message = "题目类型不能为空")
    private Integer type;

    /**
     * 是否必填
     */
    private Boolean required = false;

    /**
     * 选项列表
     */
    private List<OptionRequestDTO> options;

    /**
     * 最大字数（填空题）
     */
    private Integer maxLength;

    /**
     * 最小字数（填空题）
     */
    private Integer minLength;

    /**
     * 评分范围最小值
     */
    private Integer minScore = 1;

    /**
     * 评分范围最大值
     */
    private Integer maxScore = 5;
}
