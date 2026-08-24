package org.flowengine.community.facade.dto;

/**
 * 评论创建DTO
 *
 * @author 陈伟华
 */
public record CommentCreateDTO(
    Long articleId,
    Long replyId,
    String content
) {
}
