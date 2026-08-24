package org.flowengine.community.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 文章详情DTO
 *
 * @author 陈伟华
 */
@Schema(description = "文章详情")
public record ArticleDetailDTO(
    @Schema(description = "文章ID")
    Long id,

    @Schema(description = "文章标题")
    String articleTitle,

    @Schema(description = "文章内容")
    String articleContent,

    @Schema(description = "模块ID")
    String moduleId,

    @Schema(description = "栏目ID")
    String columnId,

    @Schema(description = "分类ID")
    String classId,

    @Schema(description = "标签")
    String tag,

    @Schema(description = "用户ID")
    String userId,

    @Schema(description = "用户名")
    String userName,

    @Schema(description = "用户头像")
    String userPhoto,

    @Schema(description = "阅读数")
    Integer readCount,

    @Schema(description = "点赞数")
    Integer likeCount,

    @Schema(description = "评论数")
    Integer commentCount,

    @Schema(description = "分享数")
    Integer shareCount,

    @Schema(description = "是否置顶: 0-否 1-是")
    String topFlag,

    @Schema(description = "是否加精: 0-否 1-是")
    String eliteFlag,

    @Schema(description = "审核状态: 0-待审批 1-审批通过 2-审批退回")
    String auditStatus,

    @Schema(description = "创建时间")
    String createTime,

    @Schema(description = "更新时间")
    String updateTime
) {}
