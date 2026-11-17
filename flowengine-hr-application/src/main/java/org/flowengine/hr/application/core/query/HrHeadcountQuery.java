package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 编制列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：deptId/postId/year 均精确。
 */
@Data
@Accessors(chain = true)
public class HrHeadcountQuery {

    /** 部门 id */
    private Long deptId;

    /** 岗位 id */
    private Long postId;

    /** 编制年度 */
    private Integer year;
}