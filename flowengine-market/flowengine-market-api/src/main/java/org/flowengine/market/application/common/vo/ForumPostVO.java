package org.flowengine.market.application.common.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 论坛帖子VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "论坛帖子VO")
public class ForumPostVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "帖子ID")
    private String id;

    @Schema(description = "帖子标题")
    private String title;

    @Schema(description = "帖子内容")
    private String content;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签")
    private String tags;

    @Schema(description = "作者ID")
    private String authorId;

    @Schema(description = "作者名称")
    private String authorName;

    @Schema(description = "点赞数")
    private Integer likeCount;

    @Schema(description = "回复数")
    private Integer replyCount;

    @Schema(description = "浏览数")
    private Integer viewCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
