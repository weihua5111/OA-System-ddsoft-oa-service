package org.flowengine.community.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 文章查询DTO
 *
 * @author 陈伟华
 */
@Schema(description = "文章查询条件")
public record ArticleQueryDTO(
    @Schema(description = "关键词")
    String keyword,

    @Schema(description = "栏目ID")
    String columnId,

    @Schema(description = "分类ID")
    String classId,

    @Schema(description = "用户ID")
    String userId,

    @Schema(description = "审核状态: 0-待审批 1-审批通过 2-审批退回")
    String auditStatus,

    @Schema(description = "置顶状态: 0-否 1-是")
    String topFlag,

    @Schema(description = "加精状态: 0-否 1-是")
    String eliteFlag,

    @Schema(description = "页码")
    Integer pageNo,

    @Schema(description = "每页条数")
    Integer pageSize
) {
    public ArticleQueryDTO {
        if (pageNo == null) pageNo = 1;
        if (pageSize == null) pageSize = 20;
    }
}
