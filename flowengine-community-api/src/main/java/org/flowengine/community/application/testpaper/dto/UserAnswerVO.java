package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户答题结果 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "用户答题结果VO")
public class UserAnswerVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "题目ID")
    private Long questionId;

    @Schema(description = "用户答案")
    private String userAnswer;

    @Schema(description = "正确答案")
    private String correctAnswer;

    @Schema(description = "是否正确")
    private Boolean isCorrect;

    @Schema(description = "得分")
    private Integer score;
}