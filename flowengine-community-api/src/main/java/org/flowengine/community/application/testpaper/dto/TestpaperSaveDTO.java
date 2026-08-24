package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 试卷保存 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "试卷保存DTO")
public class TestpaperSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "试卷ID（修改时传入）")
    private Long id;

    @NotBlank(message = "试卷标题不能为空")
    @Size(max = 100, message = "试卷标题长度不能超过100")
    @Schema(description = "试卷标题")
    private String title;

    @NotBlank(message = "试卷名称不能为空")
    @Size(max = 100, message = "试卷名称长度不能超过100")
    @Schema(description = "试卷名称")
    private String name;

    @Size(max = 500, message = "试卷描述长度不能超过500")
    @Schema(description = "试卷描述")
    private String description;

    @Schema(description = "总分")
    private Integer totalScore = 100;

    @Schema(description = "及格分数")
    private Integer passingScore = 60;

    @Schema(description = "时长（分钟）")
    private Integer duration = 120;

    @Schema(description = "题目ID列表")
    private List<Long> questionIds;

    @Schema(description = "题目列表")
    private List<QuestionVO> questions;
}
