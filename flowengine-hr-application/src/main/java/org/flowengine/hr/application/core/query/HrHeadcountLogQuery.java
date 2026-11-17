package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 编制调整流水列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：全部精确匹配，按调整时间倒序。
 */
@Data
@Accessors(chain = true)
public class HrHeadcountLogQuery {

    /** 所属编制 id */
    private Long headcountId;

    /** 部门 id */
    private Long deptId;

    /** 岗位 id */
    private Long postId;

    /** 编制年度 */
    private Integer year;
}