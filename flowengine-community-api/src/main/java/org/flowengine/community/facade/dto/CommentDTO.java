package org.flowengine.community.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 评论DTO
 *
 * @author 陈伟华
 */
@Schema(description = "评论信息")
public record CommentDTO(
    @Schema(description = "评论ID")
    Long id,

    @Schema(description = "文章ID")
    Long articleId,

    @Schema(description = "父评论ID")
    Long parentId,

    @Schema(description = "回复ID")
    Long replyId,

    @Schema(description = "评论内容")
    String content,

    @Schema(description = "用户ID")
    String userId,

    @Schema(description = "用户名")
    String userName,

    @Schema(description = "用户头像")
    String userPhoto,

    @Schema(description = "是否置顶: 0-否 1-是")
    String topFlag,

    @Schema(description = "点赞数")
    Integer likeCount,

    @Schema(description = "回复数")
    Integer replyCount,

    @Schema(description = "审核状态: 0-待审批 1-审批通过 2-审批退回")
    String auditStatus,

    @Schema(description = "创建时间")
    String createTime
) {}
