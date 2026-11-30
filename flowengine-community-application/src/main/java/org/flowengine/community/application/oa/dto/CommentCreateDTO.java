package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 评论创建DTO
 *
 */
public record CommentCreateDTO(
    String stageId,
    String parentId,
    @NotBlank(message = "评论内容不能为空")
    String content,
    String commentType,
    String atUsers
) {
}
