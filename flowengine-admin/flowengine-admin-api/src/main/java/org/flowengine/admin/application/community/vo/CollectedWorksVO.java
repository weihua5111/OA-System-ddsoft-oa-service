package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 作品集视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "作品集视图对象")
public class CollectedWorksVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "作品集ID")
    private Long id;

    @Schema(description = "作品集标题")
    private String title;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "作品集描述")
    private String description;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tagList;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "作品数量")
    private Integer itemCount;

    @Schema(description = "浏览数量")
    private Integer viewCount;

    @Schema(description = "收藏数量")
    private Integer collectCount;

    @Schema(description = "点赞数量")
    private Integer likeCount;

    @Schema(description = "平均评分")
    private BigDecimal scoreAvg;

    @Schema(description = "评分人数")
    private Integer scoreCount;

    @Schema(description = "字数")
    private Integer wordCount;

    @Schema(description = "作品状态")
    private String status;

    @Schema(description = "是否公开")
    private String isPublic;

    @Schema(description = "是否推荐")
    private String isRecommend;

    @Schema(description = "是否置顶")
    private String topFlag;

    @Schema(description = "审核状态")
    private String auditStatus;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "是否已点赞")
    private Boolean isLiked;

    @Schema(description = "是否已收藏")
    private Boolean isCollected;
}
