package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 微博视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "微博视图对象")
public class MicroblogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "微博ID")
    private Long id;

    @Schema(description = "微博内容")
    private String content;

    @Schema(description = "图片URL列表")
    private List<String> imageList;

    @Schema(description = "视频URL")
    private String videoUrl;

    @Schema(description = "发布位置")
    private String location;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "转发微博ID")
    private Long forwardId;

    @Schema(description = "转发原文内容")
    private String originalContent;

    @Schema(description = "原微博用户名")
    private String forwardUserName;

    @Schema(description = "点赞数量")
    private Integer likeCount;

    @Schema(description = "评论数量")
    private Integer commentCount;

    @Schema(description = "转发数量")
    private Integer forwardCount;

    @Schema(description = "浏览数量")
    private Integer viewCount;

    @Schema(description = "微博状态")
    private String status;

    @Schema(description = "是否置顶")
    private String topFlag;

    @Schema(description = "是否公开")
    private String isPublic;

    @Schema(description = "审核状态")
    private String auditStatus;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "是否已点赞")
    private Boolean isLiked;
}
