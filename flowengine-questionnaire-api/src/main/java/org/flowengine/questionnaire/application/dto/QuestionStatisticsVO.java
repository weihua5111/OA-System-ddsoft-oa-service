package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 题目统计 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "题目统计信息")
public class QuestionStatisticsVO {

    @Schema(description = "题目ID")
    private String questionId;

    @Schema(description = "回答人数")
    private Long responseCount;

    @Schema(description = "有效回答人数")
    private Long validCount;

    @Schema(description = "各选项统计")
    private java.util.List<OptionVO> optionStatistics;
}