package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 试卷详情 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "试卷详情VO")
public class TestpaperDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "试卷ID")
    private Long id;

    @Schema(description = "试卷名称")
    private String name;

    @Schema(description = "试卷描述")
    private String description;

    @Schema(description = "总分")
    private Integer totalScore;

    @Schema(description = "及格分数")
    private Integer passingScore;

    @Schema(description = "时长（分钟）")
    private Integer duration;

    @Schema(description = "题目数量")
    private Integer questionCount;

    @Schema(description = "题目列表")
    private List<QuestionVO> questions;

    @Schema(description = "创建时间")
    private Long createTime;

    @Schema(description = "创建者")
    private String creatorName;
}
