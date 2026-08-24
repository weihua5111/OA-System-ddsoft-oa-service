package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 答案提交 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "答案提交DTO")
public class AnswerSubmitDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "试卷ID")
    private Long testpaperId;

    @Schema(description = "题目ID")
    private Long questionId;

    @Schema(description = "用户答案")
    private String answer;

    @Schema(description = "用时（秒）")
    private Integer duration;
}