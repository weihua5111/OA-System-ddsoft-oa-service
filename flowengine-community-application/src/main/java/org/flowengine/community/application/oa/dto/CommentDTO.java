package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 评论DTO
 *
 */
public record CommentDTO(
    String id,
    String projectId,
    String stageId,
    String parentId,
    String userId,
    String userName,
    String userPhoto,
    String content,
    String commentType,
    String projectType,
    String atUsers,
    Integer likeCount,
    String createTime,
    List<CommentDTO> replies
) {
}
