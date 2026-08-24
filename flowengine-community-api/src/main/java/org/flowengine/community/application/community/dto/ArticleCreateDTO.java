package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文章创建/修改 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "文章创建/修改DTO")
public class ArticleCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public ArticleCreateDTO() {}

    @Schema(description = "文章ID（修改时传入）")
    private Long id;

    @NotBlank(message = "文章标题不能为空")
    @Size(max = 200, message = "文章标题长度不能超过200")
    @Schema(description = "文章标题")
    private String articleTitle;

    @Schema(description = "文章内容")
    private String content;

    @Schema(description = "文章类型")
    private String articleType;

    @Schema(description = "栏目ID")
    private Long columnId;

    @Schema(description = "分类ID")
    private Long classId;

    @Schema(description = "模块ID")
    private String moduleId;

    @Schema(description = "是否视频模式")
    private Integer isVideoMode;

    @Schema(description = "是否需要审核")
    private String needAudit;

    @Schema(description = "标签，多个用逗号分隔")
    private String articleTaskRl;

    @Schema(description = "@用户ID，多个用逗号分隔")
    private String atUserId;

    @Schema(description = "群组ID")
    private String imGroupId;

    @Schema(description = "附件URLs，多个用逗号分隔")
    private String fileUrls;

    @Schema(description = "封面图URL")
    private String coverUrl;
}