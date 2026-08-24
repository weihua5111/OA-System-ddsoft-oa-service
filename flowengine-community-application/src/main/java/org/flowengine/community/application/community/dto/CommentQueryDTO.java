package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 评论查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record CommentQueryDTO(
    @NotNull(message = "文章ID不能为空")
    Long articleId,
    
    Integer pageNo,
    
    Integer pageSize
) {}
