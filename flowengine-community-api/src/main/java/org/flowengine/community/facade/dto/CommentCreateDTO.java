package org.flowengine.community.facade.dto;

/**
 * 评论创建DTO
 *
 */
public record CommentCreateDTO(
    Long articleId,
    Long replyId,
    String content
) {
}
