package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 答案提交请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "答案提交请求")
public class AnswerRequestDTO {

    @NotBlank(message = "题目ID不能为空")
    @Schema(description = "题目ID")
    private String questionId;

    @Schema(description = "选择题答案 (选项ID列表)")
    private List<String> selectedOptions;

    @Schema(description = "文本题答案")
    private String textAnswer;

    @Schema(description = "评分题答案 (1-5分)")
    private Integer ratingAnswer;
}