package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识库文档创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库文档创建DTO")
public class LibraryDocumentCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库ID")
    @NotNull(message = "知识库ID不能为空")
    private Long libraryId;

    @Schema(description = "父文档ID")
    private Long parentId;

    @Schema(description = "文档标题")
    @NotBlank(message = "文档标题不能为空")
    @Size(max = 200, message = "文档标题长度不能超过200个字符")
    private String title;

    @Schema(description = "文档内容")
    private String content;

    @Schema(description = "文档摘要")
    @Size(max = 500, message = "文档摘要长度不能超过500个字符")
    private String summary;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "文档类型：markdown- Markdown，html-富文本，link-外部链接")
    private String documentType;

    @Schema(description = "外部链接URL")
    private String externalUrl;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "是否置顶")
    private String isTop;

    @Schema(description = "是否推荐")
    private String isRecommend;

    @Schema(description = "SEO标题")
    @Size(max = 100, message = "SEO标题长度不能超过100个字符")
    private String seoTitle;

    @Schema(description = "SEO关键词")
    @Size(max = 200, message = "SEO关键词长度不能超过200个字符")
    private String seoKeywords;

    @Schema(description = "SEO描述")
    @Size(max = 500, message = "SEO描述长度不能超过500个字符")
    private String seoDescription;

    @Schema(description = "备注")
    private String remark;
}
