package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 题目 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "题目VO")
public class QuestionVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "题目ID")
    private Long id;

    @Schema(description = "题目内容")
    private String content;

    @Schema(description = "题目类型: 1-单选, 2-多选, 3-判断, 4-简答")
    private Integer type;

    @Schema(description = "选项列表")
    private String options;

    @Schema(description = "正确答案")
    private String correctAnswer;

    @Schema(description = "分值")
    private Integer score;

    @Schema(description = "解析")
    private String analysis;
}
