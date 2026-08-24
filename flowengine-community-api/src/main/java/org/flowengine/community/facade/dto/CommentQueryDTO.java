package org.flowengine.community.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 评论查询DTO
 *
 * @author 陈伟华
 */
@Schema(description = "评论查询条件")
public record CommentQueryDTO(
    @Schema(description = "文章ID")
    Long articleId,

    @Schema(description = "审核状态: 0-待审批 1-审批通过 2-审批退回")
    String auditStatus,

    @Schema(description = "关键词")
    String keyword,

    @Schema(description = "页码")
    Integer pageNo,

    @Schema(description = "每页条数")
    Integer pageSize
) {
    public CommentQueryDTO {
        if (pageNo == null) pageNo = 1;
        if (pageSize == null) pageSize = 20;
    }
}
