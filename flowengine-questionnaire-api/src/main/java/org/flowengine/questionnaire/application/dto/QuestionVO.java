package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 题目 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "题目信息")
public class QuestionVO {

    @Schema(description = "题目ID")
    private String id;

    @NotBlank(message = "题目内容不能为空")
    @Schema(description = "题目内容")
    private String content;

    @Schema(description = "题目类型: SINGLE_CHOICE-单选题, MULTIPLE_CHOICE-多选题, TEXT-简答题, RATING-评分题")
    private String questionType;

    @Schema(description = "题目序号")
    private Integer sortOrder;

    @Schema(description = "是否必答")
    private Boolean required;

    @Schema(description = "选项列表")
    private List<OptionVO> options;

    @Schema(description = "题目统计信息")
    private QuestionStatisticsVO statistics;
}