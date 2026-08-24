package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 题目创建/更新请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "题目创建/更新请求")
public class QuestionRequestDTO {

    @Schema(description = "题目ID (更新时必填)")
    private String id;

    @NotBlank(message = "题目内容不能为空")
    @Schema(description = "题目内容")
    private String content;

    @NotBlank(message = "题目类型不能为空")
    @Schema(description = "题目类型: SINGLE_CHOICE, MULTIPLE_CHOICE, TEXT, RATING")
    private String questionType;

    @Schema(description = "题目序号")
    private Integer sortOrder = 0;

    @Schema(description = "是否必答")
    private Boolean required = true;

    @Schema(description = "选项列表")
    private java.util.List<OptionRequestDTO> options;
}