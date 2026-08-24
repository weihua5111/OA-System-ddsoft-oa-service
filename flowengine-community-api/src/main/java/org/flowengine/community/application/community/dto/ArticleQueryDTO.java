package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文章查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "文章查询DTO")
public class ArticleQueryDTO extends PageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "关键词（标题/内容）")
    private String keyword;

    @Schema(description = "栏目ID")
    private Long columnId;

    @Schema(description = "分类ID")
    private Long classId;

    @Schema(description = "文章类型")
    private String articleType;

    @Schema(description = "模块ID")
    private String moduleId;

    @Schema(description = "是否置顶")
    private Integer isTop;

    @Schema(description = "是否精华")
    private Integer isFine;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "是否最新")
    private Integer isNew;

    @Schema(description = "是否最热")
    private Integer isHeat;

    @Schema(description = "是否视频模式")
    private Integer isVideoMode;

    @Schema(description = "群组ID")
    private String imGroupId;
}
