package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 问题创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问题创建DTO")
public class QuestionCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问题标题")
    @NotBlank(message = "问题标题不能为空")
    @Size(max = 200, message = "问题标题长度不能超过200个字符")
    private String title;

    @Schema(description = "问题内容")
    @NotBlank(message = "问题内容不能为空")
    @Size(max = 10000, message = "问题内容长度不能超过10000个字符")
    private String content;

    @Schema(description = "问题分类")
    private String category;

    @Schema(description = "问题标签列表")
    private List<String> tags;

    @Schema(description = "悬赏积分，0 表示无悬赏")
    private Integer rewardPoints;
}
