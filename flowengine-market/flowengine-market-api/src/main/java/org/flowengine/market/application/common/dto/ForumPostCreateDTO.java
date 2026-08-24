package org.flowengine.market.application.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 论坛帖子创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "论坛帖子创建DTO")
public class ForumPostCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "帖子标题不能为空")
    @Size(max = 100, message = "帖子标题不能超过100个字符")
    @Schema(description = "帖子标题")
    private String title;

    @NotBlank(message = "帖子内容不能为空")
    @Schema(description = "帖子内容")
    private String content;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签")
    private String tags;
}