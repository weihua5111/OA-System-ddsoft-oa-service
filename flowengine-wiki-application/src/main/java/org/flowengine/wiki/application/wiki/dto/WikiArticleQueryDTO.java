package org.flowengine.wiki.application.wiki.dto;

import lombok.Data;

/**
 * 词条查询DTO
 */
@Data
public class WikiArticleQueryDTO {

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 12;

    /** 关键词 */
    private String keyword;

    /** 分类ID */
    private Long categoryId;

    /** 用户ID */
    private Long userId;

    /** 状态 */
    private String status;

    /** 排序字段 */
    private String orderBy = "createTime";

    /** 排序方向 */
    private String sortDirection = "desc";
}
