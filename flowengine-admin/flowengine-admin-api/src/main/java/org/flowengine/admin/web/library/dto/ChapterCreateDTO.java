package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 章节创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "章节创建DTO")
public class ChapterCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "电子书ID")
    @NotNull(message = "电子书ID不能为空")
    private Long ebookId;

    @Schema(description = "父章节ID")
    private Long parentId;

    @Schema(description = "章节标题")
    @NotBlank(message = "章节标题不能为空")
    @Size(max = 200, message = "章节标题长度不能超过200个字符")
    private String chapterTitle;

    @Schema(description = "章节编号")
    @NotNull(message = "章节编号不能为空")
    private Integer chapterNo;

    @Schema(description = "章节内容")
    private String content;

    @Schema(description = "章节摘要")
    @Size(max = 500, message = "章节摘要长度不能超过500个字符")
    private String summary;

    @Schema(description = "章节类型：chapter-章节，section-小节")
    private String chapterType;

    @Schema(description = "是否免费试读")
    private Integer isFreeRead;

    @Schema(description = "是否VIP章节")
    private Integer isVipChapter;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;
}
