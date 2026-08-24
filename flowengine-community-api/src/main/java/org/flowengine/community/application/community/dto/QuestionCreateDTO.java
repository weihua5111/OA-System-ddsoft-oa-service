package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 问答创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "问答创建DTO")
public class QuestionCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "问题标题不能为空")
    @Size(max = 200, message = "问题标题长度不能超过200")
    @Schema(description = "问题标题")
    private String title;

    @Schema(description = "问题内容")
    private String content;

    @Schema(description = "栏目ID")
    private Long columnId;

    @Schema(description = "分类ID")
    private Long classId;

    @Schema(description = "悬赏积分")
    private Integer rewardPoints;

    @Schema(description = "是否匿名")
    private Integer isAnonymous;

    @Schema(description = "标签，多个用逗号分隔")
    private String tags;
}