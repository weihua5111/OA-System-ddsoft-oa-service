package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 评论查询DTO
 *
 */
public record CommentQueryDTO(
    @NotNull(message = "文章ID不能为空")
    Long articleId,
    
    Integer pageNo,
    
    Integer pageSize
) {}
