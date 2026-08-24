package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 作品集项视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "作品集项视图对象")
public class CollectedWorksItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "作品集项ID")
    private Long id;

    @Schema(description = "作品集ID")
    private Long worksId;

    @Schema(description = "作品集项标题")
    private String title;

    @Schema(description = "作品集项内容")
    private String content;

    @Schema(description = "作品集项封面")
    private String coverImage;

    @Schema(description = "作品集项描述")
    private String description;

    @Schema(description = "排序序号")
    private Integer sortOrder;

    @Schema(description = "字数")
    private Integer wordCount;

    @Schema(description = "浏览数量")
    private Integer viewCount;

    @Schema(description = "点赞数量")
    private Integer likeCount;

    @Schema(description = "评论数量")
    private Integer commentCount;

    @Schema(description = "作品集项状态")
    private String status;

    @Schema(description = "是否免费")
    private String isFree;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
