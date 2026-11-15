package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 评论视图对象（20261115-chenweihua 补齐前端契约：原仅 id/comment/userName，
 * 导致前端点赞数/时间/楼中楼/@提及全部落空）
 */
public record OaTaskCommentVO(
        Long id,
        Long taskId,
        Long parentId,
        String comment,
        Long userId,
        String userName,
        String scope,
        Integer likeCount,
        List<Long> atUsers,
        LocalDateTime createTime
) {
}