package org.flowengine.application.vote.dto;

import lombok.Data;

/**
 * 20260417-投票查询请求DTO
 */
@Data
public class VoteQueryDTO {

    /** 投票标题 */
    private String title;

    /** 投票状态 */
    private Integer state;

    /** 创建人ID */
    private String createUser;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 10;

    /** 排序字段 */
    private String orderBy = "startTime";

    /** 排序方向 */
    private String sortDirection = "desc";
}
