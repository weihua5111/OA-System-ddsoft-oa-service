package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 新闻DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "新闻DTO")
public class NewsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "新闻ID")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "摘要")
    private String summary;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "作者")
    private String author;

    @Schema(description = "来源")
    private String source;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "标签")
    private String tags;

    @Schema(description = "浏览量")
    private Integer viewCount;

    @Schema(description = "点赞数")
    private Integer likeCount;

    @Schema(description = "是否置顶: 0-否, 1-是")
    private String isTop;

    @Schema(description = "是否推荐: 0-否, 1-是")
    private String isRecommend;

    @Schema(description = "发布时间")
    private String publishTime;

    @Schema(description = "创建时间")
    private String createTime;
}
